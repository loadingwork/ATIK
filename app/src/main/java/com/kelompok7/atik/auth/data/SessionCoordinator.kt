package com.kelompok7.atik.auth.data

import android.content.Context
import org.json.JSONObject
import java.io.IOException

sealed class SessionCheckResult {
    object Ready : SessionCheckResult()

    object LoginRequired : SessionCheckResult()

    data class Retry(
        val message: String
    ) : SessionCheckResult()
}

/**
 * Memulihkan sesi dan memperbarui token bila diperlukan.
 *
 * Panggil hanya dari thread latar belakang.
 * Permintaan refresh melalui coordinator ini dijalankan bergantian.
 */
object SessionCoordinator {

    private val repository = AuthRepository()

    private val rejectedSessionCodes = setOf(
        "refresh_token_not_found",
        "refresh_token_already_used",
        "session_not_found",
        "session_expired",
        "user_not_found"
    )

    @Synchronized
    fun check(context: Context): SessionCheckResult {
        return try {
            if (!AuthSessionStore.initialize(context)) {
                return SessionCheckResult.Retry(
                    "Sesi tersimpan belum dapat dibaca. Coba lagi " +
                            "atau masuk ulang."
                )
            }

            val previousSession =
                AuthSessionStore.getSessionForRefresh()
                    ?: return SessionCheckResult.LoginRequired

            if (previousSession.isAccessTokenValid()) {
                return SessionCheckResult.Ready
            }

            val response = repository.refreshSession(
                previousSession.refreshToken
            )

            if (response.isSuccessful) {
                val json = response.jsonObject()

                validateRefreshedUser(
                    response = json,
                    expectedUserId = previousSession.userId
                )

                /*
                 * Jangan memasang hasil refresh lama apabila pengguna
                 * sudah logout atau login menggunakan akun lain.
                 *
                 * saveFromAuthResponse() dan clear() di store juga
                 * menggunakan monitor yang sama.
                 */
                synchronized(AuthSessionStore) {
                    if (
                        AuthSessionStore.getSessionForRefresh()
                        !== previousSession
                    ) {
                        return SessionCheckResult.Retry(
                            "Sesi berubah selama pemeriksaan. Coba lagi."
                        )
                    }

                    AuthSessionStore.saveFromAuthResponse(json)
                }

                SessionCheckResult.Ready
            } else {
                val errorCode = runCatching {
                    val json = response.jsonObject()

                    json.optString("error_code").ifBlank {
                        json.optString("code")
                    }
                }.getOrDefault("")

                if (errorCode in rejectedSessionCodes) {
                    synchronized(AuthSessionStore) {
                        if (
                            AuthSessionStore.getSessionForRefresh()
                            !== previousSession
                        ) {
                            return SessionCheckResult.Retry(
                                "Sesi berubah selama pemeriksaan. Coba lagi."
                            )
                        }

                        AuthSessionStore.clear()
                    }

                    SessionCheckResult.LoginRequired
                } else {
                    /*
                     * Jangan menghapus sesi hanya karena error konfigurasi,
                     * pembatasan permintaan, atau server sedang bermasalah.
                     */
                    SessionCheckResult.Retry(
                        when {
                            response.statusCode == 429 ->
                                "Terlalu banyak permintaan. " +
                                        "Tunggu sebentar lalu coba lagi."

                            response.statusCode >= 500 ->
                                "Server sedang bermasalah. " +
                                        "Sesi tidak dihapus. Coba lagi nanti."

                            else ->
                                "Sesi belum dapat diperbarui. " +
                                        "Coba lagi atau masuk ulang."
                        }
                    )
                }
            }
        } catch (_: IOException) {
            SessionCheckResult.Retry(
                "Tidak dapat terhubung ke server. " +
                        "Periksa internet lalu coba lagi."
            )
        } catch (_: Exception) {
            // Jangan menampilkan respons mentah atau token ke layar/log.
            SessionCheckResult.Retry(
                "Pemeriksaan sesi belum berhasil. " +
                        "Coba lagi atau masuk ulang."
            )
        }
    }

    private fun validateRefreshedUser(
        response: JSONObject,
        expectedUserId: String
    ) {
        val userId = response.getJSONObject("user").getString("id")

        check(userId == expectedUserId) {
            "Identitas hasil pembaruan sesi tidak sesuai."
        }
    }
}