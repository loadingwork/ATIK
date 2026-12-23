package com.kelompok7.atik.checkout

import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseHttp
import com.kelompok7.atik.data.remote.SupabaseResponse
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class OrderData(
    val id: String,
    val eventTitle: String,
    val ticketName: String,
    val buyerName: String,
    val buyerEmail: String,
    val buyerPhone: String = "",
    val paymentMethod: String = "",
    val quantity: Int,
    val unitPrice: Long,
    val subtotal: Long,
    val fee: Long,
    val total: Long,
    val status: String,
    val expiresAt: String
)

data class TicketData(
    val id: String,
    val number: Int,
    val code: String,
    val status: String
)

data class MidtransCheckoutResult(
    val orderId: String,
    val orderCode: String?,
    val snapToken: String?,
    val redirectUrl: String
)

/**
 * Semua fungsi dipanggil dari thread latar belakang.
 * Harga, kuota, dan perubahan status ditentukan server.
 */
class OrderRepository {

    private fun token(): String =
        AuthSessionStore.requireValidSession().accessToken

    fun createMidtransCheckout(
        eventId: Int,
        ticketTypeId: Int,
        quantity: Int,
        name: String,
        email: String,
        phone: String,
        voucherCode: String? = null
    ): MidtransCheckoutResult {
        val payload = JSONObject()
            .put("event_id", eventId)
            .put("ticket_type_id", ticketTypeId)
            .put("quantity", quantity)
            .put("buyer_name", name.trim())
            .put("buyer_email", email.trim())
            .put("buyer_phone", phone.trim())
        if (!voucherCode.isNullOrBlank()) {
            payload.put("voucher_code", voucherCode.trim().uppercase())
        }

        val response = SupabaseHttp.post(
            path = "/functions/v1/ate-midtrans-transactioncre",
            payload = payload,
            accessToken = token()
        )

        val json = response.jsonObject()

        if (json.has("error") && !json.isNull("error") && json.optString("error").isNotBlank()) {
            throw IllegalStateException(json.getString("error"))
        }

        if (!response.isSuccessful) {
            val message = json.optString("message").ifBlank {
                json.optString("error_description").ifBlank {
                    "Gagal membuat transaksi Midtrans (HTTP ${response.statusCode})."
                }
            }
            throw IllegalStateException(message)
        }

        val orderId = json.optString("order_id")
        val redirectUrl = json.optString("redirect_url")

        check(orderId.isNotBlank()) {
            "Response server tidak berisi order_id."
        }
        check(redirectUrl.isNotBlank()) {
            "Response server tidak berisi redirect_url Midtrans."
        }

        return MidtransCheckoutResult(
            orderId = orderId,
            orderCode = if (json.has("order_code")) json.optString("order_code") else null,
            snapToken = if (json.has("snap_token")) json.optString("snap_token") else null,
            redirectUrl = redirectUrl
        )
    }

    fun create(
        requestId: String,
        ticketTypeId: Int,
        quantity: Int,
        name: String,
        email: String,
        phone: String
    ): OrderData {
        UUID.fromString(requestId)

        val payload = JSONObject()
            .put("p_request_id", requestId)
            .put("p_ticket_type_id", ticketTypeId)
            .put("p_quantity", quantity)
            .put("p_buyer_name", name.trim())
            .put("p_buyer_email", email.trim())
            .put("p_buyer_phone", phone.trim())
            .put("p_accept_terms", true)

        val response = SupabaseHttp.post(
            path = "/rest/v1/rpc/atik_create_order",
            payload = payload,
            accessToken = token()
        )

        checkResponse(response)
        return mapOrder(response.jsonObject())
    }

    fun finish(
        orderId: String,
        action: String,
        method: String
    ): OrderData {
        UUID.fromString(orderId)

        val response = SupabaseHttp.post(
            path = "/rest/v1/rpc/atik_finish_simulation",
            payload = JSONObject()
                .put("p_order_id", orderId)
                .put("p_action", action)
                .put("p_method", method),
            accessToken = token()
        )

        checkResponse(response)
        return mapOrder(response.jsonObject())
    }

    fun get(orderId: String): OrderData {
        UUID.fromString(orderId)

        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_orders" +
                    "?select=*&id=eq.$orderId&limit=1",
            accessToken = token()
        )

        checkResponse(response)

        val rows = JSONArray(response.body)

        check(rows.length() == 1) {
            "Pesanan tidak ditemukan atau tidak dapat diakses."
        }

        return mapOrder(rows.getJSONObject(0))
    }

    fun listOrders(): List<OrderData> {
        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_orders" +
                    "?select=*&order=created_at.desc&limit=100",
            accessToken = token()
        )

        checkResponse(response)

        val rows = JSONArray(response.body)

        return List(rows.length()) {
            mapOrder(rows.getJSONObject(it))
        }
    }

    fun tickets(orderId: String): List<TicketData> {
        UUID.fromString(orderId)

        val response = SupabaseHttp.get(
            path = "/rest/v1/atik_tickets" +
                    "?select=id,ticket_number,ticket_code,status" +
                    "&order_id=eq.$orderId&order=ticket_number.asc",
            accessToken = token()
        )

        checkResponse(response)

        val rows = JSONArray(response.body)

        return List(rows.length()) {
            val row = rows.getJSONObject(it)

            TicketData(
                id = row.getString("id"),
                number = row.getInt("ticket_number"),
                code = row.getString("ticket_code"),
                status = row.getString("status")
            )
        }
    }

    /**
     * Memuat konteks e-tiket setelah pemeriksaan kepemilikan
     * dan status pembayaran oleh server.
     *
     * Wajib dipanggil dari thread latar belakang.
     * Jangan mencetak hasilnya karena mengandung kode tiket.
     */
    fun loadEticketContext(
        orderId: String,
        ticketId: String
    ): JSONObject {
        val normalizedOrderId =
            UUID.fromString(orderId).toString()

        val normalizedTicketId =
            UUID.fromString(ticketId).toString()

        val response = SupabaseHttp.post(
            path = "/rest/v1/rpc/atik_get_eticket_context_v1",
            payload = JSONObject()
                .put("p_order_id", normalizedOrderId)
                .put("p_ticket_id", normalizedTicketId),
            accessToken = token()
        )

        checkResponse(response)

        val context = response.jsonObject()
        val returnedOrder = context.getJSONObject("order")
        val returnedTicket = context.getJSONObject("ticket")

        check(
            returnedOrder.getString("id") == normalizedOrderId &&
                returnedTicket.getString("id") == normalizedTicketId &&
                returnedOrder.getString("status") == "paid"
        ) {
            "Data e-tiket belum dapat diverifikasi."
        }

        check(
            context.has("event") &&
                !context.isNull("event") &&
                context.has("organizer") &&
                !context.isNull("organizer")
        ) {
            "Informasi e-tiket belum lengkap."
        }

        return context
    }

    private fun mapOrder(row: JSONObject): OrderData {
        val total = if (row.has("total") && !row.isNull("total")) {
            row.getLong("total")
        } else {
            row.optLong("total_amount", 0L)
        }

        val fee = row.optLong("service_fee", 0L)

        val subtotal = if (row.has("subtotal") && !row.isNull("subtotal")) {
            row.getLong("subtotal")
        } else {
            (total - fee).coerceAtLeast(0L)
        }

        val expiresAt = row.optString("expires_at", "")
        val buyerPhoneStr = row.optString("buyer_phone", row.optString("phone", ""))
        val methodStr = row.optString("payment_method", row.optString("method", ""))

        return OrderData(
            id = row.getString("id"),
            eventTitle = row.getString("event_title"),
            ticketName = row.getString("ticket_name"),
            buyerName = row.getString("buyer_name"),
            buyerEmail = row.getString("buyer_email"),
            buyerPhone = buyerPhoneStr,
            paymentMethod = methodStr,
            quantity = row.getInt("quantity"),
            unitPrice = row.getLong("unit_price"),
            subtotal = subtotal,
            fee = fee,
            total = total,
            status = row.getString("status"),
            expiresAt = expiresAt
        )
    }

    private fun checkResponse(response: SupabaseResponse) {
        if (response.isSuccessful) return

        // Hanya pesan bisnis yang dikenal boleh ditampilkan.
        val allowedMessages = setOf(
            "Silakan login terlebih dahulu.",
            "Verifikasi email akun terlebih dahulu.",
            "Pemesanan membutuhkan akun pembeli.",
            "Pilihan tiket tidak valid.",
            "Setujui ketentuan pemesanan terlebih dahulu.",
            "Nama pemesan harus 2–150 karakter.",
            "Email pemesan tidak valid.",
            "Nomor kontak terlalu panjang.",
            "ID permintaan sudah dipakai untuk pilihan berbeda.",
            "Jenis tiket tidak ditemukan.",
            "Jenis tiket sudah berubah. Muat ulang.",
            "Penjualan tiket acara ini tidak tersedia.",
            "Pembayaran nyata belum aktif untuk acara ini.",
            "Jumlah melebihi batas pembelian.",
            "Jumlah tiket yang diminta tidak tersedia.",
            "Pesanan tidak ditemukan.",
            "Acara tidak lagi menerima pembayaran.",
            "Pilih metode pembayaran simulasi.",
            "Simulasi tidak diizinkan untuk pesanan ini."
        )

        val message = runCatching {
            response.jsonObject().optString("message")
        }.getOrDefault("")

        throw IllegalStateException(
            if (message in allowedMessages) {
                message
            } else {
                "Permintaan belum berhasil (HTTP ${response.statusCode})."
            }
        )
    }
}