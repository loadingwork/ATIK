package com.kelompok7.atik.eo

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.ProfileRepository
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Executors

class EoOrganizationProfileActivity : AppCompatActivity() {

    private val repository = EoOrganizationProfileRepository()
    private val executor = Executors.newSingleThreadExecutor()

    private val navy = Color.rgb(16, 42, 67)
    private val blue = Color.rgb(25, 96, 240)
    private val muted = Color.rgb(82, 101, 120)

    private lateinit var body: LinearLayout

    private var busy = false
    private var organization: JSONObject? = null
    private var errorMessage = ""
    private var refreshAction: android.view.MenuItem? = null

    private val verificationLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts
            .StartActivityForResult()
    ) {
        if (
            ::body.isInitialized &&
            !isFinishing &&
            !isDestroyed
        ) {
            loadProfile()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)
        EoAccessGuard.checkAndGuard(this)
        enableEdgeToEdge()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(246, 249, 253))
        }

        val toolbar =
            com.google.android.material.appbar.MaterialToolbar(this).apply {
                title = "Profil Penyelenggara"
                setTitleTextColor(navy)
                setBackgroundColor(Color.WHITE)

                setNavigationIcon(R.drawable.atik_provider_ic_back)
                navigationContentDescription = "Kembali"
                setNavigationOnClickListener {
                    finish()
                }

                refreshAction = menu.add("Muat ulang profil").apply {
                    setIcon(R.drawable.atik_provider_ic_refresh)
                    setShowAsAction(
                        android.view.MenuItem.SHOW_AS_ACTION_ALWAYS
                    )
                }

                setOnMenuItemClickListener { item ->
                    if (item == refreshAction) {
                        loadProfile()
                        true
                    } else {
                        false
                    }
                }
            }

        root.addView(
            toolbar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(64)
            )
        )

        val scroll = NestedScrollView(this).apply {
            isFillViewport = true
        }

        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }

        scroll.addView(body)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                safe.left,
                safe.top,
                safe.right,
                safe.bottom
            )

            insets
        }

        setContentView(root)
        ViewCompat.requestApplyInsets(root)

        loadProfile()
    }

    override fun onResume() {
        super.onResume()
        EoAccessGuard.checkAndGuard(this)
    }

    private fun loadProfile() {
        if (busy) return

        busy = true
        errorMessage = ""
        render()

        executor.execute {
            try {
                when (
                    val session = SessionCoordinator.check(
                        applicationContext
                    )
                ) {
                    SessionCheckResult.Ready -> Unit

                    SessionCheckResult.LoginRequired ->
                        error("Sesi berakhir. Silakan masuk kembali.")

                    is SessionCheckResult.Retry ->
                        error(session.message)
                }

                check(
                    ProfileRepository().load().accountRole == "eo"
                ) {
                    "Halaman ini hanya tersedia untuk akun EO."
                }

                val result = repository.loadExisting()

                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        return@runOnUiThread
                    }

                    organization = result
                    busy = false
                    render()
                }
            } catch (exception: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        return@runOnUiThread
                    }

                    busy = false

                    errorMessage = when (exception) {
                        is IOException ->
                            "Koneksi gagal. Periksa internet dan coba lagi."

                        is IllegalStateException ->
                            exception.message
                                ?: "Profil organisasi belum dapat dimuat."

                        else ->
                            "Profil organisasi belum dapat dimuat."
                    }

                    render()
                }
            }
        }
    }

    private fun cleanDisplay(value: String): String {
        val text = value.trim()

        return if (
            text.equals("null", ignoreCase = true) ||
            text.equals("undefined", ignoreCase = true)
        ) {
            ""
        } else {
            text
        }
    }

    private fun providerTypeLabel(type: String): String =
        when (type) {
            "individual" -> "Perorangan"
            "community" -> "Komunitas / Organisasi nonkampus"
            "campus" -> "Organisasi kampus"
            "company" -> "Perusahaan / Badan usaha"
            "institution" -> "Yayasan / Lembaga"
            else -> "Jenis belum diisi"
        }

    private fun providerStatusLabel(status: String): String =
        when (status) {
            "draft" -> "Belum diajukan"
            "pending" -> "Menunggu peninjauan"
            "changes_requested" -> "Perlu perbaikan"
            "approved" -> "Disetujui"
            "rejected" -> "Ditolak"
            else -> "Status belum tersedia"
        }

    private fun addProviderHero(data: JSONObject) {
        val publicName = cleanDisplay(data.value("public_name"))
        val type = data.value("entity_type")

        val initials = publicName
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "EO" }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(20))
        }

        val avatar = TextView(this).apply {
            text = initials
            textSize = 25f
            setTextColor(blue)
            setTypeface(typeface, Typeface.BOLD)
            gravity = android.view.Gravity.CENTER

            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(229, 239, 255))
            }

            importantForAccessibility =
                android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        container.addView(
            avatar,
            LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                marginEnd = dp(16)
            }
        )

        val information = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        label(
            information,
            publicName.ifBlank { "Nama penyelenggara belum diisi" },
            23f,
            navy,
            bold = true
        ).also {
            ViewCompat.setAccessibilityHeading(it, true)
        }

        label(
            information,
            providerTypeLabel(type),
            13f,
            blue
        )

        container.addView(
            information,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        body.addView(
            container,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun operationalAddressText(address: JSONObject?): String {
        if (address == null) return ""

        fun value(key: String): String =
            cleanDisplay(address.value(key))

        val street = value("street_address")
        val village = value("village")
        val district = value("district")
        val city = value("city")
        val province = value("province")
        val postalCode = value("postal_code")

        val localArea = listOfNotNull(
            village.takeIf { it.isNotBlank() }
                ?.let { "Kelurahan/Desa: $it" },

            district.takeIf { it.isNotBlank() }
                ?.let { "Kecamatan: $it" }
        ).joinToString(" · ")

        val region = listOf(city, province)
            .filter { it.isNotBlank() }
            .joinToString(", ")

        val postcode = postalCode
            .takeIf { it.isNotBlank() }
            ?.let { "Kode pos: $it" }
            .orEmpty()

        return listOf(street, localArea, region, postcode)
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun addVerificationRow(status: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            minimumHeight = dp(72)
            setPadding(dp(16), dp(12), dp(16), dp(12))

            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(224, 232, 241))
            }

            isClickable = true
            isFocusable = true
            setOnClickListener {
                openVerification()
            }

            val attributes = obtainStyledAttributes(
                intArrayOf(android.R.attr.selectableItemBackground)
            )

            foreground = attributes.getDrawable(0)
            attributes.recycle()
        }

        val information = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        label(
            information,
            "Verifikasi EO",
            16f,
            navy,
            bold = true
        )

        label(
            information,
            providerStatusLabel(status),
            13f,
            muted
        )

        row.addView(
            information,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        row.addView(
            TextView(this).apply {
                text = "›"
                textSize = 28f
                setTextColor(muted)
                gravity = android.view.Gravity.CENTER

                importantForAccessibility =
                    android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            LinearLayout.LayoutParams(dp(24), dp(40))
        )

        body.addView(
            row,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(12)
            }
        )
    }

    private fun render() {
        body.removeAllViews()
        refreshAction?.isEnabled = !busy

        if (busy) {
            body.addView(ProgressBar(this))
            label(body, "Memuat profil penyelenggara…", 14f, muted)
            return
        }

        if (errorMessage.isNotBlank()) {
            label(
                body,
                "Profil belum dapat dimuat",
                20f,
                navy,
                bold = true
            )

            label(body, errorMessage, 14f, muted)

            button(body, "Coba lagi") {
                loadProfile()
            }
            return
        }

        val data = organization

        if (data == null) {
            label(
                body,
                "Profil penyelenggara belum tersedia",
                20f,
                navy,
                bold = true
            )

            label(
                body,
                "Lengkapi identitas penyelenggara melalui pengajuan EO. " +
                    "Perorangan juga dapat mendaftar sebagai penyelenggara.",
                14f,
                muted
            )

            button(body, "Lengkapi profil penyelenggara") {
                openVerification()
            }
            return
        }

        fun value(key: String): String =
            cleanDisplay(data.value(key))

        val isIndividual = value("entity_type") == "individual"

        addProviderHero(data)
        addProviderEditAction(data)

        val about = card("Tentang penyelenggara")

        label(
            about,
            value("description").ifBlank {
                "Deskripsi penyelenggara belum diisi."
            },
            15f,
            navy
        )

        val contact = card("Kontak publik")

        detail(
            contact,
            "Email bantuan pembeli",
            value("support_email")
        )

        detail(
            contact,
            "WhatsApp bantuan pembeli",
            value("support_phone")
        )

        val address = card("Alamat operasional")

        label(
            address,
            operationalAddressText(
                data.optJSONObject("operational_address")
            ).ifBlank {
                "Alamat operasional belum diisi."
            },
            15f,
            navy
        )

        val official = card(
            if (isIndividual) {
                "Identitas penyelenggara"
            } else {
                "Identitas resmi dan perwakilan"
            }
        )

        detail(
            official,
            if (isIndividual) {
                "Nama resmi yang tercatat"
            } else {
                "Nama resmi penyelenggara"
            },
            value("legal_name")
        )

        val responsibleName = value("responsible_name")
        val legalName = value("legal_name")

        if (
            !isIndividual ||
            !responsibleName.equals(legalName, ignoreCase = true)
        ) {
            detail(
                official,
                "Penanggung jawab",
                responsibleName
            )
        }

        if (!isIndividual) {
            detail(
                official,
                "Jabatan",
                value("responsible_position")
            )
        }

        addVerificationRow(value("review_status"))
    }

    private fun openVerification() {
        verificationLauncher.launch(
            Intent(this, EoRegistrationActivity::class.java)
        )
    }

    private fun confirmBeginRevision() {
        if (busy) return

        val current = organization ?: return

        if (current.value("review_status") != "approved") {
            loadProfile()
            return
        }

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Ubah data penyelenggara?")
            .setMessage(
                "Data yang sudah tersimpan akan dimuat untuk diperbarui. " +
                    "Persetujuan sebelumnya akan dinonaktifkan dan " +
                    "data perlu diajukan untuk verifikasi ulang.\n\n" +
                    "Selama belum disetujui kembali, fitur yang " +
                    "memerlukan status EO approved tidak tersedia.\n\n" +
                    "Acara dan pesanan yang sudah ada tidak dihapus. " +
                    "Jika keluar sebelum mengirim pengajuan, " +
                    "profil tetap berstatus draf."
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Lanjutkan perubahan") { _, _ ->
                beginRevision()
            }
            .show()
    }

    private fun beginRevision() {
        if (busy) return

        val current = organization ?: return

        if (current.value("review_status") != "approved") {
            loadProfile()
            return
        }

        val expectedId = current.value("id")

        busy = true
        errorMessage = ""
        render()

        executor.execute {
            try {
                when (
                    val session = SessionCoordinator.check(
                        applicationContext
                    )
                ) {
                    SessionCheckResult.Ready -> Unit

                    SessionCheckResult.LoginRequired ->
                        error("Sesi berakhir. Silakan masuk kembali.")

                    is SessionCheckResult.Retry ->
                        error(session.message)
                }

                val result = repository.beginRevision(expectedId)

                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        return@runOnUiThread
                    }

                    organization?.put(
                        "review_status",
                        result.getString("review_status")
                    )

                    busy = false
                    render()
                    openVerification()
                }
            } catch (exception: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        return@runOnUiThread
                    }

                    busy = false

                    errorMessage = when (exception) {
                        is IOException ->
                            "Koneksi terputus. Status mungkin sudah berubah " +
                                "di server. Muat ulang profil untuk " +
                                "memastikannya sebelum mencoba lagi."

                        is IllegalStateException ->
                            exception.message
                                ?: "Perubahan belum dapat dikonfirmasi."

                        else ->
                            "Perubahan belum dapat dikonfirmasi. " +
                                "Muat ulang profil sebelum melanjutkan."
                    }

                    render()
                }
            }
        }
    }

    private fun addProviderEditAction(data: JSONObject) {
        when (data.value("review_status")) {
            "approved" -> {
                button(body, "Ubah / Lengkapi Data") {
                    confirmBeginRevision()
                }

                label(
                    body,
                    "Perubahan data memerlukan verifikasi ulang.",
                    13f,
                    muted
                )
            }

            "draft", "changes_requested" -> {
                button(body, "Lanjutkan Pengisian") {
                    openVerification()
                }
            }

            "pending" -> {
                label(
                    body,
                    "Pengajuan sedang diperiksa. " +
                        "Pengeditan tersedia setelah hasil peninjauan.",
                    13f,
                    muted
                )
            }

            "rejected" -> {
                label(
                    body,
                    "Pengajuan ditolak. Periksa catatan pada " +
                        "halaman Verifikasi EO untuk tindak lanjut.",
                    13f,
                    muted
                )
            }

            else -> {
                label(
                    body,
                    "Muat ulang profil untuk memastikan status pengajuan.",
                    13f,
                    muted
                )
            }
        }
    }

    private fun card(title: String): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))

            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(224, 232, 241))
            }
        }

        body.addView(
            container,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16)
            }
        )

        label(
            container,
            title,
            18f,
            navy,
            bold = true
        ).also {
            ViewCompat.setAccessibilityHeading(it, true)
        }

        return container
    }

    private fun detail(
        parent: LinearLayout,
        title: String,
        value: String
    ) {
        label(parent, title, 12f, muted)

        label(
            parent,
            cleanDisplay(value).ifBlank { "Belum diisi" },
            15f,
            navy
        ).apply {
            setTextIsSelectable(false)
            setPadding(0, 0, 0, dp(6))
        }
    }

    private fun label(
        parent: LinearLayout,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setLineSpacing(dp(2).toFloat(), 1f)

            if (bold) {
                setTypeface(typeface, Typeface.BOLD)
            }

            parent.addView(
                this,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
            )
        }
    }

    private fun button(
        parent: LinearLayout,
        title: String,
        action: () -> Unit
    ) {
        parent.addView(
            MaterialButton(this).apply {
                text = title
                isAllCaps = false
                cornerRadius = dp(12)
                minHeight = dp(52)
                backgroundTintList = ColorStateList.valueOf(blue)
                setTextColor(Color.WHITE)
                setOnClickListener { action() }
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(8)
            }
        )
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
