package com.kelompok7.atik.eo

import android.text.InputType

class EoSecurityActivity : EoBaseActivity() {

    override val screenTitle = "Privasi & Keamanan"

    private val repo = EoOpsRepository()

    override fun onReady() {
        val passwordType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

        val change = card("Ubah password")
        label(change, "Gunakan minimal 8 karakter dan jangan memakai password yang sama di aplikasi lain.", 13f, muted)
        val newPass = field(change, "Password baru", passwordType)
        val confirm = field(change, "Ulangi password baru", passwordType)
        button(change, "Simpan password") { btn ->
            val a = newPass.text.toString()
            val b = confirm.text.toString()
            when {
                a.length < 8 -> newPass.error = "Minimal 8 karakter."
                a != b -> confirm.error = "Password tidak sama."
                else -> {
                    btn.isEnabled = false
                    io({ repo.changePassword(a) },
                        {
                            newPass.setText("")
                            confirm.setText("")
                            btn.isEnabled = true
                            toast("Password berhasil diubah.")
                        },
                        { toast(it); btn.isEnabled = true })
                }
            }
        }

        val info = card("Keamanan akun")
        label(info, "• Sesi login disimpan terenkripsi di perangkat ini.", 14f, navy)
        label(info, "• Password tidak disimpan di aplikasi.", 14f, navy)
        label(info, "• Keluar dari akun menghapus sesi lokal. Lakukan dari halaman Akun EO bila memakai perangkat bersama.", 14f, navy)

        val privacy = card("Privasi data")
        label(privacy, "Data penyelenggara dan rekening hanya dipakai untuk verifikasi dan pencairan hasil penjualan.", 14f, navy)
    }
}