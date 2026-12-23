package com.kelompok7.atik.eo

import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import com.google.android.material.materialswitch.MaterialSwitch
import org.json.JSONObject

class EoNotificationActivity : EoBaseActivity() {

    override val screenTitle = "Notifikasi EO"

    private val repo = EoOpsRepository()

    private val items = listOf(
        Triple("new_order", "Pesanan baru", "Saat pembeli membuat pesanan di acaramu"),
        Triple("order_paid", "Pembayaran berhasil", "Saat pesanan berstatus lunas"),
        Triple("checkin", "Check-in tiket", "Saat tiket dipindai di pintu masuk"),
        Triple("event_reminder", "Pengingat acara", "Pengingat sebelum acara dimulai"),
        Triple("payout", "Status pencairan", "Perubahan status pengajuan pencairan")
    )

    private val switches = mutableMapOf<String, MaterialSwitch>()

    override fun onReady() = load()

    private fun load() {
        showLoading("Memuat pengaturan…")
        io({ repo.prefsGet() }, { render(it) }, { showError(it) { load() } })
    }

    private fun render(prefs: JSONObject) {
        body.removeAllViews()
        switches.clear()

        val c = card("Pemberitahuan")
        label(c, "Atur jenis pemberitahuan akun dan acara EO. Perubahan tersimpan otomatis.", 13f, muted)

        items.forEach { (key, title, sub) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            label(texts, title, 15f, navy, true)
            label(texts, sub, 12f, muted)
            row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val sw = MaterialSwitch(this).apply { isChecked = prefs.optBoolean(key, true) }
            row.addView(sw)
            switches[key] = sw
            c.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        // Pasang listener setelah nilai awal terisi agar tidak memicu simpan
        switches.values.forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ -> save() }
        }
    }

    private fun save() {
        val payload = JSONObject()
        switches.forEach { (key, sw) -> payload.put(key, sw.isChecked) }
        io({ repo.prefsSet(payload) }, { }, { toast(it); load() })
    }
}