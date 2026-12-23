package com.kelompok7.atik.eo

import android.text.InputType
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AlertDialog
import org.json.JSONArray

class EoStaffActivity : EoBaseActivity() {

    override val screenTitle = "Tim & Petugas"

    private val repo = EoOpsRepository()

    override fun onReady() = load()

    private fun load() {
        showLoading("Memuat tim…")
        io({ repo.staffList() }, { render(it) }, { showError(it) { load() } })
    }

    private fun render(list: JSONArray) {
        body.removeAllViews()

        val form = card("Tambah anggota")
        label(form, "Admin membantu mengelola acara. Petugas lapangan memindai QR tiket saat check-in.", 13f, muted)
        val nameInput = field(form, "Nama lengkap", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val emailInput = field(form, "Email", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)

        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val rPetugas = RadioButton(this).apply { id = View.generateViewId(); text = "Petugas lapangan"; setTextColor(navy); isChecked = true }
        val rAdmin = RadioButton(this).apply { id = View.generateViewId(); text = "Admin"; setTextColor(navy) }
        group.addView(rPetugas)
        group.addView(rAdmin)
        form.addView(group)

        button(form, "Tambahkan") { btn ->
            val name = nameInput.text.toString().trim()
            val email = emailInput.text.toString().trim()
            when {
                name.length < 2 -> nameInput.error = "Isi nama lengkap."
                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> emailInput.error = "Isi email yang valid."
                else -> {
                    btn.isEnabled = false
                    val role = if (rAdmin.isChecked) "admin" else "petugas"
                    io({ repo.staffAdd(name, email, role) },
                        { toast("Anggota ditambahkan."); load() },
                        { toast(it); btn.isEnabled = true })
                }
            }
        }

        val members = card("Anggota tim (${list.length()})")
        if (list.length() == 0) {
            label(members, "Belum ada anggota.", 14f, muted)
        }
        for (i in 0 until list.length()) {
            val m = list.getJSONObject(i)
            val roleText = if (m.optString("role") == "admin") "Admin" else "Petugas lapangan"
            label(members, m.optString("full_name"), 15f, navy, true)
            label(members, m.optString("email"), 13f, muted)
            label(members, roleText, 12f, blue)
            button(members, "Hapus", false) {
                AlertDialog.Builder(this)
                    .setTitle("Hapus anggota?")
                    .setMessage("${m.optString("full_name")} tidak lagi menjadi bagian tim.")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Hapus") { _, _ ->
                        io({ repo.staffRemove(m.getLong("id")) },
                            { toast("Anggota dihapus."); load() })
                    }
                    .show()
            }
        }
    }
}