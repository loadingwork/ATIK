package com.kelompok7.atik.eo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Looper
import android.util.Log
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseConfig
import com.kelompok7.atik.data.remote.SupabaseHttp
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.Locale
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

class EoEventModel(
    val id: Int,
    val title: String,
    val startsAt: String,
    val city: String,
    val status: String,
    val posterKey: String,
    val sold: Int = 0,
    val quota: Int = 0
)

class EoEventRepository {

    private fun token(): String = AuthSessionStore.requireValidSession().accessToken

    private fun userId(): String =
        UUID.fromString(AuthSessionStore.requireValidSession().userId).toString()

    fun getOrganizationId(): String {
        val ownerId = userId()
        val response = SupabaseHttp.get(
            path = "/rest/v1/eo_organizations?owner_id=eq.$ownerId&select=id,review_status&limit=1",
            accessToken = token()
        )
        if (!response.isSuccessful) {
            Log.e("ATIK_DEBUG", "[getOrganizationId] HTTP ${response.statusCode}: ${response.body}")
            throw IllegalStateException("Gagal memuat data organisasi EO (HTTP ${response.statusCode}).")
        }
        val rows = JSONArray(response.body)
        if (rows.length() == 0) {
            throw IllegalStateException("Organisasi EO belum terdaftar. Silakan lengkapi pendaftaran EO terlebih dahulu.")
        }
        return rows.getJSONObject(0).getString("id")
    }

    fun listEvents(): List<EoEventModel> {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Daftar acara harus dimuat di thread latar belakang."
        }

        val orgId = try {
            getOrganizationId()
        } catch (e: Exception) {
            Log.e("ATIK_DEBUG", "[listEvents] Gagal getOrganizationId", e)
            return emptyList()
        }

        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_events" +
                    "?organization_id=eq.$orgId" +
                    "&select=id,judul,kategori,starts_at,lokasi,status,poster_key,atik_ticket_types(id,harga,kuota,quota,max_per_order)" +
                    "&order=starts_at.desc",
            accessToken = token()
        )

        if (!response.isSuccessful) {
            Log.e("ATIK_DEBUG", "[listEvents] HTTP ${response.statusCode}: ${response.body}")
            return emptyList()
        }

        val rows = JSONArray(response.body)
        return List(rows.length()) { i ->
            val row = rows.getJSONObject(i)
            val ticketTypes = row.optJSONArray("atik_ticket_types") ?: JSONArray()
            var totalQuota = 0
            for (t in 0 until ticketTypes.length()) {
                val tObj = ticketTypes.getJSONObject(t)
                val q = when {
                    tObj.has("kuota") && !tObj.isNull("kuota") -> tObj.optInt("kuota", 0)
                    tObj.has("quota") && !tObj.isNull("quota") -> tObj.optInt("quota", 0)
                    else -> tObj.optInt("max_per_order", 0)
                }
                totalQuota += q
            }

            EoEventModel(
                id = row.getInt("id"),
                title = row.getString("judul"),
                startsAt = row.getString("starts_at"),
                city = row.getString("lokasi"),
                status = row.getString("status"),
                posterKey = row.optString("poster_key", "poster_senja"),
                sold = 0,
                quota = totalQuota
            )
        }
    }

    private fun generateSlug(title: String): String {
        val clean = title.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s-]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")
            .take(30)
        val suffix = UUID.randomUUID().toString().take(6).lowercase(Locale.ROOT)
        return if (clean.isNotBlank()) "$clean-$suffix" else "event-$suffix"
    }

    fun uploadEventPoster(context: Context, imageUri: Uri): String {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Unggah poster harus dipanggil di thread latar belakang."
        }

        val orgId = getOrganizationId()
        val rawBytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Tidak dapat membaca file poster yang dipilih.")

        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: throw IllegalStateException("File poster bukan gambar yang valid (JPEG/PNG/WEBP).")

        val maxDim = 1280
        val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
            val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        val jpegBytes = out.toByteArray()
        require(jpegBytes.size <= 5 * 1024 * 1024) {
            "Ukuran poster terlalu besar (maksimal 5 MB)."
        }

        val ownerId = userId()
        val objectName = "$ownerId/$orgId/${UUID.randomUUID()}.jpg"

        // Coba bucket publik event-posters terlebih dahulu; jika belum ada, fallback ke eo-documents
        val publicAttempt = uploadToBucket("event-posters", objectName, jpegBytes)
        if (publicAttempt.first in 200..299) {
            return "${SupabaseConfig.PROJECT_URL}/storage/v1/object/public/event-posters/$objectName"
        }

        val fallbackPath = "$ownerId/$orgId/event-posters/${UUID.randomUUID()}.jpg"
        val fallbackAttempt = uploadToBucket("eo-documents", fallbackPath, jpegBytes)
        if (fallbackAttempt.first in 200..299) {
            return "${SupabaseConfig.PROJECT_URL}/storage/v1/object/eo-documents/$fallbackPath"
        }

        Log.e("ATIK_DEBUG", "[uploadEventPoster] event-posters=${publicAttempt.first}:${publicAttempt.second} eo-documents=${fallbackAttempt.first}:${fallbackAttempt.second}")
        throw IllegalStateException(
            "Gagal mengunggah poster acara (HTTP ${publicAttempt.first} / ${fallbackAttempt.first})."
        )
    }

    private fun uploadToBucket(bucket: String, objectPath: String, bytes: ByteArray): Pair<Int, String> {
        val url = URL("${SupabaseConfig.PROJECT_URL}/storage/v1/object/$bucket/$objectPath")
        val conn = (url.openConnection() as HttpsURLConnection)
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer ${token()}")
            conn.setRequestProperty("Content-Type", "image/jpeg")
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val body = runCatching {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.bufferedReader()?.readText().orEmpty()
            }.getOrDefault("")
            code to body
        } finally {
            conn.disconnect()
        }
    }

    fun createEventWithTickets(
        judul: String,
        kategori: String,
        startsAtIso: String,
        kota: String,
        venue: String,
        deskripsi: String,
        publish: Boolean,
        posterKey: String,
        tickets: List<Triple<String, Long, Int>>,
        lat: Double? = null,
        lon: Double? = null
    ) {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Pembuatan acara harus dipanggil di thread latar belakang."
        }

        val orgId = getOrganizationId()
        val status = if (publish) "published" else "draft"
        val slug = generateSlug(judul)

        val payload = JSONObject()
            .put("organization_id", orgId)
            .put("judul", judul.trim())
            .put("slug", slug)
            .put("kategori", kategori.trim())
            .put("starts_at", startsAtIso)
            .put("lokasi", kota.trim())
            .put("venue", venue.trim())
            .put("deskripsi", deskripsi.trim())
            .put("status", status)
            .put("poster_key", posterKey)

        if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
            payload.put("latitude", lat)
            payload.put("longitude", lon)
        }

        val response = SupabaseHttp.post(
            path = "/rest/v1/atik_events",
            payload = payload,
            accessToken = token(),
            returnRepresentation = true
        )

        if (!response.isSuccessful) {
            Log.e("ATIK_DEBUG", "[createEventWithTickets] Gagal insert atik_events HTTP ${response.statusCode}: ${response.body}")
            val msg = runCatching { JSONObject(response.body).optString("message") }.getOrDefault("")
            if (response.statusCode == 403 || msg.contains("permission denied", ignoreCase = true)) {
                throw IllegalStateException("Akses ditolak server Supabase (HTTP 403 / Permission Denied). Pastikan akun Anda terdaftar sebagai Penyelenggara (EO) dan RLS Supabase diaktifkan.")
            } else if (msg.isNotBlank()) {
                throw IllegalStateException(msg)
            } else {
                throw IllegalStateException("Gagal menyimpan acara ke Supabase (HTTP ${response.statusCode}).")
            }
        }

        val createdRows = JSONArray(response.body)
        check(createdRows.length() > 0) {
            Log.e("ATIK_DEBUG", "[createEventWithTickets] Response body tidak berisi array acara: ${response.body}")
            "Respon server tidak mengembalikan data acara."
        }

        val eventId = createdRows.getJSONObject(0).getInt("id")

        for (ticket in tickets) {
            val userQuota = ticket.third.coerceAtLeast(1)
            val maxPerOrder = minOf(userQuota, 10)

            val ticketPayload = JSONObject()
                .put("event_id", eventId)
                .put("nama", ticket.first.trim())
                .put("harga", ticket.second)
                .put("kuota", userQuota)
                .put("quota", userQuota)
                .put("max_per_order", maxPerOrder)
                .put("is_active", true)

            val ticketResponse = SupabaseHttp.post(
                path = "/rest/v1/atik_ticket_types",
                payload = ticketPayload,
                accessToken = token()
            )

            if (!ticketResponse.isSuccessful) {
                Log.e("ATIK_DEBUG", "[createEventWithTickets] Gagal insert atik_ticket_types HTTP ${ticketResponse.statusCode}: ${ticketResponse.body}")
                val tMsg = runCatching { JSONObject(ticketResponse.body).optString("message") }.getOrDefault("")
                val detail = if (tMsg.isNotBlank()) tMsg else "HTTP ${ticketResponse.statusCode}"
                throw IllegalStateException("Acara \"$judul\" berhasil dibuat (ID $eventId), tetapi GAGAL menyimpan jenis tiket \"${ticket.first}\": $detail")
            }
        }
    }
}
