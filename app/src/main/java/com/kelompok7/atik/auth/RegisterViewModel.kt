package com.kelompok7.atik.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.kelompok7.atik.auth.data.AuthRepository
import com.kelompok7.atik.data.remote.SupabaseResponse
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Status proses pendaftaran.
 */
sealed class RegisterState {

    object Idle : RegisterState()

    object Loading : RegisterState()

    data class AwaitingVerification(
        val email: String
    ) : RegisterState()

    data class Failed(
        val message: String
    ) : RegisterState()
}

/**
 * Mengurus proses pendaftaran di thread latar belakang.
 * Password dan respons autentikasi tidak ditulis ke log.
 */
class RegisterViewModel : ViewModel() {

    private val repository = AuthRepository()
    private val executor = Executors.newSingleThreadExecutor()

    private val mutableState =
        MutableLiveData<RegisterState>(RegisterState.Idle)

    val state: LiveData<RegisterState> = mutableState

    fun register(
        fullName: String,
        email: String,
        password: String,
        accountRole: String
    ) {
        when (mutableState.value) {
            RegisterState.Loading,
            is RegisterState.AwaitingVerification -> return

            else -> Unit
        }

        mutableState.value = RegisterState.Loading

        executor.execute {
            val result = try {
                val response = repository.signUp(
                    fullName = fullName,
                    email = email,
                    password = password,
                    accountRole = accountRole
                )

                if (response.isSuccessful) {
                    // Respons sukses belum membuktikan email diterima.
                    RegisterState.AwaitingVerification(
                        email = email.trim()
                    )
                } else {
                    RegisterState.Failed(
                        message = signupErrorMessage(response)
                    )
                }
            } catch (exception: IllegalArgumentException) {
                RegisterState.Failed(
                    message = exception.message
                        ?: "Periksa kembali data pendaftaran."
                )
            } catch (exception: IOException) {
                val detail = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Koneksi ke server gagal."
                RegisterState.Failed(
                    message = "Tidak dapat terhubung ke server.\n\n" +
                            "$detail\n\n" +
                            "Pastikan koneksi internet aktif dan ATIK_SUPABASE_URL di local.properties sudah benar."
                )
            } catch (exception: Exception) {
                RegisterState.Failed(
                    message = "Pendaftaran belum dapat diproses. " +
                            "Periksa konfigurasi aplikasi."
                )
            }

            mutableState.postValue(result)
        }
    }

    private fun signupErrorMessage(
        response: SupabaseResponse
    ): String {
        val json = runCatching {
            response.jsonObject()
        }.getOrNull()

        val rawCode = json?.optString("error_code")
            ?.takeIf { it.isNotBlank() }
            ?: json?.optString("code").orEmpty()

        // Hanya tampilkan kode error yang formatnya aman.
        val safeCode = rawCode.takeIf {
            it.length in 1..80 &&
                    Regex("^[A-Za-z0-9_-]+$").matches(it)
        } ?: "tidak_tersedia"

        // Pesan mentah hanya dipakai untuk identifikasi.
        // Jangan ditampilkan atau dicetak ke log.
        val serverMessage = listOf(
            json?.optString("msg").orEmpty(),
            json?.optString("message").orEmpty(),
            json?.optString("error_description").orEmpty()
        ).joinToString(" ")

        val explanation = when {
            serverMessage.contains(
                "invalid api key",
                ignoreCase = true
            ) ->
                "Server menyatakan API key tidak valid. " +
                        "Periksa pasangan Project URL dan Publishable key."

            rawCode == "signup_disabled" ->
                "Pendaftaran akun dinonaktifkan di Supabase."

            rawCode == "email_provider_disabled" ->
                "Provider email belum diaktifkan."

            rawCode == "captcha_failed" ->
                "Server meminta verifikasi CAPTCHA yang " +
                        "belum ditangani aplikasi."

            rawCode == "email_address_invalid" ->
                "Alamat email tidak valid."

            rawCode == "email_address_not_authorized" ->
                "Pengiriman ke alamat email ini belum diizinkan. " +
                        "Periksa konfigurasi SMTP Supabase."

            rawCode == "weak_password" ->
                "Password belum memenuhi persyaratan server."

            rawCode == "user_already_exists" ->
                "Pendaftaran tidak dapat dilanjutkan. " +
                        "Coba masuk menggunakan akun yang sudah ada."

            response.statusCode == 429 ->
                "Terlalu banyak permintaan. " +
                        "Tunggu sebelum mencoba kembali."

            response.statusCode >= 500 ->
                "Server belum dapat memproses pendaftaran. " +
                        "Periksa Auth Logs dan konfigurasi SMTP Supabase."

            response.statusCode == 401 ||
                    response.statusCode == 403 ->
                "Server menolak permintaan. " +
                        "Penyebab pastinya perlu diperiksa dari kode berikut."

            else ->
                "Permintaan belum berhasil. " +
                        "Periksa kode penolakan berikut."
        }

        return "$explanation\n\n" +
                "HTTP: ${response.statusCode}\n" +
                "Kode: $safeCode"
    }

    override fun onCleared() {
        executor.shutdown()
        super.onCleared()
    }
}