package com.kelompok7.atik.eo

import android.content.Intent
import android.text.InputType
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

class EoPayoutActivity : EoBaseActivity() {

    override val screenTitle = "Rekening Pencairan"

    private val repo = EoOpsRepository()
    private val rupiah = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    override fun onReady() = load()

    private fun load() {
        showLoading("Memuat rekening & saldo…")
        io(
            {
                val stats = runCatching { repo.dashboardSummary() }.getOrNull()
                val overview = runCatching { repo.payoutOverview() }.getOrElse {
                    JSONObject().put("rpc_error", it.message ?: "RPC pencairan belum tersedia.")
                }
                if (stats != null) {
                    overview.put("revenue_formatted", stats.totalRevenueFormatted)
                    overview.put("sold_count", stats.totalTicketsSold)
                }
                overview
            },
            { render(it) },
            { showError(it) { load() } }
        )
    }

    private fun render(data: JSONObject) {
        body.removeAllViews()

        val rpcError = data.optString("rpc_error", "")
        val balanceCard = card("Ringkasan pendapatan")
        val revText = data.optString("revenue_formatted", "Rp0")
        val soldCount = data.optInt("sold_count", 0)
        label(balanceCard, revText, 22f, navy, true)
        label(balanceCard, "Total dari $soldCount tiket lunas", 13f, muted)
        if (rpcError.isNotBlank()) {
            label(balanceCard, "Catatan server pencairan: $rpcError", 12f, muted)
        }

        val bank = data.optJSONObject("bank")
        val bankCard = card("Rekening tujuan")
        if (bank == null) {
            label(bankCard, "Rekening belum diisi. Lengkapi lewat menu Verifikasi EO.", 14f, muted)
        } else {
            label(bankCard, bank.optString("bank_name"), 16f, navy, true)
            label(bankCard, bank.optString("account_masked"), 15f, navy)
            label(bankCard, "a.n. ${bank.optString("account_holder")}", 13f, muted)
        }
        label(bankCard, "Mengubah rekening memerlukan verifikasi ulang penyelenggara.", 12f, muted)
        button(bankCard, "Ubah rekening", false) {
            startActivity(Intent(this, EoOrganizationProfileActivity::class.java))
        }

        val requestCard = card("Ajukan pencairan")
        label(requestCard, "Pencairan diproses admin ATIK ke rekening di atas. Minimal Rp10.000.", 13f, muted)
        val amountInput = field(requestCard, "Nominal (Rp)", InputType.TYPE_CLASS_NUMBER)
        button(requestCard, "Ajukan pencairan") { btn ->
            val amount = amountInput.text.toString().toLongOrNull()
            when {
                bank == null -> toast("Lengkapi rekening terlebih dahulu.")
                amount == null || amount < 10_000 -> amountInput.error = "Minimal Rp10.000."
                else -> {
                    btn.isEnabled = false
                    io({ repo.requestPayout(amount) },
                        { toast("Pengajuan pencairan terkirim."); load() },
                        { toast(it); btn.isEnabled = true })
                }
            }
        }

        val historyCard = card("Riwayat pencairan")
        val payouts = data.optJSONArray("payouts")
        if (payouts == null || payouts.length() == 0) {
            label(historyCard, "Belum ada pengajuan pencairan.", 14f, muted)
        } else {
            for (i in 0 until payouts.length()) {
                val p = payouts.getJSONObject(i)
                val status = when (p.optString("status")) {
                    "processed" -> "Selesai"
                    "rejected" -> "Ditolak"
                    else -> "Menunggu"
                }
                label(historyCard, rupiah.format(p.optLong("amount")), 15f, navy, true)
                label(historyCard, "$status · ${p.optString("requested_at").take(10)}", 12f, muted)
            }
        }
    }
}