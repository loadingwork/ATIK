package com.kelompok7.atik.eo

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import java.io.IOException
import java.util.concurrent.Executors

/** Dasar layar EO bergaya ATIK: toolbar, area gulir, dan helper tampilan. */
abstract class EoBaseActivity : AppCompatActivity() {

    protected val navy = Color.rgb(16, 42, 67)
    protected val blue = Color.rgb(25, 96, 240)
    protected val muted = Color.rgb(82, 101, 120)
    protected val lineColor = Color.rgb(224, 232, 241)

    protected lateinit var body: LinearLayout
    private val executor = Executors.newSingleThreadExecutor()

    protected abstract val screenTitle: String
    protected abstract fun onReady()

    private val match = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)
        EoAccessGuard.checkAndGuard(this)
        enableEdgeToEdge()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(246, 249, 253))
        }

        val toolbar = MaterialToolbar(this).apply {
            title = screenTitle
            setTitleTextColor(navy)
            setBackgroundColor(Color.WHITE)
            setNavigationIcon(R.drawable.atik_provider_ic_back)
            navigationContentDescription = "Kembali"
            setNavigationOnClickListener { finish() }
        }
        root.addView(toolbar, LinearLayout.LayoutParams(match, dp(64)))

        val scroll = NestedScrollView(this).apply { isFillViewport = true }
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(match, 0, 1f))

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }

        setContentView(root)
        ViewCompat.requestApplyInsets(root)
        onReady()
    }

    // ---------- Jaringan (thread latar belakang + cek sesi) ----------
    protected fun <T> io(
        work: () -> T,
        onOk: (T) -> Unit,
        onFail: (String) -> Unit = { toast(it) }
    ) {
        executor.execute {
            try {
                when (val s = SessionCoordinator.check(applicationContext)) {
                    SessionCheckResult.Ready -> Unit
                    SessionCheckResult.LoginRequired -> error("Sesi berakhir. Silakan masuk kembali.")
                    is SessionCheckResult.Retry -> error(s.message)
                }
                val result = work()
                runOnUiThread { if (!isFinishing && !isDestroyed) onOk(result) }
            } catch (e: Exception) {
                val message = when (e) {
                    is IOException -> "Koneksi gagal. Periksa internet, lalu coba lagi."
                    is IllegalStateException, is IllegalArgumentException ->
                        e.message ?: "Permintaan belum berhasil."
                    else -> "Data belum dapat diproses. Silakan coba lagi."
                }
                runOnUiThread { if (!isFinishing && !isDestroyed) onFail(message) }
            }
        }
    }

    // ---------- Tampilan ----------
    protected fun showLoading(message: String) {
        body.removeAllViews()
        body.addView(ProgressBar(this))
        label(body, message, 14f, muted)
    }

    protected fun showError(message: String, retry: () -> Unit) {
        body.removeAllViews()
        label(body, "Belum berhasil", 20f, navy, true)
        label(body, message, 14f, muted)
        button(body, "Coba lagi", true) { retry() }
    }

    protected fun card(title: String? = null): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), lineColor)
            }
        }
        body.addView(c, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(14) })
        if (title != null) label(c, title, 17f, navy, true)
        return c
    }

    protected fun label(
        parent: LinearLayout,
        value: String,
        size: Float = 14f,
        color: Int = navy,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setLineSpacing(dp(2).toFloat(), 1f)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            parent.addView(this, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(6) })
        }
    }

    protected fun button(
        parent: LinearLayout,
        title: String,
        primary: Boolean = true,
        action: (MaterialButton) -> Unit
    ): MaterialButton {
        val b = MaterialButton(this).apply {
            text = title
            isAllCaps = false
            cornerRadius = dp(14)
            minHeight = dp(52)
            if (primary) {
                backgroundTintList = ColorStateList.valueOf(blue)
                setTextColor(Color.WHITE)
            } else {
                backgroundTintList = ColorStateList.valueOf(Color.WHITE)
                setTextColor(blue)
                strokeWidth = dp(1)
                strokeColor = ColorStateList.valueOf(blue)
            }
            setOnClickListener { action(this) }
        }
        parent.addView(b, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(8) })
        return b
    }

    protected fun field(parent: LinearLayout, hint: String, inputType: Int): TextInputEditText {
        val layout = TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle)
        layout.hint = hint
        val edit = TextInputEditText(layout.context)
        edit.inputType = inputType
        layout.addView(edit)
        parent.addView(layout, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(10) })
        return edit
    }

    protected fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    protected fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}