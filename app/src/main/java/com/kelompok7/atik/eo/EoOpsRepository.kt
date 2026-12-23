package com.kelompok7.atik.eo

import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseConfig
import com.kelompok7.atik.data.remote.SupabaseHttp
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.text.NumberFormat
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

data class EoOrderModel(
    val code: String,
    val eventTitle: String,
    val ticketName: String,
    val buyerName: String,
    val totalFormatted: String,
    val status: String
)

data class EoCheckinModel(
    val holderName: String,
    val ticketName: String,
    val timeFormatted: String
)

data class EoDashboardStats(
    val activeEventsCount: Int,
    val totalTicketsSold: Int,
    val totalRevenueFormatted: String,
    val todayCheckinsCount: Int
)

/** Operasional EO: pencairan, tim, notifikasi, keamanan, pesanan, check-in. Panggil dari thread latar belakang. */
class EoOpsRepository {

    private val rupiah = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    private val timeFormat = DateTimeFormatter.ofPattern("HH.mm", Locale.forLanguageTag("id-ID"))
        .withZone(ZoneId.of("Asia/Jakarta"))

    private fun token(): String = AuthSessionStore.requireValidSession().accessToken

    private fun rpc(name: String, payload: JSONObject = JSONObject()): String {
        val r = SupabaseHttp.post(
            path = "/rest/v1/rpc/$name",
            payload = payload,
            accessToken = token()
        )
        if (!r.isSuccessful) {
            val msg = runCatching { JSONObject(r.body).optString("message") }.getOrDefault("")
            throw IllegalStateException(
                when {
                    msg.startsWith("ATIK:") -> msg.removePrefix("ATIK:").trim()
                    r.statusCode == 401 -> "Sesi berakhir. Silakan masuk kembali."
                    r.statusCode == 404 -> "Fungsi database belum dipasang. Minta SQL dijalankan."
                    else -> "Permintaan belum berhasil (HTTP ${r.statusCode})."
                }
            )
        }
        return r.body
    }

    // ---- Check-in Tiket ----
    fun checkinTicket(code: String): com.kelompok7.atik.data.remote.SupabaseResponse {
        return SupabaseHttp.post(
            path = "/rest/v1/rpc/atik_eo_checkin_ticket",
            payload = JSONObject().put("p_code", code.trim()),
            accessToken = token()
        )
    }

    fun listEoOrders(): List<EoOrderModel> {
        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_orders" +
                    "?select=id,event_title,ticket_name,buyer_name,quantity,total,total_amount,status,created_at" +
                    "&order=created_at.desc&limit=50",
            accessToken = token()
        )

        if (!response.isSuccessful) return emptyList()

        val rows = JSONArray(response.body)
        return List(rows.length()) { i ->
            val row = rows.getJSONObject(i)
            val orderId = row.getString("id")
            val total = if (row.has("total") && !row.isNull("total")) {
                row.getLong("total")
            } else {
                row.optLong("total_amount", 0L)
            }
            val status = when (row.optString("status")) {
                "paid" -> "Lunas"
                "canceled" -> "Dibatalkan"
                else -> "Menunggu"
            }

            EoOrderModel(
                code = orderId.take(8).uppercase(),
                eventTitle = row.optString("event_title", "Acara"),
                ticketName = "${row.optString("ticket_name", "Tiket")} × ${row.optInt("quantity", 1)}",
                buyerName = row.optString("buyer_name", "-"),
                totalFormatted = rupiah.format(total),
                status = status
            )
        }
    }

    fun listRecentCheckins(): List<EoCheckinModel> {
        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_tickets" +
                    "?status=eq.used" +
                    "&select=id,updated_at,used_at,atik_orders(buyer_name,ticket_name,event_title)" +
                    "&order=updated_at.desc&limit=20",
            accessToken = token()
        )

        if (!response.isSuccessful) return emptyList()

        val rows = JSONArray(response.body)
        val list = mutableListOf<EoCheckinModel>()

        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val order = row.optJSONObject("atik_orders")
            val holder = order?.optString("buyer_name") ?: "Pemegang Tiket"
            val ticket = order?.optString("ticket_name") ?: "Tiket"

            val timeStr = row.optString("used_at").ifBlank { row.optString("updated_at") }
            val formattedTime = runCatching {
                val dt = OffsetDateTime.parse(timeStr)
                timeFormat.format(dt)
            }.getOrDefault("18.00")

            list.add(
                EoCheckinModel(
                    holderName = holder,
                    ticketName = ticket,
                    timeFormatted = formattedTime
                )
            )
        }

        return list
    }

    fun dashboardSummary(): EoDashboardStats {
        val eventsResp = SupabaseHttp.get(
            path = "/rest/v1/atik_events?select=id,status",
            accessToken = token()
        )

        var activeCount = 0
        if (eventsResp.isSuccessful) {
            val rows = JSONArray(eventsResp.body)
            for (i in 0 until rows.length()) {
                if (rows.getJSONObject(i).optString("status") == "published") {
                    activeCount++
                }
            }
        }

        val ordersResp = SupabaseHttp.get(
            path = "/rest/v1/atik_orders?select=quantity,total,total_amount,status",
            accessToken = token()
        )

        var totalSold = 0
        var totalRev = 0L

        if (ordersResp.isSuccessful) {
            val rows = JSONArray(ordersResp.body)
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                if (row.optString("status") == "paid") {
                    totalSold += row.optInt("quantity", 1)
                    val total = if (row.has("total") && !row.isNull("total")) {
                        row.getLong("total")
                    } else {
                        row.optLong("total_amount", 0L)
                    }
                    totalRev += total
                }
            }
        }

        val ticketsResp = SupabaseHttp.get(
            path = "/rest/v1/atik_tickets?status=eq.used&select=id",
            accessToken = token()
        )

        var checkinsCount = 0
        if (ticketsResp.isSuccessful) {
            checkinsCount = JSONArray(ticketsResp.body).length()
        }

        return EoDashboardStats(
            activeEventsCount = activeCount,
            totalTicketsSold = totalSold,
            totalRevenueFormatted = rupiah.format(totalRev),
            todayCheckinsCount = checkinsCount
        )
    }

    // ---- Pencairan ----
    fun payoutOverview(): JSONObject = JSONObject(rpc("atik_eo_payout_overview"))

    fun requestPayout(amount: Long) {
        rpc("atik_eo_request_payout", JSONObject().put("p_amount", amount))
    }

    // ---- Tim & petugas ----
    fun staffList(): JSONArray = JSONArray(rpc("atik_eo_staff_list"))

    fun staffAdd(name: String, email: String, role: String) {
        rpc(
            "atik_eo_staff_add",
            JSONObject().put("p_name", name).put("p_email", email).put("p_role", role)
        )
    }

    fun staffRemove(id: Long) {
        rpc("atik_eo_staff_remove", JSONObject().put("p_id", id))
    }

    // ---- Notifikasi ----
    fun prefsGet(): JSONObject = JSONObject(rpc("atik_eo_prefs_get"))

    fun prefsSet(prefs: JSONObject) {
        rpc("atik_eo_prefs_set", JSONObject().put("p_prefs", prefs))
    }

    // ---- Keamanan: ubah password lewat Supabase Auth ----
    fun changePassword(newPassword: String) {
        val base = SupabaseConfig.PROJECT_URL.trimEnd('/')
        val connection = URL("$base/auth/v1/user").openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "PUT"
            connection.connectTimeout = 20_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer ${token()}")
            connection.setRequestProperty("Content-Type", "application/json")

            val bytes = JSONObject().put("password", newPassword).toString().toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }

            val code = connection.responseCode
            (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.use { it.readBytes() }

            check(code in 200..299) {
                when (code) {
                    401 -> "Sesi berakhir. Silakan masuk kembali."
                    422 -> "Password ditolak. Gunakan password baru yang lebih kuat dan berbeda dari yang lama."
                    429 -> "Terlalu sering mencoba. Tunggu sebentar."
                    else -> "Password belum dapat diubah (HTTP $code)."
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
