package com.kelompok7.atik.eo

import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.kelompok7.atik.R

class EoHelpActivity : EoBaseActivity() {

    override val screenTitle = "Bantuan"

    private val faqs = listOf(
        "Bagaimana membuat acara?" to
                "Buka tab Acara, tekan + Tambah acara, isi data acara dan jenis tiket, lalu tekan Terbitkan.",
        "Kapan acara muncul di aplikasi pembeli?" to
                "Setelah diterbitkan, acara berstatus Aktif dan langsung tampil di Beranda pembeli. Acara Draf tidak tampil.",
        "Mengapa saya tidak bisa membuat acara?" to
                "Akun EO harus berstatus Disetujui. Cek menu Verifikasi EO untuk melihat status pengajuan.",
        "Bagaimana mencairkan hasil penjualan?" to
                "Buka Rekening Pencairan, pastikan rekening terisi, lalu ajukan nominal. Admin ATIK memprosesnya.",
        "Bagaimana melakukan check-in?" to
                "Buka tab Check-in lalu pindai QR di e-tiket pembeli, atau masukkan kode unik tiket."
    )

    override fun onReady() {
        val faqCard = card("Pertanyaan umum")
        faqs.forEach { (question, answer) ->
            val q = label(faqCard, "▸  $question", 15f, navy, true)
            q.setPadding(0, dp(8), 0, dp(4))
            val a = label(faqCard, answer, 14f, muted)
            a.visibility = View.GONE
            q.setOnClickListener {
                val open = a.visibility == View.VISIBLE
                a.visibility = if (open) View.GONE else View.VISIBLE
                q.text = (if (open) "▸  " else "▾  ") + question
            }
        }

        val supportEmail = getString(R.string.support_email)
        val supportWhatsApp = getString(R.string.support_whatsapp)

        val contact = card("Hubungi kami")
        label(contact, "Tidak menemukan jawabannya? Tim ATIK siap membantu.", 13f, muted)
        button(contact, "Kirim email") {
            runCatching {
                startActivity(
                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$supportEmail"))
                        .putExtra(Intent.EXTRA_SUBJECT, "Bantuan EO ATIK")
                )
            }.onFailure {
                toast("Tidak ada aplikasi email di perangkat ini. Hubungi $supportEmail.")
            }
        }
        button(contact, "Chat WhatsApp", false) {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$supportWhatsApp")))
            }.onFailure {
                toast("Tidak dapat membuka WhatsApp atau browser.")
            }
        }
    }
}