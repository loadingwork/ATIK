package com.kelompok7.atik.eo

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.R
import org.json.JSONObject

/** UI only. Status comes from loaded metadata, not from illustrations. */
internal class EoDocumentsView(
    context: Context,
    data: JSONObject,
    onPreview: (String, String) -> Unit,
    onUpload: (String) -> Unit,
    onOpenBank: () -> Unit
) {
    val view: View = LayoutInflater.from(context)
        .inflate(R.layout.atik_eof_documents_content_v5, null, false)

    init {
        bindCard(
            R.id.atik_eof_v5_ktp_card, "ktp", "Foto KTP",
            "Seluruh sisi terlihat, tulisan terbaca, tanpa pantulan.",
            R.drawable.atik_eof_guide_ktp, data, onPreview, onUpload
        )
        bindCard(
            R.id.atik_eof_v5_selfie_card, "selfie_ktp",
            "Foto diri bersama KTP", "Wajah dan KTP terlihat jelas.",
            R.drawable.atik_eof_guide_selfie, data, onPreview, onUpload
        )
        val bankStatus = view.findViewById<TextView>(R.id.atik_eof_v5_bank_status)
        bankStatus.text = if (data.value("doc.bank_proof") == "tersimpan") {
            "Dokumen tercatat pada tahap Rekening."
        } else {
            "Bukti rekening belum diunggah. Lengkapi pada tahap Rekening."
        }
        view.findViewById<MaterialButton>(R.id.atik_eof_v5_open_bank)
            .setOnClickListener { onOpenBank() }
    }

    private fun bindCard(
        cardId: Int,
        type: String,
        title: String,
        hint: String,
        illustration: Int,
        data: JSONObject,
        onPreview: (String, String) -> Unit,
        onUpload: (String) -> Unit
    ) {
        val card = view.findViewById<LinearLayout>(cardId)
        val uploaded = data.value("doc.$type") == "tersimpan"
        val path = data.value("doc.$type.path")
        card.findViewById<TextView>(R.id.atik_eof_v5_doc_title).text = title
        card.findViewById<TextView>(R.id.atik_eof_v5_doc_hint).text = hint
        card.findViewById<TextView>(R.id.atik_eof_v5_doc_status).text = when {
            uploaded && path.isNotBlank() -> "Dokumen tercatat · Belum diverifikasi"
            uploaded -> "Metadata tercatat · File belum dapat dibuka"
            else -> "Belum diunggah"
        }
        card.findViewById<ImageView>(R.id.atik_eof_v5_doc_guide).apply {
            setImageResource(illustration)
            contentDescription = "Ilustrasi panduan $title, bukan dokumen pengguna"
        }
        card.findViewById<MaterialButton>(R.id.atik_eof_v5_doc_preview).apply {
            visibility = if (uploaded && path.isNotBlank()) View.VISIBLE else View.GONE
            setOnClickListener { onPreview(title, path) }
        }
        card.findViewById<MaterialButton>(R.id.atik_eof_v5_doc_upload).apply {
            text = if (uploaded) "Ganti" else "Unggah"
            setOnClickListener { onUpload(type) }
        }
    }
}
