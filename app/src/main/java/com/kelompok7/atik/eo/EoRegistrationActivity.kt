package com.kelompok7.atik.eo

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.ProfileRepository
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Executors

class EoRegistrationActivity : AppCompatActivity() {

    private val repository = EoRegistrationRepository()
    private val executor = Executors.newSingleThreadExecutor()
    private val formUi by lazy { EoFormUi(this) }

    private val blue = Color.rgb(18, 90, 242)
    private val navy = Color.rgb(16, 42, 67)

    private var data = JSONObject()
    private var serverSnapshot = JSONObject()
    private var restoreData: JSONObject? = null
    private var step = 0
    private var reviewing = false
    private var busy = false
    private var notice = ""
    private var pendingDocumentType = ""

    private var identityForm: EoIdentityForm? = null
    private var addressForm: EoAddressForm? = null
    private var bankForm: EoBankForm? = null

    private var agreement: CheckBox? = null
    private var agreementAccepted = false

    private val documentPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val type = pendingDocumentType

        if (uri != null && type.isNotBlank() && !busy) {
            capture()
            val organizationId = data.value("_id")

            runTask {
                repository.uploadDocument(
                    applicationContext,
                    organizationId,
                    type,
                    uri
                )
                repository.load()
            }
        }

        pendingDocumentType = ""
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        step = (savedInstanceState?.getInt("step") ?: 0).coerceIn(0, 3)
        reviewing = savedInstanceState?.getBoolean("reviewing") ?: false
        agreementAccepted = savedInstanceState?.getBoolean("agreement") ?: false

        pendingDocumentType = savedInstanceState?.getString("document_type").orEmpty()

        restoreData = savedInstanceState?.getString("form")
            ?.let { runCatching { JSONObject(it) }.getOrNull() }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (busy) return

                    if (reviewing) {
                        reviewing = false
                        render()
                    } else if (step > 0) {
                        capture()
                        step--
                        render()
                    } else {
                        checkExit()
                    }
                }
            }
        )

        runTask {
            check(ProfileRepository().load().accountRole == "eo") {
                "Halaman ini hanya tersedia untuk akun EO."
            }
            repository.load()
        }
    }

    private fun checkExit() {
        if (hasUnsavedChanges()) {
            AlertDialog.Builder(this)
                .setTitle("Perubahan belum disimpan")
                .setMessage("Terdapat isian yang belum disimpan ke server. Keluar sekarang akan membuang perubahan lokal.")
                .setNegativeButton("Tetap mengisi", null)
                .setPositiveButton("Keluar") { _, _ -> finish() }
                .show()
        } else {
            finish()
        }
    }

    private fun hasUnsavedChanges(): Boolean {
        capture()
        val editable = data.value("_status") in listOf("draft", "changes_requested")
        if (!editable) return false
        val snapshot = serverSnapshot
        if (snapshot.length() == 0) return false

        val keysToCheck = EoRegistrationRepository.identityFields +
                EoRegistrationRepository.addressFields.flatMap { listOf("identity.$it", "operational.$it") } +
                EoRegistrationRepository.bankFields

        return keysToCheck.any { key -> data.value(key) != snapshot.value(key) }
    }

    private fun sectionKeys(section: Int): List<String> =
        when (section) {
            0 -> EoRegistrationRepository.identityFields
            1 -> listOf("identity", "operational").flatMap { prefix ->
                EoRegistrationRepository.addressFields.map { key ->
                    "$prefix.$key"
                }
            }
            2 -> EoRegistrationRepository.bankFields
            else -> emptyList()
        }

    private fun runTask(
        advance: Boolean = false,
        savedSection: Int? = null,
        work: () -> JSONObject
    ) {
        if (busy) return

        capture()

        val localBeforeRequest = JSONObject(data.toString())
        val previousServer = JSONObject(serverSnapshot.toString())

        val dirtySections = (0..2).filter { section ->
            sectionKeys(section).any { key ->
                localBeforeRequest.value(key) != previousServer.value(key)
            }
        }

        busy = true
        notice = ""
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

                val result = work()

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread

                    serverSnapshot = JSONObject(result.toString())
                    data = JSONObject(result.toString())

                    restoreData?.let { restored ->
                        val canRestoreDraft = data.value("_status") in listOf(
                            "draft",
                            "changes_requested"
                        )

                        if (canRestoreDraft) {
                            val keys = restored.keys()

                            while (keys.hasNext()) {
                                val key = keys.next()

                                if (
                                    !key.startsWith("_") &&
                                    !key.startsWith("doc.")
                                ) {
                                    data.put(key, restored.value(key))
                                }
                            }
                        }
                    }

                    val canEditDraft =
                        data.value("_status") in listOf("draft", "changes_requested")

                    if (canEditDraft) {
                        dirtySections
                            .filter { it != savedSection }
                            .forEach { section ->
                                sectionKeys(section).forEach { key ->
                                    data.put(key, localBeforeRequest.value(key))
                                }
                            }
                    } else {
                        reviewing = false
                        agreementAccepted = false
                    }

                    restoreData = null
                    busy = false

                    if (advance) {
                        if (step < 3) {
                            step++
                        } else {
                            reviewing = true
                        }
                    }

                    notice = when {
                        savedSection != null -> "Data bagian ini berhasil disimpan."
                        else -> ""
                    }

                    render()
                }
            } catch (exception: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread

                    busy = false
                    notice = when (exception) {
                        is IOException ->
                            "Koneksi gagal. Periksa internet, lalu coba lagi."

                        else ->
                            exception.message
                                ?: "Data belum dapat diproses."
                    }

                    render()
                }
            }
        }
    }

    private fun capture() {
        val valuesBeforeCapture = (0..2)
            .flatMap(::sectionKeys)
            .associateWith { key -> data.value(key) }

        identityForm?.values()?.forEach { (key, value) ->
            data.put(key, value)
        }

        addressForm?.values()?.forEach { (key, value) ->
            data.put(key, value)
        }

        bankForm?.values()?.forEach { (key, value) ->
            data.put(key, value)
        }

        agreement?.let {
            agreementAccepted = it.isChecked
        }

        val changed = valuesBeforeCapture.any { (key, previous) ->
            data.value(key) != previous
        }

        if (changed) {
            agreementAccepted = false
            agreement?.isChecked = false
        }
    }

    private fun render() {
        identityForm = null
        addressForm = null
        bankForm = null
        agreement = null

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(246, 249, 253))
        }

        val toolbar =
            com.google.android.material.appbar.MaterialToolbar(this).apply {
                title = when {
                    data.value("_id").isNotBlank() && data.value("_status") !in listOf("draft", "changes_requested") -> "Verifikasi penyelenggara"
                    reviewing -> "Tinjau pengajuan"
                    else -> listOf(
                        "Profil penyelenggara",
                        "Alamat penyelenggara",
                        "Rekening pencairan",
                        "Dokumen verifikasi"
                    )[step]
                }
                setTitleTextColor(navy)
                setBackgroundColor(Color.WHITE)

                setNavigationIcon(R.drawable.atik_provider_ic_back)
                navigationContentDescription = "Kembali"
                setNavigationOnClickListener {
                    if (reviewing) {
                        reviewing = false
                        render()
                    } else if (step > 0) {
                        capture()
                        step--
                        render()
                    } else {
                        checkExit()
                    }
                }
            }

        root.addView(
            toolbar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                formUi.dp(64)
            )
        )

        val scroll = NestedScrollView(this).apply {
            isFillViewport = true
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(formUi.dp(20), formUi.dp(16), formUi.dp(20), formUi.dp(24))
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

        val showingLockedStatus =
            data.value("_id").isNotBlank() &&
                data.value("_status") !in listOf(
                    "draft",
                    "changes_requested"
                )

        if (!showingLockedStatus && !reviewing) {
            body.addView(
                formUi.stepper(step),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = formUi.dp(16)
                }
            )
        }

        if (reviewing) {
            body.addView(
                formUi.message("Tinjau kembali data yang Anda masukkan sebelum mengirimkan pengajuan."),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = formUi.dp(16)
                }
            )
        }

        if (notice.isNotBlank() && !showingLockedStatus) {
            body.addView(
                formUi.message(notice),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = formUi.dp(16)
                }
            )
        }

        if (busy) {
            body.addView(ProgressBar(this))
            body.addView(formUi.label("Sedang memproses, mohon tunggu...", 14f, false))
        } else if (data.value("_id").isBlank()) {
            body.addView(
                formUi.action("Coba muat kembali", true) {
                    capture()
                    runTask {
                        check(
                            ProfileRepository().load().accountRole == "eo"
                        ) {
                            "Halaman ini hanya tersedia untuk akun EO."
                        }
                        repository.load()
                    }
                }
            )
        } else {
            val reviewStatus = data.value("_status")
            val editable = reviewStatus in listOf(
                "draft", "changes_requested"
            )

            if (!editable) {
                addVerificationStatus(body) {
                    runTask { repository.load() }
                }
            } else if (reviewing) {
                renderReviewScreen(body)
            } else {
                if (reviewStatus == "changes_requested") {
                    body.addView(
                        formUi.message("Perbaikan diminta: ${data.value("_note")}"),
                        LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = formUi.dp(16) }
                    )
                }

                when (step) {
                    0 -> {
                        val initialIdentity = EoRegistrationRepository.identityFields
                            .associateWith { key -> data.value(key) }

                        identityForm = EoIdentityForm(
                            context = this,
                            initial = initialIdentity
                        ).also {
                            body.addView(it.view)
                        }
                    }

                    1 -> {
                        val initialAddress = (EoRegistrationRepository.addressFields.flatMap {
                            listOf("identity.$it", "operational.$it")
                        } + listOf("operational.latitude", "operational.longitude"))
                            .associateWith { key -> data.value(key) }

                        addressForm = EoAddressForm(
                            context = this,
                            initial = initialAddress
                        ).also {
                            body.addView(it.view)
                        }
                    }

                    2 -> {
                        val initialBank = (EoRegistrationRepository.bankFields + listOf("doc.bank_proof"))
                            .associateWith { key -> data.value(key) }

                        bankForm = EoBankForm(
                            context = this,
                            initial = initialBank,
                            onUploadBankProof = {
                                capture()
                                agreementAccepted = false
                                pendingDocumentType = "bank_proof"
                                documentPicker.launch(arrayOf("image/jpeg", "image/png"))
                            }
                        ).also {
                            body.addView(it.view)
                        }
                    }

                    3 -> {
                        body.addView(
                            EoDocumentsView(
                                context = this,
                                data = data,
                                onPreview = ::showDocumentPreview,
                                onUpload = { type ->
                                    if (!busy) {
                                        capture()
                                        agreementAccepted = false
                                        pendingDocumentType = type
                                        documentPicker.launch(arrayOf("image/jpeg", "image/png"))
                                    }
                                },
                                onOpenBank = {
                                    capture()
                                    reviewing = false
                                    step = 2
                                    render()
                                }
                            ).view
                        )
                    }
                }

                val bottomActions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, formUi.dp(16), 0, formUi.dp(16))
                }

                if (step > 0) {
                    bottomActions.addView(
                        formUi.textAction("Kembali") {
                            capture()
                            step--
                            render()
                        },
                        LinearLayout.LayoutParams(-2, -2).apply { marginEnd = formUi.dp(12) }
                    )
                }

                if (step < 3) {
                    bottomActions.addView(
                        formUi.action("Simpan dan lanjutkan", true) {
                            if (step == 0 && identityForm?.validate() != true) {
                                return@action
                            }
                            if (step == 1 && addressForm?.validate(addressForm?.sameAddressCheck?.isChecked == true) != true) {
                                return@action
                            }
                            if (step == 2 && bankForm?.validate() != true) {
                                return@action
                            }

                            capture()
                            val snapshot = JSONObject(data.toString())
                            val currentStep = step

                            runTask(
                                advance = true,
                                savedSection = currentStep
                            ) {
                                repository.saveStep(snapshot, currentStep)
                                repository.load()
                            }
                        },
                        LinearLayout.LayoutParams(0, -2, 1f)
                    )
                } else {
                    bottomActions.addView(
                        formUi.action("Tinjau pengajuan", true) {
                            capture()
                            val hasKtp = data.value("doc.ktp") == "tersimpan"
                            val hasSelfie = data.value("doc.selfie_ktp") == "tersimpan"
                            val hasBank = data.value("doc.bank_proof") == "tersimpan"

                            if (!hasKtp || !hasSelfie || !hasBank) {
                                notice = "Lengkapi unggahan dokumen KTP, foto diri bersama KTP, dan bukti rekening terlebih dahulu."
                                render()
                            } else {
                                reviewing = true
                                render()
                            }
                        },
                        LinearLayout.LayoutParams(0, -2, 1f)
                    )
                }

                body.addView(bottomActions)
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                safe.left, safe.top, safe.right, safe.bottom
            )

            insets
        }

        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun showDocumentPreview(title: String, docPath: String) {
        val dialog = EoDocumentPreviewDialog(this, title, docPath, data.value("_id"))
        dialog.show()
    }

    private fun renderReviewScreen(parent: LinearLayout) {
        val identityCard = formUi.section("Identitas")
        identityCard.addView(formUi.label("Nama publik: ${data.value("public_name")}"))
        identityCard.addView(formUi.label("Nama resmi: ${data.value("legal_name")}"))
        identityCard.addView(formUi.label("Penanggung jawab: ${data.value("responsible_name")} (${data.value("responsible_position")})"))
        identityCard.addView(formUi.action("Ubah", false) {
            reviewing = false
            step = 0
            render()
        }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = formUi.dp(8) } })
        parent.addView(identityCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = formUi.dp(12) })

        val addressCard = formUi.section("Alamat")
        addressCard.addView(formUi.label("Identitas: ${data.value("identity.street_address")}, ${data.value("identity.city")}"))
        addressCard.addView(formUi.label("Operasional: ${data.value("operational.street_address")}, ${data.value("operational.city")}"))
        val lat = data.value("operational.latitude")
        val lon = data.value("operational.longitude")
        if (lat.isNotBlank() && lon.isNotBlank()) {
            addressCard.addView(formUi.label("Titik lokasi: $lat, $lon"))
        }
        addressCard.addView(formUi.action("Ubah", false) {
            reviewing = false
            step = 1
            render()
        }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = formUi.dp(8) } })
        parent.addView(addressCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = formUi.dp(12) })

        val bankCard = formUi.section("Rekening")
        bankCard.addView(formUi.label("Bank: ${data.value("bank_name")}"))
        bankCard.addView(formUi.label("Nomor: ${maskedAccount(data.value("account_number"))}"))
        bankCard.addView(formUi.label("Pemilik: ${data.value("account_holder")}"))
        bankCard.addView(formUi.action("Ubah", false) {
            reviewing = false
            step = 2
            render()
        }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = formUi.dp(8) } })
        parent.addView(bankCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = formUi.dp(12) })

        val docCard = formUi.section("Dokumen")
        docCard.addView(formUi.label("KTP: ${if (data.value("doc.ktp") == "tersimpan") "Tercatat" else "Belum"}"))
        docCard.addView(formUi.label("Foto Diri: ${if (data.value("doc.selfie_ktp") == "tersimpan") "Tercatat" else "Belum"}"))
        docCard.addView(formUi.label("Bukti Rekening: ${if (data.value("doc.bank_proof") == "tersimpan") "Tercatat" else "Belum"}"))
        docCard.addView(formUi.action("Ubah", false) {
            reviewing = false
            step = 3
            render()
        }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = formUi.dp(8) } })
        parent.addView(docCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = formUi.dp(16) })

        val submitBtn = formUi.action("Kirim pengajuan", true) {
            capture()
            if (!agreementAccepted) {
                notice = "Setujui pernyataan kebenaran data dahulu."
                render()
            } else {
                val id = data.value("_id")
                runTask {
                    repository.submit(id)
                    repository.load()
                }
            }
        }.apply {
            isEnabled = agreementAccepted
        }

        agreement = CheckBox(this).also {
            it.text = "Saya menyatakan data benar dan berwenang mewakili penyelenggara ini."
            it.isChecked = agreementAccepted
            it.buttonTintList = ColorStateList.valueOf(blue)
            it.setTextColor(navy)
            it.setOnCheckedChangeListener { _, checked ->
                agreementAccepted = checked
                submitBtn.isEnabled = checked
            }
            parent.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = formUi.dp(16) })
        }

        parent.addView(submitBtn, LinearLayout.LayoutParams(-1, -2))
    }

    private fun maskedAccount(value: String): String {
        val cleaned = value.trim()
        return when {
            cleaned.isBlank() -> "Belum diisi"
            cleaned.length <= 4 -> "••••"
            else -> "•••• ${cleaned.takeLast(4)}"
        }
    }

    private fun addVerificationStatus(
        parent: LinearLayout,
        onRefresh: () -> Unit
    ) {
        val status = data.value("_status")

        val statusTitle: String
        val statusDescription: String
        val accent: Int
        val surface: Int

        when (status) {
            "approved" -> {
                statusTitle = "Organisasi disetujui"
                statusDescription =
                    "Pengajuan organisasi telah disetujui. " +
                        "Akun dapat menggunakan fitur penyelenggara " +
                        "sesuai izin yang berlaku."
                accent = Color.rgb(18, 112, 79)
                surface = Color.rgb(235, 249, 242)
            }

            "pending" -> {
                statusTitle = "Menunggu peninjauan"
                statusDescription =
                    "Pengajuan sedang diperiksa. Identitas dan " +
                        "dokumen belum dapat diubah selama proses ini."
                accent = Color.rgb(145, 92, 0)
                surface = Color.rgb(255, 248, 230)
            }

            "rejected" -> {
                statusTitle = "Pengajuan ditolak"
                statusDescription =
                    "Pengajuan belum disetujui. Periksa catatan " +
                        "peninjauan untuk mengetahui alasannya."
                accent = Color.rgb(170, 40, 40)
                surface = Color.rgb(255, 240, 240)
            }

            else -> {
                statusTitle = "Status belum dikenali"
                statusDescription =
                    "Muat ulang untuk mendapatkan status terbaru. " +
                        "Pengeditan dinonaktifkan sampai status " +
                        "pengajuan dapat dipastikan."
                accent = navy
                surface = Color.rgb(239, 244, 250)
            }
        }

        fun rounded(color: Int): android.graphics.drawable.GradientDrawable {
            return android.graphics.drawable.GradientDrawable().apply {
                setColor(color)
                cornerRadius = formUi.dp(18).toFloat()
            }
        }

        fun card(backgroundColor: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(formUi.dp(18), formUi.dp(18), formUi.dp(18), formUi.dp(18))
                background = rounded(backgroundColor)

                parent.addView(
                    this,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = formUi.dp(12)
                        bottomMargin = formUi.dp(8)
                    }
                )
            }
        }

        fun label(
            target: LinearLayout,
            value: String,
            size: Float,
            color: Int,
            bold: Boolean = false
        ): TextView {
            return TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                setLineSpacing(formUi.dp(2).toFloat(), 1f)

                if (bold) {
                    setTypeface(
                        typeface,
                        android.graphics.Typeface.BOLD
                    )
                }

                target.addView(
                    this,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = formUi.dp(8)
                    }
                )
            }
        }

        fun detail(target: LinearLayout, title: String, value: String) {
            label(
                target,
                title,
                12f,
                Color.rgb(82, 101, 120)
            ).setPadding(0, formUi.dp(8), 0, 0)

            label(
                target,
                value.trim().ifBlank { "Belum diisi" },
                16f,
                navy
            ).setTextIsSelectable(true)
        }

        val statusCard = card(surface)

        label(
            statusCard,
            "STATUS PENGAJUAN",
            12f,
            accent,
            bold = true
        )

        label(
            statusCard,
            statusTitle,
            22f,
            accent,
            bold = true
        ).also {
            ViewCompat.setAccessibilityHeading(it, true)
        }

        label(
            statusCard,
            statusDescription,
            14f,
            navy
        )

        val entityLabel = when (data.value("entity_type")) {
            "individual" -> "Perorangan"
            "community" -> "Komunitas / Organisasi nonkampus"
            "campus" -> "Organisasi kampus"
            "company" -> "Perusahaan / Badan usaha"
            "institution" -> "Yayasan / Lembaga"
            else -> "Belum tersedia"
        }

        val identityCard = card(Color.rgb(246, 249, 253))

        label(
            identityCard,
            "Identitas pengajuan",
            18f,
            navy,
            bold = true
        ).also {
            ViewCompat.setAccessibilityHeading(it, true)
        }

        detail(
            identityCard,
            "Nama publik penyelenggara",
            data.value("public_name")
        )

        detail(
            identityCard,
            "Jenis penyelenggara",
            entityLabel
        )

        detail(
            identityCard,
            if (data.value("entity_type") == "individual") {
                "Nama resmi yang tercatat"
            } else {
                "Nama resmi organisasi"
            },
            data.value("legal_name")
        )

        detail(
            identityCard,
            "Penanggung jawab",
            data.value("responsible_name")
        )

        detail(
            identityCard,
            "Jabatan",
            data.value("responsible_position")
        )

        val note = data.value("_note").trim()

        if (note.isNotBlank()) {
            val noteCard = card(Color.rgb(239, 244, 255))

            label(
                noteCard,
                "Catatan peninjauan",
                16f,
                navy,
                bold = true
            )

            label(noteCard, note, 14f, navy)
        }

        label(
            parent,
            when (status) {
                "approved" ->
                    "Identitas pengajuan ditampilkan sebagai " +
                        "ringkasan. Pengeditan setelah persetujuan " +
                        "belum tersedia."

                "pending" ->
                    "Periksa kembali halaman ini untuk melihat " +
                        "perkembangan pengajuan."

                else ->
                    "Gunakan tombol berikut untuk memuat " +
                        "status pengajuan dari server."
            },
            13f,
            Color.rgb(82, 101, 120)
        ).setPadding(0, formUi.dp(12), 0, formUi.dp(4))

        val btn = MaterialButton(this).apply {
            text = "Periksa status terbaru"
            isAllCaps = false
            cornerRadius = formUi.dp(14)
            minHeight = formUi.dp(52)
            backgroundTintList = ColorStateList.valueOf(blue)
            setTextColor(Color.WHITE)
            setOnClickListener { onRefresh() }
        }
        parent.addView(btn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = formUi.dp(8) })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        capture()

        outState.putInt("step", step)
        outState.putBoolean("reviewing", reviewing)
        outState.putString("form", data.toString())
        outState.putBoolean("agreement", agreementAccepted)
        outState.putString("document_type", pendingDocumentType)

        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
