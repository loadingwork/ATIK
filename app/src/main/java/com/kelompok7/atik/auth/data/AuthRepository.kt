package com.kelompok7.atik.auth.data

import android.util.Patterns
import com.kelompok7.atik.data.remote.SupabaseHttp
import com.kelompok7.atik.data.remote.SupabaseResponse
import org.json.JSONObject

/**
 * Permintaan autentikasi ke Supabase.
 *
 * Semua fungsi jaringan harus dipanggil dari thread latar belakang.
 * Repository mengembalikan respons, tanpa mengubah sesi atau tampilan.
 */
class AuthRepository {

    fun signUp(
        fullName: String,
        email: String,
        password: String,
        accountRole: String
    ): SupabaseResponse {
        val cleanName = fullName.trim()
        val cleanEmail = validateEmail(email)

        require(cleanName.length in 2..150) {
            "Nama lengkap harus terdiri dari 2–150 karakter."
        }

        require(accountRole == ROLE_BUYER || accountRole == ROLE_EO) {
            "Jenis akun tidak valid."
        }

        validateNewPassword(password)

        val metadata = JSONObject()
            .put("full_name", cleanName)
            .put("account_role", accountRole)

        val payload = JSONObject()
            .put("email", cleanEmail)
            .put("password", password)
            .put("data", metadata)

        return SupabaseHttp.post(
            path = "/auth/v1/signup",
            payload = payload
        )
    }

    fun verifySignupOtp(
        email: String,
        code: String
    ): SupabaseResponse {
        val cleanEmail = validateEmail(email)
        val cleanCode = code.trim()

        require(Regex("^[0-9]{8}$").matches(cleanCode)) {
            "Masukkan kode verifikasi 8 digit."
        }

        val payload = JSONObject()
            .put("email", cleanEmail)
            .put("token", cleanCode)
            .put("type", "email")

        return SupabaseHttp.post(
            path = "/auth/v1/verify",
            payload = payload
        )
    }

    fun resendSignupOtp(email: String): SupabaseResponse {
        val payload = JSONObject()
            .put("email", validateEmail(email))
            .put("type", "signup")

        return SupabaseHttp.post(
            path = "/auth/v1/resend",
            payload = payload
        )
    }

    fun signIn(
        email: String,
        password: String
    ): SupabaseResponse {
        val cleanEmail = validateEmail(email)

        // Jangan trim password atau menerapkan aturan password baru
        // ketika pengguna sedang login.
        require(password.isNotEmpty()) {
            "Masukkan password."
        }

        val payload = JSONObject()
            .put("email", cleanEmail)
            .put("password", password)

        return SupabaseHttp.post(
            path = "/auth/v1/token?grant_type=password",
            payload = payload
        )
    }

    /**
     * Menukar refresh token dengan sesi baru.
     *
     * Pemanggil bertanggung jawab untuk:
     * - mencegah permintaan refresh bersamaan;
     * - menyimpan access token DAN refresh token dari respons baru;
     * - mempertahankan sesi ketika terjadi gangguan jaringan.
     *
     * Jangan mencetak payload atau respons autentikasi ke log.
     */
    fun refreshSession(refreshToken: String): SupabaseResponse {
        require(refreshToken.isNotBlank()) {
            "Sesi tidak memiliki refresh token. Silakan login kembali."
        }

        val payload = JSONObject()
            .put("refresh_token", refreshToken)

        return SupabaseHttp.post(
            path = "/auth/v1/token?grant_type=refresh_token",
            payload = payload
        )
    }

    private fun validateEmail(email: String): String {
        val cleanEmail = email.trim()

        require(Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            "Alamat email tidak valid."
        }

        return cleanEmail
    }

    private fun validateNewPassword(password: String) {
        require(password.length in 10..128) {
            "Password harus terdiri dari 10–128 karakter."
        }

        val containsLetter = password.any {
            it in 'a'..'z' || it in 'A'..'Z'
        }

        val containsDigit = password.any {
            it in '0'..'9'
        }

        require(containsLetter && containsDigit) {
            "Password harus mengandung huruf dan angka."
        }
    }

    companion object {
        const val ROLE_BUYER = "buyer"
        const val ROLE_EO = "eo"
    }
}