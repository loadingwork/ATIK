package com.kelompok7.atik.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.kelompok7.atik.auth.data.AuthRepository
import com.kelompok7.atik.auth.data.AuthSessionStore
import java.io.IOException
import java.util.concurrent.Executors

sealed class VerifyEmailState {

    object Idle : VerifyEmailState()

    object Loading : VerifyEmailState()

    object Verified : VerifyEmailState()

    data class Failed(
        val message: String
    ) : VerifyEmailState()
}

class VerifyEmailViewModel : ViewModel() {

    private val repository = AuthRepository()
    private val executor = Executors.newSingleThreadExecutor()

    private val mutableState =
        MutableLiveData<VerifyEmailState>(VerifyEmailState.Idle)

    val state: LiveData<VerifyEmailState> = mutableState

    fun verify(email: String, code: String) {
        when (mutableState.value) {
            VerifyEmailState.Loading,
            VerifyEmailState.Verified -> return

            else -> Unit
        }

        mutableState.value = VerifyEmailState.Loading

        executor.execute {
            val result = try {
                val response = repository.verifySignupOtp(
                    email = email,
                    code = code
                )

                if (response.isSuccessful) {
                    // OTP berhasil memberikan sesi autentikasi.
                    // Simpan sesi sebelum membuka halaman profil.
                    AuthSessionStore.saveFromAuthResponse(
                        response.jsonObject()
                    )

                    VerifyEmailState.Verified
                } else {
                    val errorCode = runCatching {
                        response.jsonObject().optString("error_code")
                    }.getOrDefault("")

                    val message = when {
                        response.statusCode == 429 ->
                            "Terlalu banyak percobaan. Tunggu sebentar."

                        errorCode == "otp_expired" ->
                            "Kode tidak valid atau sudah kedaluwarsa."

                        response.statusCode >= 500 ->
                            "Server belum dapat memproses verifikasi. " +
                                    "Coba kembali nanti."

                        else ->
                            "Verifikasi belum berhasil. Periksa kode " +
                                    "dan alamat email. " +
                                    "HTTP: ${response.statusCode}."
                    }

                    VerifyEmailState.Failed(message)
                }
            } catch (exception: IllegalArgumentException) {
                VerifyEmailState.Failed(
                    exception.message ?: "Periksa kode verifikasi."
                )
            } catch (exception: IOException) {
                VerifyEmailState.Failed(
                    "Koneksi gagal. Periksa internet dan coba kembali."
                )
            } catch (exception: Exception) {
                VerifyEmailState.Failed(
                    "Proses verifikasi belum dapat diselesaikan. " +
                            "Jika email sudah terkonfirmasi, " +
                            "masuk melalui halaman login."
                )
            }

            mutableState.postValue(result)
        }
    }

    override fun onCleared() {
        executor.shutdown()
        super.onCleared()
    }
}