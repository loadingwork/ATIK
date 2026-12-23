package com.kelompok7.atik.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.kelompok7.atik.MainActivity
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.AuthSessionStore

class LoginActivity : AppCompatActivity() {

    private lateinit var viewModel: LoginViewModel

    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout

    private lateinit var emailInput: TextInputEditText
    private lateinit var passwordInput: TextInputEditText

    private lateinit var loginButton: MaterialButton
    private lateinit var registerButton: MaterialButton
    private lateinit var roleGroup: MaterialButtonToggleGroup

    private var isOpeningHome = false

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)

        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)

        enableEdgeToEdge()

        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        setContentView(R.layout.activity_login)

        bindViews()

        viewModel = ViewModelProvider(this)[LoginViewModel::class.java]

        applyWindowInsets()
        setupActions()
        setupSystemBack()
        observeLogin()
    }

    private fun bindViews() {
        emailLayout = findViewById(R.id.emailInputLayout)
        passwordLayout = findViewById(R.id.passwordInputLayout)

        emailInput = findViewById(R.id.etLoginEmail)
        passwordInput = findViewById(R.id.etLoginPassword)

        loginButton = findViewById(R.id.btnLogin)
        registerButton = findViewById(R.id.btnOpenRegister)
        roleGroup = findViewById(R.id.loginRoleGroup)
    }

    private fun setupActions() {
        loginButton.setOnClickListener {
            if (viewModel.state.value == LoginState.SignedIn) {
                openHome()
            } else {
                submitLogin()
            }
        }

        passwordInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (viewModel.state.value != LoginState.SignedIn) {
                    submitLogin()
                }

                true
            } else {
                false
            }
        }

        registerButton.setOnClickListener {
            if (
                viewModel.state.value == LoginState.Loading ||
                viewModel.state.value == LoginState.SignedIn
            ) {
                return@setOnClickListener
            }

            val selectedRole = if (
                roleGroup.checkedButtonId == R.id.btnRoleEo
            ) {
                RegisterActivity.ROLE_EO
            } else {
                RegisterActivity.ROLE_BUYER
            }

            val registerIntent = Intent(
                this,
                RegisterActivity::class.java
            ).putExtra(
                RegisterActivity.EXTRA_ACCOUNT_ROLE,
                selectedRole
            )

            startActivity(registerIntent)
        }
    }

    private fun submitLogin() {
        if (viewModel.state.value == LoginState.Loading) {
            return
        }

        val email = emailInput.text?.toString().orEmpty().trim()
        val password = passwordInput.text?.toString().orEmpty()

        emailLayout.error = null
        passwordLayout.error = null

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailLayout.error = "Masukkan alamat email yang valid."
            emailInput.requestFocus()
            return
        }

        if (password.isEmpty()) {
            passwordLayout.error = "Masukkan password."
            passwordInput.requestFocus()
            return
        }

        ViewCompat.getWindowInsetsController(
            findViewById(R.id.loginRoot)
        )?.hide(WindowInsetsCompat.Type.ime())

        val selectedRole = if (roleGroup.checkedButtonId == R.id.btnRoleEo) {
            "eo"
        } else {
            "buyer"
        }

        viewModel.signIn(
            email = email,
            password = password,
            selectedRole = selectedRole,
            context = applicationContext
        )
    }

    private fun observeLogin() {
        viewModel.state.observe(this) { state ->
            updateControls(state)

            when (state) {
                LoginState.SignedIn -> {
                    passwordInput.text?.clear()
                    openHome()
                }

                is LoginState.Failed -> {
                    AlertDialog.Builder(this)
                        .setTitle("Belum berhasil masuk")
                        .setMessage(state.message)
                        .setPositiveButton("Mengerti", null)
                        .show()
                }

                else -> Unit
            }
        }
    }

    private fun updateControls(state: LoginState) {
        val isLoading = state == LoginState.Loading
        val isSignedIn = state == LoginState.SignedIn
        val lockInputs = isLoading || isSignedIn

        emailLayout.isEnabled = !lockInputs
        passwordLayout.isEnabled = !lockInputs

        emailInput.isEnabled = !lockInputs
        passwordInput.isEnabled = !lockInputs

        registerButton.isEnabled = !lockInputs

        for (index in 0 until roleGroup.childCount) {
            roleGroup.getChildAt(index).isEnabled = !lockInputs
        }

        loginButton.isEnabled = !isLoading

        loginButton.text = when (state) {
            LoginState.Loading -> "Sedang masuk..."
            LoginState.SignedIn -> "Buka beranda"
            else -> getString(R.string.auth_login_action)
        }
    }

    private fun openHome() {
        if (isOpeningHome) {
            return
        }

        val hasValidSession = runCatching {
            AuthSessionStore.requireValidSession()
        }.isSuccess

        if (!hasValidSession) {
            AlertDialog.Builder(this)
                .setTitle("Sesi tidak tersedia")
                .setMessage(
                    "Sesi login tidak tersedia atau sudah kedaluwarsa. " +
                            "Tutup dan buka kembali aplikasi untuk login ulang."
                )
                .setPositiveButton("Mengerti", null)
                .show()

            return
        }

        isOpeningHome = true

        val isEoTab = roleGroup.checkedButtonId == R.id.btnRoleEo
        val targetClass = if (isEoTab) {
            com.kelompok7.atik.eo.EoHomeActivity::class.java
        } else {
            MainActivity::class.java
        }

        val homeIntent = Intent(this, targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        startActivity(homeIntent)
        finish()
    }

    private fun setupSystemBack() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (viewModel.state.value == LoginState.Loading) {
                        return
                    }

                    finishAffinity()
                }
            }
        )
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.loginRoot)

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
}