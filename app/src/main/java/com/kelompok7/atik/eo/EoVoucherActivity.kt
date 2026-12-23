package com.kelompok7.atik.eo

import android.text.InputType
import android.widget.Toast
import com.kelompok7.atik.AtikVoucher
import com.kelompok7.atik.VoucherRepository
import java.text.NumberFormat
import java.util.Locale

/**
 * Halaman EO untuk membuat dan mengelola voucher per acara:
 * 1) Tampilkan daftar card acara milik EO
 * 2) Klik salah satu acara untuk membuat & melihat voucher khusus acara tersebut.
 */
class EoVoucherActivity : EoBaseActivity() {

    override val screenTitle = "Voucher & Promo EO"

    private val rupiah = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private var selectedEvent: EoEventModel? = null

    override fun onReady() = loadEvents()

    private fun loadEvents() {
        selectedEvent = null
        showLoading("Memuat daftar acara Anda…")
        io(
            { EoEventRepository().listEvents() },
            { renderEventPicker(it) },
            { showError(it) { loadEvents() } }
        )
    }

    private fun renderEventPicker(events: List<EoEventModel>) {
        body.removeAllViews()

        val info = card("Pilih acara untuk membuat voucher")
        label(info, "Klik salah satu card acara di bawah untuk membuat voucher khusus acara tersebut.", 13f, muted)

        if (events.isEmpty()) {
            val empty = card("Belum ada acara")
            label(empty, "Buat acara terlebih dahulu dari tab Acara agar dapat menambahkan voucher.", 14f, muted)
            return
        }

        events.forEach { ev ->
            val evCard = card(ev.title)
            val statusText = if (ev.status == "published") "Aktif" else "Draf"
            label(evCard, "${ev.startsAt.take(10)} · ${ev.city} · Status: $statusText", 13f, muted)
            button(evCard, "Kelola Voucher Acara Ini") {
                openEventVoucher(ev)
            }
        }
    }

    private fun openEventVoucher(ev: EoEventModel) {
        selectedEvent = ev
        showLoading("Memuat voucher ${ev.title}…")
        io(
            { VoucherRepository.listActiveVouchers(applicationContext, eventIdFilter = ev.id) },
            { renderEventVoucherForm(ev, it) },
            { showError(it) { openEventVoucher(ev) } }
        )
    }

    private fun renderEventVoucherForm(ev: EoEventModel, vouchers: List<AtikVoucher>) {
        body.removeAllViews()

        val headerCard = card(ev.title)
        label(headerCard, "Voucher yang dibuat di sini hanya berlaku untuk acara ini.", 13f, muted)
        button(headerCard, "← Pilih Acara Lain", false) {
            loadEvents()
        }

        val form = card("Buat voucher untuk acara ini")
        val titleInput = field(form, "Nama promo (misal: Diskon Early Bird)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val codeInput = field(form, "Kode voucher (misal: SENJA20)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS)
        val discountInput = field(form, "Nominal potongan (Rp)", InputType.TYPE_CLASS_NUMBER)
        val minInput = field(form, "Minimal belanja (Rp, boleh 0)", InputType.TYPE_CLASS_NUMBER)
        val quotaInput = field(form, "Kuota pemakaian", InputType.TYPE_CLASS_NUMBER)

        button(form, "Simpan & Terbitkan Voucher") { btn ->
            val title = titleInput.text.toString().trim()
            val code = codeInput.text.toString().trim().uppercase()
            val discount = discountInput.text.toString().toLongOrNull() ?: 0L
            val minPurchase = minInput.text.toString().toLongOrNull() ?: 0L
            val quota = quotaInput.text.toString().toIntOrNull() ?: 0
            when {
                title.length < 3 -> titleInput.error = "Minimal 3 karakter."
                code.length !in 3..24 -> codeInput.error = "Kode 3–24 karakter."
                discount < 1000 -> discountInput.error = "Minimal Rp1.000."
                quota < 1 -> quotaInput.error = "Kuota minimal 1."
                else -> {
                    btn.isEnabled = false
                    io(
                        {
                            VoucherRepository.createVoucher(
                                context = applicationContext,
                                eventId = ev.id,
                                eventTitle = ev.title,
                                code = code,
                                title = title,
                                discountAmount = discount,
                                minPurchase = minPurchase,
                                quota = quota
                            )
                        },
                        {
                            Toast.makeText(this, "Voucher $code berhasil dibuat untuk ${ev.title}!", Toast.LENGTH_SHORT).show()
                            openEventVoucher(ev)
                        },
                        { msg ->
                            toast(msg)
                            btn.isEnabled = true
                        }
                    )
                }
            }
        }

        val listCard = card("Voucher aktif untuk acara ini (${vouchers.size})")
        if (vouchers.isEmpty()) {
            label(listCard, "Belum ada voucher untuk acara ini.", 14f, muted)
        } else {
            vouchers.forEach { v ->
                label(listCard, "${v.code} · ${v.title}", 15f, navy, true)
                label(listCard, "Potongan ${rupiah.format(v.discountAmount)} · Min ${rupiah.format(v.minPurchase)} · Kuota ${v.quota}", 13f, muted)
            }
        }
    }
}
