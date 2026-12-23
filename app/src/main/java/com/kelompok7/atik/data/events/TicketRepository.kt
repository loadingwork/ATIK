package com.kelompok7.atik.data.events

import android.os.Looper
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseHttp
import org.json.JSONArray

data class TicketType(
    val id: Int,
    val eventId: Int,
    val name: String,
    val description: String,
    val price: Int,
    val maxPerOrder: Int
)

/**
 * Membaca jenis tiket aktif.
 * Kuota tersisa belum dihitung oleh repository ini.
 */
class TicketRepository {

    fun loadForEvent(eventId: Int): List<TicketType> {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Jenis tiket harus dimuat di thread latar belakang."
        }

        require(eventId > 0) {
            "ID acara tidak valid."
        }

        val session = AuthSessionStore.requireValidSession()

        val columns = listOf(
            "id",
            "event_id",
            "nama",
            "deskripsi",
            "harga",
            "max_per_order"
        ).joinToString(",")

        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_ticket_types" +
                    "?select=$columns" +
                    "&event_id=eq.$eventId" +
                    "&is_active=eq.true" +
                    "&order=harga.asc,id.asc",
            accessToken = session.accessToken
        )

        check(response.isSuccessful) {
            when (response.statusCode) {
                401 -> "Sesi ditolak server. Silakan masuk ulang."
                403 -> "Tidak memiliki izin membaca jenis tiket."
                429 -> "Permintaan terlalu sering. Coba lagi nanti."
                in 500..599 -> "Server tiket sedang bermasalah."
                else -> "Jenis tiket gagal dimuat " +
                        "(HTTP ${response.statusCode})."
            }
        }

        val rows = JSONArray(response.body)

        return List(rows.length()) { index ->
            val row = rows.getJSONObject(index)

            val ticket = TicketType(
                id = row.getInt("id"),
                eventId = row.getInt("event_id"),
                name = row.getString("nama"),
                description = row.getString("deskripsi"),
                price = row.getInt("harga"),
                maxPerOrder = row.getInt("max_per_order")
            )

            require(
                ticket.id > 0 &&
                        ticket.eventId == eventId &&
                        ticket.name.isNotBlank() &&
                        ticket.price >= 0 &&
                        ticket.maxPerOrder > 0
            ) {
                "Data jenis tiket tidak valid."
            }

            ticket
        }
    }
}