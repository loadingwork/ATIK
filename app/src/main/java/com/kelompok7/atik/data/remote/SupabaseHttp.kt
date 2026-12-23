package com.kelompok7.atik.data.remote

import android.os.Looper
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection

/**
 * Respons HTTP.
 *
 * Jangan mencetak body ke log karena respons autentikasi
 * dapat berisi token sesi.
 */
data class SupabaseResponse(
    val statusCode: Int,
    val body: String
) {
    val isSuccessful: Boolean
        get() = statusCode in 200..299

    fun jsonObject(): JSONObject {
        return if (body.isBlank()) {
            JSONObject()
        } else {
            JSONObject(body)
        }
    }
}

/**
 * Koneksi HTTPS untuk autentikasi dan data profil.
 *
 * Semua fungsi jaringan harus dipanggil
 * dari thread latar belakang.
 */
object SupabaseHttp {

    private const val TIMEOUT_MILLIS = 20_000

    fun post(
        path: String,
        payload: JSONObject,
        accessToken: String? = null,
        returnRepresentation: Boolean = false
    ): SupabaseResponse {
        return request(
            method = "POST",
            path = path,
            payload = payload,
            accessToken = accessToken,
            returnRepresentation = returnRepresentation
        )
    }

    fun get(
        path: String,
        accessToken: String
    ): SupabaseResponse {
        require(accessToken.isNotBlank()) {
            "Sesi login tidak tersedia."
        }

        return request(
            method = "GET",
            path = path,
            accessToken = accessToken
        )
    }

    fun patch(
        path: String,
        payload: JSONObject,
        accessToken: String
    ): SupabaseResponse {
        require(accessToken.isNotBlank()) {
            "Sesi login tidak tersedia."
        }

        return request(
            method = "PATCH",
            path = path,
            payload = payload,
            accessToken = accessToken,
            returnRepresentation = true
        )
    }

    private fun request(
        method: String,
        path: String,
        payload: JSONObject? = null,
        accessToken: String? = null,
        returnRepresentation: Boolean = false
    ): SupabaseResponse {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Permintaan jaringan harus berjalan di thread latar belakang."
        }

        val baseUrl = validateConfiguration()

        require(
            path.startsWith("/") &&
                    !path.startsWith("//") &&
                    !path.contains("#")
        ) {
            "Path API tidak valid."
        }

        val url = URL(baseUrl.toString().trimEnd('/') + path)
        val connection = url.openConnection() as HttpsURLConnection

        try {
            connection.apply {
                requestMethod = method
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                instanceFollowRedirects = false
                useCaches = false

                setRequestProperty(
                    "Accept",
                    "application/json"
                )

                setRequestProperty(
                    "apikey",
                    SupabaseConfig.PUBLISHABLE_KEY
                )

                if (!accessToken.isNullOrBlank()) {
                    setRequestProperty(
                        "Authorization",
                        "Bearer $accessToken"
                    )
                }

                if (returnRepresentation) {
                    setRequestProperty(
                        "Prefer",
                        "return=representation"
                    )
                }
            }

            if (payload != null) {
                val requestBytes = payload.toString()
                    .toByteArray(Charsets.UTF_8)

                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )

                connection.setFixedLengthStreamingMode(
                    requestBytes.size
                )

                connection.outputStream.use { stream ->
                    stream.write(requestBytes)
                }
            }

            val statusCode = connection.responseCode

            val responseStream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseBody = responseStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { reader ->
                    reader.readText()
                }
                .orEmpty()

            return SupabaseResponse(
                statusCode = statusCode,
                body = responseBody
            )
        } catch (exception: IOException) {
            val isUnknownHost = exception is UnknownHostException ||
                    exception.cause is UnknownHostException ||
                    exception.message?.contains("UnknownHost", ignoreCase = true) == true
            val detailMsg = if (isUnknownHost) {
                "Domain server Supabase (${SupabaseConfig.PROJECT_URL}) tidak ditemukan. Periksa ATIK_SUPABASE_URL pada local.properties."
            } else {
                "Koneksi ke Supabase gagal (${exception.localizedMessage ?: exception.message ?: "terjadi kesalahan jaringan"})."
            }
            throw IOException(
                detailMsg,
                exception
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun validateConfiguration(): URL {
        val projectUrl = SupabaseConfig.PROJECT_URL
        val publishableKey = SupabaseConfig.PUBLISHABLE_KEY

        require(
            projectUrl == projectUrl.trim() &&
                    !projectUrl.contains("TEMPEL_")
        ) {
            "Project URL belum diisi dengan benar."
        }

        val parsedUrl = URL(projectUrl)

        require(
            parsedUrl.protocol == "https" &&
                    parsedUrl.host.isNotBlank() &&
                    parsedUrl.userInfo == null &&
                    parsedUrl.query == null &&
                    parsedUrl.ref == null &&
                    parsedUrl.port == -1 &&
                    (
                            parsedUrl.path.isNullOrEmpty() ||
                                    parsedUrl.path == "/"
                            )
        ) {
            "Gunakan Project URL dasar HTTPS, " +
                    "tanpa /rest/v1 atau /auth/v1."
        }

        require(
            publishableKey.startsWith("sb_publishable_") &&
                    publishableKey.none { it.isWhitespace() }
        ) {
            "Publishable key tidak valid atau mengandung spasi."
        }

        return parsedUrl
    }
}