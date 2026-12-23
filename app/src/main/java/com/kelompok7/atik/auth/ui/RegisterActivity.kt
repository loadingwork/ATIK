package com.kelompok7.atik.auth

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.kelompok7.atik.R

class RegisterActivity : AppCompatActivity() {

    private lateinit var draft: RegistrationDraft
    private lateinit var registerViewModel: RegisterViewModel
    private lateinit var fieldsContainer: LinearLayout
    private lateinit var continueButton: MaterialButton
    private lateinit var backButton: MaterialButton

    private val inputs =
        linkedMapOf<RegistrationField, Pair<TextInputLayout, TextInputEditText>>()

    private var agreement: CheckBox? = null

    private val isOrganizer: Boolean
        get() = intent.getStringExtra(EXTRA_ACCOUNT_ROLE) == ROLE_EO

    private val steps: List<RegistrationStep>
        get() = RegistrationForm.steps(isOrganizer)

    private val verificationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            draft.emailVerified = true
            draft.values.remove("password")
            draft.values.remove("confirmation")

            renderStep()
            showVerifiedInformation()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        setContentView(R.layout.activity_register)

        draft = ViewModelProvider(this)[RegistrationDraft::class.java]

        registerViewModel = ViewModelProvider(this)[
            RegisterViewModel::class.java
        ]

        fieldsContainer = findViewById(R.id.registerFields)
        continueButton = findViewById(R.id.btnRegisterContinue)
        backButton = findViewById(R.id.btnRegisterBack)

        applyWindowInsets()
        setupNavigation()
        renderStep()
        observeRegistration()
    }

    private fun setupNavigation() {
        continueButton.setOnClickListener {
            handleContinue()
        }

        backButton.setOnClickListener {
            handleBack()
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBack()
                }
            }
        )
    }

    private fun handleContinue() {
        if (draft.emailVerified) {
            showVerifiedInformation()
            return
        }

        when (val state = registerViewModel.state.value) {
            RegisterState.Loading -> return

            is RegisterState.AwaitingVerification -> {
                openVerification(state.email)
                return
            }

            else -> Unit
        }

        saveCurrentFields()

        if (!validateCurrentFields()) {
            return
        }

        if (draft.currentStep < steps.lastIndex) {
            draft.currentStep++
            renderStep()
        } else {
            showReview()
        }
    }

    private fun renderStep() {
        draft.currentStep = draft.currentStep.coerceIn(steps.indices)
        val step = steps[draft.currentStep]

        inputs.clear()
        agreement = null
        fieldsContainer.removeAllViews()

        findViewById<TextView>(R.id.tvRegisterRole).setText(
            if (isOrganizer) {
                R.string.register_role_eo
            } else {
                R.string.register_role_buyer
            }
        )

        findViewById<TextView>(R.id.tvRegisterTitle).text = step.title

        findViewById<TextView>(R.id.tvRegisterDescription).text =
            step.description

        findViewById<TextView>(R.id.tvRegisterStep).text = getString(
            R.string.register_step,
            draft.currentStep + 1,
            steps.size
        )

        findViewById<LinearProgressIndicator>(
            R.id.registerProgress
        ).apply {
            max = steps.size
            progress = draft.currentStep + 1
        }

        step.fields.forEach { field ->
            addField(field)
        }

        if (draft.currentStep == steps.lastIndex) {
            addAgreement()
        }

        updateControls(registerViewModel.state.value)

        findViewById<View>(R.id.registerScroll).scrollTo(0, 0)
    }

    private fun addField(field: RegistrationField) {
        val label = TextView(this).apply {
            text = field.label + if (field.required) " *" else " (opsional)"
            textSize = 15f

            setTextColor(
                ContextCompat.getColor(
                    this@RegisterActivity,
                    R.color.auth_heading
                )
            )
        }

        fieldsContainer.addView(
            label,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        )

        val inputLayout = TextInputLayout(
            this,
            null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            isHintEnabled = false
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE

            val radius = dp(12).toFloat()
            setBoxCornerRadii(radius, radius, radius, radius)

            ContextCompat.getColorStateList(
                this@RegisterActivity,
                R.color.auth_input_stroke
            )?.let { colors ->
                setBoxStrokeColorStateList(colors)
            }

            if (field.input == RegistrationInput.PASSWORD) {
                endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
            }
        }

        val editText = TextInputEditText(inputLayout.context).apply {
            id = View.generateViewId()
            isSaveEnabled = false
            minHeight = dp(56)
            textSize = 16f

            inputType = when (field.input) {
                RegistrationInput.EMAIL ->
                    InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS

                RegistrationInput.PHONE ->
                    InputType.TYPE_CLASS_PHONE

                RegistrationInput.PASSWORD ->
                    InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_VARIATION_PASSWORD

                RegistrationInput.TEXT ->
                    InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_FLAG_CAP_WORDS
            }

            setSingleLine(true)
            setText(draft.values[field.key].orEmpty())
        }

        label.labelFor = editText.id
        inputLayout.addView(editText)

        fieldsContainer.addView(
            inputLayout,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(6)
            }
        )

        inputs[field] = inputLayout to editText
    }

    private fun addAgreement() {
        agreement = CheckBox(this).apply {
            text = "Saya sudah memeriksa data yang saya isi."
            isChecked = draft.acceptedTerms

            setOnCheckedChangeListener { _, checked ->
                draft.acceptedTerms = checked

                if (checked) {
                    error = null
                }
            }
        }

        fieldsContainer.addView(agreement)
    }

    private fun saveCurrentFields() {
        if (draft.emailVerified) {
            return
        }

        inputs.forEach { (field, views) ->
            val value = views.second.text?.toString().orEmpty()

            draft.values[field.key] =
                if (field.input == RegistrationInput.PASSWORD) {
                    value
                } else {
                    value.trim()
                }
        }
    }

    private fun validateCurrentFields(): Boolean {
        var firstInvalid: TextInputEditText? = null

        inputs.forEach { (field, views) ->
            val value = draft.values[field.key].orEmpty()
            val error = fieldError(field, value)

            views.first.error = error

            if (error != null && firstInvalid == null) {
                firstInvalid = views.second
            }
        }

        firstInvalid?.requestFocus()

        if (firstInvalid != null) {
            return false
        }

        if (
            draft.currentStep == steps.lastIndex &&
            !draft.acceptedTerms
        ) {
            agreement?.error = "Konfirmasi pemeriksaan data terlebih dahulu."
            agreement?.requestFocus()
            return false
        }

        return true
    }

    private fun fieldError(
        field: RegistrationField,
        value: String
    ): String? {
        if (value.isBlank()) {
            return if (field.required) "Wajib diisi." else null
        }

        val cleanPhone = value
            .replace(" ", "")
            .replace("-", "")

        return when {
            field.key == "fullName" &&
                    value.trim().length !in 2..150 ->
                "Nama harus terdiri dari 2–150 karakter."

            field.input == RegistrationInput.EMAIL &&
                    !Patterns.EMAIL_ADDRESS.matcher(value).matches() ->
                "Alamat email belum valid."

            field.input == RegistrationInput.PHONE &&
                    !Regex("^(\\+62|62|0)[0-9]{8,12}$").matches(cleanPhone) ->
                "Gunakan nomor Indonesia, misalnya 081234567890."

            field.key == "postalCode" &&
                    !Regex("^[0-9]{5}$").matches(value) ->
                "Kode pos harus 5 angka."

            field.key == "bankNumber" &&
                    !Regex("^[0-9]{5,30}$").matches(value) ->
                "Nomor rekening harus berupa 5–30 angka."

            field.key == "password" &&
                    (
                            value.length !in 10..128 ||
                                    !value.any {
                                        it in 'a'..'z' || it in 'A'..'Z'
                                    } ||
                                    !value.any { it in '0'..'9' }
                            ) ->
                "Gunakan 10–128 karakter, termasuk huruf dan angka."

            field.key == "confirmation" &&
                    value != draft.values["password"] ->
                "Konfirmasi kata sandi belum sama."

            else -> null
        }
    }

    private fun showReview() {
        val ink = android.graphics.Color.parseColor("#142D40")
        val muted = android.graphics.Color.parseColor("#5C6C7C")
        val blue = android.graphics.Color.parseColor("#155EEF")
        val white = android.graphics.Color.WHITE
        val line = android.graphics.Color.parseColor("#DFE7F0")

        fun rounded(
            color: Int,
            radius: Int,
            border: Int? = null
        ): android.graphics.drawable.GradientDrawable {
            return android.graphics.drawable.GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(radius).toFloat()
                border?.let { setStroke(dp(1), it) }
            }
        }

        fun text(
            value: String,
            size: Float,
            color: Int,
            bold: Boolean = false
        ): android.widget.TextView {
            return android.widget.TextView(this).apply {
                this.text = value
                textSize = size
                setTextColor(color)
                if (bold) {
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }
                setLineSpacing(dp(2).toFloat(), 1f)
            }
        }

        fun rowParams(
            top: Int = 0,
            bottom: Int = 0
        ): android.widget.LinearLayout.LayoutParams {
            return android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(top)
                bottomMargin = dp(bottom)
            }
        }

        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(12))
            background = rounded(white, 24)
        }

        val content = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }

        val title = text("Periksa data akun", 22f, ink, bold = true)
        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true)
        content.addView(title, rowParams())

        content.addView(
            text(
                "Pastikan nama dan email sudah benar sebelum melanjutkan.",
                14f,
                muted
            ),
            rowParams(top = 8, bottom = 20)
        )

        val details = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(4))
            background = rounded(
                android.graphics.Color.parseColor("#F8FAFC"),
                16,
                line
            )
        }

        val visibleFields = steps
            .flatMap { it.fields }
            .filter { it.input != RegistrationInput.PASSWORD }

        visibleFields.forEachIndexed { index, field ->
            if (index > 0) {
                details.addView(
                    android.view.View(this).apply {
                        setBackgroundColor(line)
                        importantForAccessibility =
                            android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    },
                    android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(1)
                    )
                )
            }

            val rawValue = draft.values[field.key].orEmpty()
            val displayedValue = when {
                rawValue.isBlank() -> "Belum diisi"
                field.key == "bankNumber" -> "•••• ${rawValue.takeLast(4)}"
                else -> rawValue
            }

            val fieldGroup = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(0, dp(12), 0, dp(12))
            }

            fieldGroup.addView(
                text(field.label, 12f, muted),
                rowParams()
            )

            fieldGroup.addView(
                text(displayedValue, 16f, ink, bold = true).apply {
                    setTextIsSelectable(true)
                },
                rowParams(top = 4)
            )

            details.addView(fieldGroup, rowParams())
        }

        content.addView(details, rowParams())

        val guidance = if (isOrganizer) {
            "Setelah verifikasi email dan masuk, lengkapi profil " +
                "organisasi untuk mengajukan verifikasi EO. " +
                "Pembuatan akun belum memberikan persetujuan EO."
        } else {
            "Setelah membuat akun, lanjutkan verifikasi email. " +
                "Profil dapat dilengkapi setelah masuk."
        }

        content.addView(
            text(guidance, 13f, ink).apply {
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = rounded(
                    android.graphics.Color.parseColor("#EEF4FF"),
                    12
                )
            },
            rowParams(top = 16, bottom = 8)
        )

        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = true
            clipToPadding = false
            addView(content)
        }

        root.addView(scroll, rowParams())

        val primary = com.google.android.material.button.MaterialButton(
            this
        ).apply {
            this.text = "Buat akun"
            isAllCaps = false
            textSize = 16f
            minHeight = dp(52)
            minimumHeight = dp(52)
            cornerRadius = dp(14)
            backgroundTintList =
                android.content.res.ColorStateList.valueOf(blue)
            setTextColor(white)
            insetTop = 0
            insetBottom = 0
        }

        root.addView(primary, rowParams(top = 16))

        val secondary = com.google.android.material.button.MaterialButton(
        this,
        null,
        androidx.appcompat.R.attr.borderlessButtonStyle
    ).apply {
            this.text = "Perbaiki data"
            isAllCaps = false
            textSize = 14f
            minHeight = dp(48)
            minimumHeight = dp(48)
            setTextColor(blue)
        }

        root.addView(secondary, rowParams(top = 4))

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(root)
            .create()

        primary.setOnClickListener {
            primary.isEnabled = false
            dialog.dismiss()
            submitRegistration()
        }

        secondary.setOnClickListener {
            dialog.dismiss()
        }

        dialog.setOnShowListener {
            dialog.window?.apply {
                setBackgroundDrawable(
                    android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.TRANSPARENT
                    )
                )

                val metrics = resources.displayMetrics
                val dialogWidth = minOf(
                    metrics.widthPixels - dp(32),
                    dp(420)
                )

                setLayout(
                    dialogWidth,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                )

                val contentWidth =
                    (dialogWidth - dp(48)).coerceAtLeast(dp(1))

                scroll.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(
                        contentWidth,
                        android.view.View.MeasureSpec.EXACTLY
                    ),
                    android.view.View.MeasureSpec.makeMeasureSpec(
                        0,
                        android.view.View.MeasureSpec.UNSPECIFIED
                    )
                )

                val maxScrollHeight = (metrics.heightPixels * 0.48f)
                    .toInt()
                    .coerceAtLeast(dp(1))

                scroll.layoutParams = scroll.layoutParams.apply {
                    height = minOf(
                        scroll.measuredHeight,
                        maxScrollHeight
                    )
                }

                scroll.requestLayout()
            }
        }

        dialog.show()
    }

    private fun submitRegistration() {
        registerViewModel.register(
            fullName = draft.values["fullName"].orEmpty(),
            email = draft.values["email"].orEmpty(),
            password = draft.values["password"].orEmpty(),
            accountRole = if (isOrganizer) ROLE_EO else ROLE_BUYER
        )
    }

    private fun observeRegistration() {
        registerViewModel.state.observe(this) { state ->
            updateControls(state)

            if (state is RegisterState.Failed) {
                AlertDialog.Builder(this)
                    .setTitle("Pendaftaran belum berhasil")
                    .setMessage(state.message)
                    .setPositiveButton("Mengerti", null)
                    .show()
            }
        }
    }

    private fun updateControls(state: RegisterState?) {
        val isLoading = state == RegisterState.Loading
        val isAwaiting = state is RegisterState.AwaitingVerification

        val lockForm =
            isLoading || isAwaiting || draft.emailVerified

        inputs.values.forEach { views ->
            views.first.isEnabled = !lockForm
            views.second.isEnabled = !lockForm
        }

        agreement?.isEnabled = !lockForm
        backButton.isEnabled = !isLoading

        continueButton.isEnabled = !isLoading

        continueButton.text = when {
            draft.emailVerified -> "Email terverifikasi"

            isLoading -> "Membuat akun..."

            isAwaiting -> "Masukkan kode verifikasi"

            draft.currentStep == steps.lastIndex -> "Tinjau data"

            else -> getString(R.string.register_continue)
        }
    }

    private fun openVerification(email: String) {
        val verificationIntent = Intent(
            this,
            VerifyEmailActivity::class.java
        ).putExtra(
            VerifyEmailActivity.EXTRA_EMAIL,
            email
        )

        verificationLauncher.launch(verificationIntent)
    }

    private fun showVerifiedInformation() {
        AlertDialog.Builder(this)
            .setTitle("Email berhasil diverifikasi")
            .setMessage(
                "Akun autentikasi sudah diverifikasi.\n\n" +
                        "Data tambahan belum tersimpan ke database. " +
                        "Isian sementara tetap dipertahankan selama " +
                        "halaman ini terbuka.\n\n" +
                        "Untuk akun EO, verifikasi email belum berarti " +
                        "EO disetujui oleh admin."
            )
            .setPositiveButton("Mengerti", null)
            .show()
    }

    private fun handleBack() {
        when {
            registerViewModel.state.value == RegisterState.Loading -> {
                return
            }

            draft.emailVerified -> {
                confirmExit(
                    "Email sudah diverifikasi. Keluar akan menghapus " +
                            "isian tambahan yang belum tersimpan, tetapi " +
                            "tidak menghapus akun di server."
                )
            }

            registerViewModel.state.value
                    is RegisterState.AwaitingVerification -> {
                confirmExit(
                    "Pendaftaran sedang menunggu verifikasi email.\n\n" +
                            "Keluar akan menghapus isian sementara, tetapi " +
                            "tidak membatalkan akun yang mungkin sudah " +
                            "dibuat di server."
                )
            }

            else -> goBack()
        }
    }

    private fun goBack() {
        saveCurrentFields()

        if (draft.currentStep > 0) {
            draft.currentStep--
            renderStep()
            return
        }

        confirmExit("Isian sementara akan dibuang.")
    }

    private fun confirmExit(message: String) {
        AlertDialog.Builder(this)
            .setTitle("Keluar dari pendaftaran?")
            .setMessage(message)
            .setNegativeButton("Tetap di sini", null)
            .setPositiveButton("Keluar") { _, _ ->
                draft.values.clear()
                finish()
            }
            .show()
    }

    override fun onPause() {
        if (::draft.isInitialized) {
            saveCurrentFields()
        }

        super.onPause()
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.registerRoot)

        val initialLeft = root.paddingLeft
        val initialTop = root.paddingTop
        val initialRight = root.paddingRight
        val initialBottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safeArea = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                initialLeft + safeArea.left,
                initialTop + safeArea.top,
                initialRight + safeArea.right,
                initialBottom + safeArea.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density + 0.5f).toInt()
    }

    companion object {
        const val EXTRA_ACCOUNT_ROLE = "account_role"
        const val ROLE_BUYER = "buyer"
        const val ROLE_EO = "eo"
    }
}