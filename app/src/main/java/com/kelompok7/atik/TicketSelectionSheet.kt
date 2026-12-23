package com.kelompok7.atik

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.checkout.CheckoutActivity
import com.kelompok7.atik.checkout.CheckoutUi
import com.kelompok7.atik.data.events.TicketType
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

/** Pilihan tiket diperbarui tanpa membangun ulang seluruh dialog. */
class TicketSelectionSheet(
    private val context: Context,
    private val eventTitle: String,
    tickets: List<TicketType>,
    private val eventImage: Int = 0,
    private val eventSchedule: String = ""
) {
    private val available = tickets.filter { it.maxPerOrder > 0 && it.price >= 0 }
    private val activity = context as AppCompatActivity
    private val ui = CheckoutUi(activity)
    private val dialog = BottomSheetDialog(context)
    private val money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private var index = 0
    private var quantity = 1
    private var openingCheckout = false
    private lateinit var options: LinearLayout
    private lateinit var counter: TextView
    private lateinit var maximum: TextView
    private lateinit var subtotal: TextView
    private lateinit var minus: MaterialButton
    private lateinit var plus: MaterialButton

    fun show() {
        if (available.isEmpty() || activity.isFinishing || activity.isDestroyed) return
        val root = ui.column().apply {
            background = ui.rounded(Color.WHITE, 24, Color.WHITE)
        }
        val content = ui.column().apply { setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12)) }
        content.addView(View(context).apply {
            background = ui.rounded(ui.line, 3, ui.line)
        }, LinearLayout.LayoutParams(ui.dp(36), ui.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = ui.dp(20)
        })
        content.addView(ui.text("Pilih tiket", 23, true))
        content.addView(ui.text(eventTitle, 14).apply { setTextColor(ui.gray) })
        options = ui.column()
        content.addView(options)
        content.addView(ui.text("Jumlah tiket", 16, true))
        maximum = ui.text("", 12).apply { setTextColor(ui.gray) }
        content.addView(maximum)
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, ui.dp(4), 0, ui.dp(12))
        }
        minus = ui.button("−", false) {
            if (quantity > 1) { quantity--; updateSummary() }
        }.apply { contentDescription = "Kurangi jumlah tiket" }
        plus = ui.button("+", false) {
            if (quantity < available[index].maxPerOrder) { quantity++; updateSummary() }
        }.apply { contentDescription = "Tambah jumlah tiket" }
        counter = ui.text("1", 20, true).apply { gravity = Gravity.CENTER }
        row.addView(ui.text("Tiket", 14), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(minus, LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)))
        row.addView(counter, LinearLayout.LayoutParams(ui.dp(54), ui.dp(48)))
        row.addView(plus, LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)))
        content.addView(row)
        content.addView(ui.notice("Satu data pemesan", "Setiap tiket mendapatkan QR yang berbeda."))
        val scroll = NestedScrollView(context).apply {
            isFillViewport = true
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = ui.column().apply {
            setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(16))
            setBackgroundColor(Color.WHITE)
        }
        footer.addView(ui.text("Subtotal tiket", 12).apply { setTextColor(ui.gray) })
        subtotal = ui.text("", 24, true).apply { setTextColor(ui.blue) }
        footer.addView(subtotal)
        footer.addView(ui.text("Biaya layanan ditampilkan sebelum pembayaran.", 11).apply { setTextColor(ui.gray) })
        footer.addView(ui.button("Lanjut ke data pemesan") {
            if (!openingCheckout) {
                openingCheckout = true
                val ticket = available[index]
                val destination = Intent(context, CheckoutActivity::class.java).apply {
                    putExtra("request_id", UUID.randomUUID().toString())
                    putExtra("event_id", ticket.eventId)
                    putExtra("ticket_type_id", ticket.id)
                    putExtra("quantity", quantity)
                    putExtra("event_title", eventTitle)
                    putExtra("event_image", eventImage)
                    putExtra("event_schedule", eventSchedule)
                    putExtra("ticket_name", ticket.name)
                    putExtra("unit_price", ticket.price)
                }
                context.startActivity(destination)
                dialog.dismiss()
            }
        })
        root.addView(footer)
        ViewCompat.setOnApplyWindowInsetsListener(footer) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            view.setPadding(ui.dp(20) + safe.left, ui.dp(12), ui.dp(20) + safe.right, ui.dp(16) + safe.bottom)
            insets
        }
        dialog.setContentView(root)
        dialog.setOnShowListener {
            val height = (context.resources.displayMetrics.heightPixels * 0.88f).toInt()
            root.layoutParams = root.layoutParams.apply { this.height = height }
            dialog.behavior.skipCollapsed = true
            dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            ViewCompat.requestApplyInsets(footer)
        }
        renderOptions()
        updateSummary()
        dialog.show()
    }

    private fun renderOptions() {
        options.removeAllViews()
        available.forEachIndexed { position, ticket ->
            options.addView(ui.methodCard(ticket.name, money.format(ticket.price), position == index) {
                index = position
                quantity = quantity.coerceIn(1, available[index].maxPerOrder)
                renderOptions()
                updateSummary()
            })
        }
    }

    private fun updateSummary() {
        val ticket = available[index]
        counter.text = quantity.toString()
        maximum.text = "Maksimal ${ticket.maxPerOrder} tiket per pesanan"
        subtotal.text = money.format(ticket.price.toLong() * quantity)
        minus.isEnabled = quantity > 1
        plus.isEnabled = quantity < ticket.maxPerOrder
    }
}
