package com.kelompok7.atik.data.events

import android.os.Looper
import com.kelompok7.atik.Event
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseHttp
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Membaca katalog dari Supabase.
 * Panggil fungsi jaringan dari thread latar belakang.
 */
class EventRepository {

    private val displayDateFormatter = DateTimeFormatter
        .ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"))
        .withZone(ZoneId.of("Asia/Jakarta"))

    fun loadPublishedEvents(): List<Event> {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Katalog harus dimuat dari thread latar belakang."
        }

        val session = AuthSessionStore.requireValidSession()

        val columns = listOf(
            "id",
            "judul",
            "kategori",
            "starts_at",
            "lokasi",
            "harga_mulai",
            "poster_key",
            "deskripsi"
        ).joinToString(",")

        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_events" +
                    "?select=$columns" +
                    "&status=eq.published" +
                    "&order=starts_at.asc,id.asc" +
                    "&limit=100",
            accessToken = session.accessToken
        )

        if (!response.isSuccessful) {
            throw IllegalStateException(
                when (response.statusCode) {
                    401 ->
                        "Sesi akun ditolak server. " +
                                "Silakan periksa sesi atau masuk ulang."

                    403 ->
                        "Akses katalog ditolak. " +
                                "Periksa izin SELECT dan RLS tabel atik_events."

                    404 ->
                        "Katalog belum ditemukan. " +
                                "Periksa tabel atik_events dan alamat server."

                    429 ->
                        "Permintaan terlalu sering. " +
                                "Tunggu sebentar lalu coba lagi."

                    in 500..599 ->
                        "Server katalog sedang bermasalah. " +
                                "Silakan coba lagi."

                    else ->
                        "Katalog belum dapat dimuat " +
                                "(HTTP ${response.statusCode})."
                }
            )
        }

        val rows = JSONArray(response.body)
        val events = ArrayList<Event>(rows.length())

        for (index in 0 until rows.length()) {
            events.add(
                mapEvent(rows.getJSONObject(index))
            )
        }

        return events
    }

    private fun mapEvent(row: JSONObject): Event {
        val id = row.getInt("id")
        val price = row.getInt("harga_mulai")
        val title = row.getString("judul").trim()

        require(id > 0) {
            "ID acara tidak valid."
        }

        require(price >= 0) {
            "Harga acara tidak valid."
        }

        require(title.isNotBlank()) {
            "Judul acara tidak tersedia."
        }

        val startsAt = OffsetDateTime.parse(
            row.getString("starts_at")
        ).toInstant()

        val posterKey = row.optString("poster_key", "").trim()
        val isUrl = posterKey.startsWith("http://") || posterKey.startsWith("https://")

        return Event(
            id = id,
            judul = title,
            kategori = row.getString("kategori"),
            tanggal = displayDateFormatter.format(startsAt),
            lokasi = row.getString("lokasi"),
            harga = price,
            gambar = if (isUrl) R.drawable.poster_senja else resolveLocalPoster(posterKey),
            deskripsi = row.getString("deskripsi"),
            posterUrl = if (isUrl) posterKey else ""
        )
    }

    private fun resolveLocalPoster(posterKey: String): Int {
        return when (posterKey) {
            "poster_senja" -> R.drawable.poster_senja
            "poster_ruang" -> R.drawable.poster_ruang
            "poster_design" -> R.drawable.poster_design
            else -> android.R.drawable.ic_menu_gallery
        }
    }
}