package com.kelompok7.atik.eo

import android.app.Dialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import com.kelompok7.atik.data.remote.SupabaseConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

/** Bounded authenticated preview. Never exposes a public document URL. */
class EoDocumentPreviewDialog(
    private val activity: AppCompatActivity,
    private val documentTitle: String,
    private val filePath: String,
    private val organizationId: String
) : Dialog(activity, R.style.Theme_Atik_Login) {

    private val executor = Executors.newSingleThreadExecutor()
    private val ui = EoFormUi(activity)
    private lateinit var status: TextView
    private lateinit var image: ImageView
    private lateinit var progress: ProgressBar
    private lateinit var retry: MaterialButton
    private var generation = 0
    private var loading = false
    private var closed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(ui.dp(20), ui.dp(24), ui.dp(20), ui.dp(24))
        }
        root.addView(ui.label(documentTitle, 18f, true))
        root.addView(ui.helper("Dokumen privat · Tampilan ini dilindungi dari tangkapan layar."))
        progress = ProgressBar(context)
        root.addView(progress)
        status = ui.label("Memuat dokumen…").apply { gravity = Gravity.CENTER }
        root.addView(status)
        image = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = documentTitle
            visibility = View.GONE
        }
        root.addView(image, LinearLayout.LayoutParams(-1, 0, 1f))
        retry = ui.action("Coba lagi", false) { loadDocument() }
        root.addView(retry)
        root.addView(ui.textAction("Tutup") { dismiss() })
        setContentView(root)
        loadDocument()
    }

    override fun onStart() {
        super.onStart()
        window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private fun loadDocument() {
        if (closed || loading) return
        loading = true
        val requestGeneration = ++generation
        progress.visibility = View.VISIBLE
        retry.visibility = View.GONE
        status.visibility = View.VISIBLE
        status.text = "Memuat dokumen privat…"
        image.visibility = View.GONE
        executor.execute {
            try {
                when (SessionCoordinator.check(activity.applicationContext)) {
                    SessionCheckResult.Ready -> Unit
                    else -> throw IllegalStateException("Sesi perlu diperbarui. Tutup dan buka kembali halaman.")
                }
                val session = AuthSessionStore.requireValidSession()
                val owner = UUID.fromString(session.userId).toString()
                val org = UUID.fromString(organizationId).toString()
                val parts = filePath.split('/')
                require(parts.size == 4 && parts[0] == owner && parts[1] == org) {
                    "Path dokumen tidak sesuai dengan akun dan penyelenggara."
                }
                require(parts[2] in EoRegistrationRepository.documentTypes) {
                    "Jenis dokumen tidak dikenali."
                }
                val filename = parts[3]
                val extension = filename.substringAfterLast('.', "")
                require(extension in listOf("jpg", "png")) { "Format dokumen tidak dikenali." }
                UUID.fromString(filename.substringBeforeLast('.'))
                require(parts.none { it.contains('\\') || it == "." || it == ".." })
                val base = URL(SupabaseConfig.PROJECT_URL)
                require(base.protocol == "https" && base.host.isNotBlank() && base.userInfo == null &&
                    base.query == null && base.ref == null && base.port == -1 &&
                    (base.path.isNullOrEmpty() || base.path == "/"))
                // Validated path consists only of UUIDs, whitelisted types and jpg/png.
                val url = URL(base.toString().trimEnd('/') +
                    "/storage/v1/object/authenticated/eo-documents/" + parts.joinToString("/"))
                val connection = url.openConnection() as HttpsURLConnection
                val bytes = try {
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 15_000
                    connection.instanceFollowRedirects = false
                    connection.useCaches = false
                    connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                    connection.setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                    when (connection.responseCode) {
                        200 -> Unit
                        401, 403 -> throw IllegalStateException("Akses dokumen belum tersedia untuk sesi ini.")
                        404 -> throw IllegalStateException("File dokumen tidak ditemukan. Anda dapat menggantinya.")
                        else -> throw IOException("Dokumen belum dapat dimuat.")
                    }
                    require(connection.contentLengthLong <= MAX_BYTES) { "Ukuran dokumen melebihi batas." }
                    connection.inputStream.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            total += count
                            require(total <= MAX_BYTES) { "Ukuran dokumen melebihi batas." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                } finally {
                    connection.disconnect()
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val width = bounds.outWidth
                val height = bounds.outHeight
                require(width > 0 && height > 0 && width <= 20_000 && height <= 20_000 &&
                    width.toLong() * height.toLong() <= 40_000_000L) {
                    "Gambar rusak atau dimensinya terlalu besar."
                }
                var sample = 1
                while (width / sample > 2048 || height / sample > 2048) sample *= 2
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: throw IllegalStateException("Gambar tidak dapat dibaca.")
                activity.runOnUiThread {
                    if (closed || generation != requestGeneration || !isShowing ||
                        activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    loading = false
                    progress.visibility = View.GONE
                    status.visibility = View.GONE
                    image.setImageBitmap(bitmap)
                    image.visibility = View.VISIBLE
                }
            } catch (exception: Exception) {
                activity.runOnUiThread {
                    if (closed || generation != requestGeneration || !isShowing ||
                        activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    loading = false
                    progress.visibility = View.GONE
                    status.text = when (exception) {
                        is IOException -> "Dokumen belum dapat dimuat. Periksa koneksi dan coba lagi."
                        else -> "Dokumen belum dapat ditampilkan. Periksa sesi dan file, atau unggah pengganti."
                    }
                    status.visibility = View.VISIBLE
                    retry.visibility = View.VISIBLE
                }
            }
        }
    }

    override fun dismiss() {
        closed = true
        generation++
        if (::image.isInitialized) image.setImageDrawable(null)
        executor.shutdownNow()
        super.dismiss()
    }

    companion object {
        private const val MAX_BYTES = 5 * 1024 * 1024
    }
}
