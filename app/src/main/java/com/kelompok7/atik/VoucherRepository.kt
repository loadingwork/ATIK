package com.kelompok7.atik

import android.content.Context
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseHttp
import com.kelompok7.atik.eo.EoEventRepository
import org.json.JSONArray
import org.json.JSONObject

data class AtikVoucher(
    val code: String,
    val title: String,
    val discountAmount: Long,
    val minPurchase: Long,
    val quota: Int,
    val eventId: Int? = null,
    val eventTitle: String = ""
)

/**
 * Mengelola voucher/promo per acara: membaca, memvalidasi, dan membuat ke tabel
 * Supabase `atik_vouchers` dengan cache lokal sebagai fallback.
 */
object VoucherRepository {

    private const val PREF_NAME = "atik_vouchers_cache"
    private const val KEY_LIST = "vouchers_json"

    fun listActiveVouchers(context: Context, eventIdFilter: Int? = null): List<AtikVoucher> {
        val token = runCatching { AuthSessionStore.requireValidSession().accessToken }.getOrNull()
        if (token != null) {
            val eventFilterQuery = if (eventIdFilter != null && eventIdFilter > 0) {
                "&event_id=eq.$eventIdFilter"
            } else {
                ""
            }
            val resp = runCatching {
                SupabaseHttp.get(
                    path = "/rest/v1/atik_vouchers?select=code,title,discount_amount,min_purchase,quota,event_id,is_active&is_active=eq.true$eventFilterQuery&order=created_at.desc",
                    accessToken = token
                )
            }.getOrNull()

            if (resp != null && resp.isSuccessful) {
                val arr = JSONArray(resp.body)
                return List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val evId = if (o.has("event_id") && !o.isNull("event_id")) o.optInt("event_id") else null
                    AtikVoucher(
                        code = o.optString("code"),
                        title = o.optString("title"),
                        discountAmount = o.optLong("discount_amount", 0L),
                        minPurchase = o.optLong("min_purchase", 0L),
                        quota = o.optInt("quota", 0),
                        eventId = evId
                    )
                }
            }
        }
        val local = loadLocal(context)
        return if (eventIdFilter != null && eventIdFilter > 0) {
            local.filter { it.eventId == eventIdFilter }
        } else {
            local
        }
    }

    fun validateVoucherForEvent(
        context: Context,
        rawCode: String,
        eventId: Int,
        subtotal: Long
    ): AtikVoucher {
        val cleanCode = rawCode.trim().uppercase()
        require(cleanCode.isNotBlank()) { "Masukkan kode voucher terlebih dahulu." }

        val all = listActiveVouchers(context)
        val match = all.firstOrNull { it.code.equals(cleanCode, ignoreCase = true) }
            ?: throw IllegalStateException("Kode voucher \"$cleanCode\" tidak ditemukan atau sudah tidak aktif.")

        if (match.eventId != null && match.eventId != eventId) {
            throw IllegalStateException("Voucher \"$cleanCode\" tidak berlaku untuk acara ini.")
        }
        if (match.quota <= 0) {
            throw IllegalStateException("Kuota voucher \"$cleanCode\" sudah habis.")
        }
        if (subtotal < match.minPurchase) {
            throw IllegalStateException("Minimal belanja untuk voucher ini adalah Rp${match.minPurchase}.")
        }
        return match
    }

    fun createVoucher(
        context: Context,
        eventId: Int,
        eventTitle: String,
        code: String,
        title: String,
        discountAmount: Long,
        minPurchase: Long,
        quota: Int
    ) {
        val cleanCode = code.trim().uppercase()
        require(eventId > 0) { "Pilih acara terlebih dahulu." }
        require(cleanCode.length in 3..24) { "Kode voucher harus 3–24 karakter." }
        require(title.trim().length >= 3) { "Judul promo minimal 3 karakter." }
        require(discountAmount >= 1000) { "Nominal diskon minimal Rp1.000." }
        require(quota >= 1) { "Kuota voucher minimal 1." }

        val session = AuthSessionStore.requireValidSession()
        val orgId = runCatching { EoEventRepository().getOrganizationId() }.getOrNull()

        val payload = JSONObject()
            .put("event_id", eventId)
            .put("code", cleanCode)
            .put("title", title.trim())
            .put("discount_amount", discountAmount)
            .put("min_purchase", minPurchase.coerceAtLeast(0L))
            .put("quota", quota)
            .put("is_active", true)
        if (orgId != null) payload.put("organization_id", orgId)

        val resp = runCatching {
            SupabaseHttp.post(
                path = "/rest/v1/atik_vouchers",
                payload = payload,
                accessToken = session.accessToken
            )
        }.getOrNull()

        val item = AtikVoucher(
            code = cleanCode,
            title = title.trim(),
            discountAmount = discountAmount,
            minPurchase = minPurchase.coerceAtLeast(0L),
            quota = quota,
            eventId = eventId,
            eventTitle = eventTitle
        )
        saveLocal(context, item)

        if (resp != null && !resp.isSuccessful && resp.statusCode != 404) {
            val msg = runCatching { JSONObject(resp.body).optString("message") }.getOrDefault("")
            if (msg.isNotBlank() && !msg.contains("relation", ignoreCase = true)) {
                throw IllegalStateException(msg)
            }
        }
    }

    private fun loadLocal(context: Context): List<AtikVoucher> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_LIST, null)
            ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val evId = if (o.has("event_id") && !o.isNull("event_id")) o.optInt("event_id") else null
            AtikVoucher(
                code = o.optString("code"),
                title = o.optString("title"),
                discountAmount = o.optLong("discount_amount", 0L),
                minPurchase = o.optLong("min_purchase", 0L),
                quota = o.optInt("quota", 0),
                eventId = evId,
                eventTitle = o.optString("event_title", "")
            )
        }
    }

    private fun saveLocal(context: Context, item: AtikVoucher) {
        val existing = loadLocal(context).filterNot { it.code.equals(item.code, ignoreCase = true) }
        val updated = listOf(item) + existing
        val arr = JSONArray()
        updated.forEach { v ->
            arr.put(
                JSONObject()
                    .put("code", v.code)
                    .put("title", v.title)
                    .put("discount_amount", v.discountAmount)
                    .put("min_purchase", v.minPurchase)
                    .put("quota", v.quota)
                    .put("event_id", v.eventId ?: JSONObject.NULL)
                    .put("event_title", v.eventTitle)
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LIST, arr.toString()).apply()
    }
}
