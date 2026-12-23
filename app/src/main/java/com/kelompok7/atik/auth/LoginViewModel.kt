package com.kelompok7.atik.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.kelompok7.atik.auth.data.AuthRepository
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseResponse
import java.io.IOException
import java.util.concurrent.Executors

sealed class LoginState {

    object Idle : LoginState()

    object Loading : LoginState()

    object SignedIn : LoginState()

    data class Failed(
        val message: String
    ) : LoginState()
}

class LoginViewModel : ViewModel() {

    private val repository = AuthRepository()
    private val executor = Executors.newSingleThreadExecutor()

    private val mutableState =
        MutableLiveData<LoginState>(LoginState.Idle)

    val state: LiveData<LoginState> = mutableState

    fun signIn(
        email: String,
        password: String,
        selectedRole: String = "buyer",
        context: android.content.Context? = null
    ) {
        when (mutableState.value) {
            LoginState.Loading,
            LoginState.SignedIn -> return

            else -> Unit
        }

        mutableState.value = LoginState.Loading
        AuthSessionStore.clear()

        executor.execute {
            val result = try {
                val response = repository.signIn(
                    email = email,
                    password = password
                )

                if (response.isSuccessful) {
                    AuthSessionStore.saveFromAuthResponse(
                        response.jsonObject()
                    )

                    val profile = com.kelompok7.atik.auth.data.ProfileRepository().load()
                    val actualRole = profile.accountRole.lowercase().trim()

                    if (selectedRole == "eo" && actualRole != "eo") {
                        AuthSessionStore.clear()
                        LoginState.Failed(
                            "Akun ini terdaftar sebagai Pembeli, bukan Penyelenggara (EO). Silakan masuk melalui tab Pembeli atau daftar akun EO baru."
                        )
                    } else {
                        if (context != null) {
                            val session = AuthSessionStore.requireValidSession()
                            val prefs = context.getSharedPreferences("atik_account_mode", android.content.Context.MODE_PRIVATE)
                            if (selectedRole == "eo" && actualRole == "eo") {
                                prefs.edit().putBoolean("eo_${session.userId}", true).apply()
                            } else {
                                prefs.edit().putBoolean("eo_${session.userId}", false).apply()
                            }
                        }
                        LoginState.SignedIn
                    }
                } else {
                    LoginState.Failed(
                        message = loginErrorMessage(response)
                    )
                }
            } catch (exception: IllegalArgumentException) {
                LoginState.Failed(
                    message = exception.message
                        ?: "Periksa email dan password."
                )
            } catch (exception: IOException) {
                val detail = exception.message?.takeIf { it.isNotBlank() }
                LoginState.Failed(
                    message = if (detail != null) {
                        "Koneksi gagal: $detail"
                    } else {
                        "Koneksi gagal. Periksa internet dan coba kembali."
                    }
                )
            } catch (exception: Exception) {
                LoginState.Failed(
                    message = "Login belum dapat diselesaikan. " +
                            "Periksa konfigurasi aplikasi."
                )
            }

            if (result is LoginState.Failed) {
                AuthSessionStore.clear()
            }

            mutableState.postValue(result)
        }
    }

    private fun loginErrorMessage(
        response: SupabaseResponse
    ): String {
        val json = runCatching { response.jsonObject() }.getOrNull()

        val errorCode = json?.optString("error_code")
            ?.takeIf { it.isNotBlank() }
            ?: json?.optString("error")
            ?: ""

        val serverMessage = listOf(
            json?.optString("error_description").orEmpty(),
            json?.optString("message").orEmpty(),
            json?.optString("msg").orEmpty()
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        return when {
            serverMessage.contains("invalid api key", ignoreCase = true) ||
                    serverMessage.contains("invalid publishable key", ignoreCase = true) ->
                "Server menyatakan API key tidak valid. Periksa Publishable key pada local.properties."

            errorCode == "invalid_credentials" ||
                    serverMessage.contains("invalid login credentials", ignoreCase = true) ->
                "Email atau password tidak cocok."

            errorCode == "email_not_confirmed" ->
                "Email belum diverifikasi. Selesaikan verifikasi email terlebih dahulu."

            errorCode == "email_provider_disabled" ->
                "Login menggunakan email sedang tidak tersedia."

            errorCode == "captcha_failed" ->
                "Login memerlukan verifikasi tambahan yang belum terhubung di aplikasi."

            response.statusCode == 429 ->
                "Terlalu banyak percobaan. Tunggu sebentar sebelum mencoba kembali."

            response.statusCode == 401 || response.statusCode == 403 ->
                if (serverMessage.isNotBlank()) {
                    "Permintaan login ditolak: $serverMessage"
                } else {
                    "Permintaan login ditolak. Periksa email/password atau konfigurasi aplikasi."
                }

            response.statusCode >= 500 ->
                "Server sedang mengalami kendala. Coba kembali nanti."

            else ->
                if (serverMessage.isNotBlank()) {
                    "Login belum berhasil: $serverMessage (HTTP ${response.statusCode})"
                } else {
                    "Login belum berhasil. HTTP: ${response.statusCode}."
                }
        }
    }

    override fun onCleared() {
        executor.shutdown()
        super.onCleared()
    }
}