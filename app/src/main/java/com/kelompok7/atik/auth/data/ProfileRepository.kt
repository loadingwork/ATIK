package com.kelompok7.atik.auth.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.kelompok7.atik.data.remote.SupabaseConfig
import com.kelompok7.atik.data.remote.SupabaseHttp
import com.kelompok7.atik.data.remote.SupabaseResponse
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

data class AtikProfile(
    val fullName: String,
    val nickname: String,
    val phone: String,
    val province: String,
    val city: String,
    val accountRole: String
) {
    val isComplete: Boolean
        get() = fullName.isNotBlank() &&
                phone.isNotBlank() &&
                province.isNotBlank() &&
                city.isNotBlank()
}

class ProfileRepository {

    private val selectedColumns =
        "id,full_name,nickname,phone,province,city,account_role"

    fun load(): AtikProfile {
        val session = AuthSessionStore.requireValidSession()
        val userId = UUID.fromString(session.userId).toString()

        val response = SupabaseHttp.get(
            path = "/rest/v1/profiles" +
                    "?id=eq.$userId&select=$selectedColumns",
            accessToken = session.accessToken
        )

        return readProfile(response, userId)
    }

    fun uploadProfilePhoto(context: Context, imageUri: Uri): String {
        val session = AuthSessionStore.requireValidSession()
        val userId = UUID.fromString(session.userId).toString()

        val raw = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
            ?: throw IllegalStateException("File foto tidak dapat dibaca.")
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size)
            ?: throw IllegalStateException("Gunakan gambar JPEG/PNG yang valid.")

        val maxDim = 512
        val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
            val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        val bytes = out.toByteArray()

        val objectPath = "$userId/avatar-${UUID.randomUUID()}.jpg"
        val url = URL("${SupabaseConfig.PROJECT_URL}/storage/v1/object/event-posters/$objectPath")
        val conn = url.openConnection() as HttpsURLConnection
        val code = try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer ${session.accessToken}")
            conn.setRequestProperty("Content-Type", "image/jpeg")
            conn.outputStream.use { it.write(bytes) }
            conn.responseCode
        } finally {
            conn.disconnect()
        }

        check(code in 200..299) {
            "Gagal mengunggah foto profil (HTTP $code)."
        }

        val publicUrl = "${SupabaseConfig.PROJECT_URL}/storage/v1/object/public/event-posters/$objectPath"
        context.getSharedPreferences("atik_profile_photos", Context.MODE_PRIVATE)
            .edit().putString("avatar_$userId", publicUrl).apply()

        return publicUrl
    }

    fun getSavedPhotoUrl(context: Context): String? {
        val userId = runCatching { UUID.fromString(AuthSessionStore.requireValidSession().userId).toString() }.getOrNull()
            ?: return null
        return context.getSharedPreferences("atik_profile_photos", Context.MODE_PRIVATE)
            .getString("avatar_$userId", null)
    }

    fun save(
        fullName: String,
        nickname: String,
        phone: String,
        province: String,
        city: String
    ): AtikProfile {
        val name = fullName.trim()
        val nick = nickname.trim()
        val cleanPhone = phone.trim()
            .replace(" ", "")
            .replace("-", "")
        val cleanProvince = province.trim()
        val cleanCity = city.trim()

        require(name.length in 2..150) {
            "Nama lengkap harus terdiri dari 2–150 karakter."
        }

        require(nick.length <= 50) {
            "Nama panggilan maksimal 50 karakter."
        }

        require(
            Regex("^(\\+62|62|0)[0-9]{8,12}$").matches(cleanPhone)
        ) {
            "Nomor WhatsApp belum valid."
        }

        require(cleanProvince.length in 2..100) {
            "Isi provinsi dengan benar, maksimal 100 karakter."
        }

        require(cleanCity.length in 2..100) {
            "Isi kota/kabupaten dengan benar, maksimal 100 karakter."
        }

        val session = AuthSessionStore.requireValidSession()
        val userId = UUID.fromString(session.userId).toString()

        // Tidak mengirim ID, jenis akun, atau status verifikasi
        // sebagai kolom yang bisa diperbarui.
        val payload = JSONObject()
            .put("full_name", name)
            .put(
                "nickname",
                if (nick.isBlank()) JSONObject.NULL else nick
            )
            .put("phone", cleanPhone)
            .put("province", cleanProvince)
            .put("city", cleanCity)

        val response = SupabaseHttp.patch(
            path = "/rest/v1/profiles" +
                    "?id=eq.$userId&select=$selectedColumns",
            payload = payload,
            accessToken = session.accessToken
        )

        return readProfile(response, userId)
    }

    private fun readProfile(
        response: SupabaseResponse,
        expectedUserId: String
    ): AtikProfile {
        check(response.isSuccessful) {
            when (response.statusCode) {
                401 -> "Sesi berakhir. Silakan login kembali."
                403 -> "Akses profil ditolak oleh server."
                else -> "Profil belum dapat diproses. " +
                        "HTTP: ${response.statusCode}."
            }
        }

        val rows = JSONArray(response.body)

        check(rows.length() == 1) {
            "Profil akun tidak ditemukan atau belum dapat diakses."
        }

        val row = rows.getJSONObject(0)

        check(row.optString("id") == expectedUserId) {
            "Identitas profil tidak sesuai."
        }

        return AtikProfile(
            fullName = row.textOrEmpty("full_name"),
            nickname = row.textOrEmpty("nickname"),
            phone = row.textOrEmpty("phone"),
            province = row.textOrEmpty("province"),
            city = row.textOrEmpty("city"),
            accountRole = row.textOrEmpty("account_role")
        )
    }

    private fun JSONObject.textOrEmpty(key: String): String {
        return if (isNull(key)) "" else optString(key)
    }
}