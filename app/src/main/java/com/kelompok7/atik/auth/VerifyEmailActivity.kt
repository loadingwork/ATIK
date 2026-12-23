package com.kelompok7.atik.auth

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.AuthSessionStore

class VerifyEmailActivity : AppCompatActivity() {

    private lateinit var viewModel: VerifyEmailViewModel
    private lateinit var codeLayout: TextInputLayout
    private lateinit var codeInput: TextInputEditText
    private lateinit var verifyButton: MaterialButton
    private lateinit var backButton: MaterialButton
    private lateinit var statusView: TextView

    private var isOpeningProfile = false

    private val email: String
        get() = intent.getStringExtra(EXTRA_EMAIL).orEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_verify_email)

        if (email.isBlank()) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        bindViews()
        applyWindowInsets()

        viewModel = ViewModelProvider(this)[
            VerifyEmailViewModel::class.java
        ]

        findViewById<TextView>(R.id.tvVerificationEmail).text =
            "Masukkan kode verifikasi dari email untuk:\n$email"

        setupActions()
        observeVerification()
    }

    private fun bindViews() {
        codeLayout = findViewById(R.id.verificationCodeLayout)
        codeInput = findViewById(R.id.etVerificationCode)
        verifyButton = findViewById(R.id.btnVerifyEmail)
        backButton = findViewById(R.id.btnVerificationBack)
        statusView = findViewById(R.id.tvVerificationStatus)
    }

    private fun setupActions() {
        verifyButton.setOnClickListener {
            if (viewModel.state.value == VerifyEmailState.Verified) {
                openProfile()
            } else {
                submitCode()
            }
        }

        backButton.setOnClickListener {
            closePage()
        }

        codeInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (viewModel.state.value != VerifyEmailState.Verified) {
                    submitCode()
                }

                true
            } else {
                false
            }
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    closePage()
                }
            }
        )
    }

    private fun submitCode() {
        if (viewModel.state.value == VerifyEmailState.Loading) {
            return
        }

        val code = codeInput.text?.toString().orEmpty().trim()

        if (!Regex("^[0-9]{8}$").matches(code)) {
            codeLayout.error = "Masukkan kode 8 digit."
            codeInput.requestFocus()
            return
        }

        codeLayout.error = null

        ViewCompat.getWindowInsetsController(
            findViewById(R.id.verifyEmailRoot)
        )?.hide(WindowInsetsCompat.Type.ime())

        viewModel.verify(
            email = email,
            code = code
        )
    }

    private fun observeVerification() {
        viewModel.state.observe(this) { state ->
            val isLoading = state == VerifyEmailState.Loading
            val isVerified = state == VerifyEmailState.Verified

            codeInput.isEnabled = !isLoading && !isVerified
            verifyButton.isEnabled = !isLoading
            backButton.isEnabled = !isLoading

            backButton.visibility =
                if (isVerified) View.GONE else View.VISIBLE

            verifyButton.text = when (state) {
                VerifyEmailState.Loading -> "Memverifikasi..."
                VerifyEmailState.Verified -> "Lanjutkan"
                else -> "Verifikasi email"
            }

            codeLayout.error = null

            when (state) {
                VerifyEmailState.Idle -> {
                    statusView.visibility = View.GONE
                }

                VerifyEmailState.Loading -> {
                    showStatus("Sedang memeriksa kode...")
                }

                VerifyEmailState.Verified -> {
                    codeInput.text?.clear()
                    showStatus("Email berhasil diverifikasi.")
                    openProfile()
                }

                is VerifyEmailState.Failed -> {
                    showStatus(state.message)
                }
            }
        }
    }

    private fun showStatus(message: String) {
        statusView.text = message
        statusView.visibility = View.VISIBLE
    }

    private fun openProfile() {
        if (isOpeningProfile) {
            return
        }

        val hasValidSession = runCatching {
            AuthSessionStore.requireValidSession()
        }.isSuccess

        if (!hasValidSession) {
            showStatus(
                "Sesi tidak tersedia. Kembali ke halaman login " +
                        "untuk masuk menggunakan akunmu."
            )
            return
        }

        isOpeningProfile = true

        val profileIntent = Intent(
            this,
            ProfileActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        startActivity(profileIntent)
        finish()
    }

    private fun closePage() {
        when (viewModel.state.value) {
            VerifyEmailState.Loading -> return

            VerifyEmailState.Verified -> {
                openProfile()
            }

            else -> {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.verifyEmailRoot)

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

    companion object {
        const val EXTRA_EMAIL = "verification_email"
    }
}