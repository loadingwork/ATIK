package com.kelompok7.atik.checkout

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton

/** Komponen visual checkout. Tidak mengirim atau mengubah data pesanan. */
class CheckoutUi(private val activity: AppCompatActivity) {
    val blue = Color.rgb(25, 96, 240)
    val navy = Color.rgb(16, 42, 67)
    val gray = Color.rgb(96, 112, 128)
    val soft = Color.rgb(237, 244, 255)
    val line = Color.rgb(225, 232, 240)
    val green = Color.rgb(18, 145, 103)
    private val surface = Color.rgb(247, 249, 252)
    lateinit var body: LinearLayout
        private set
    private lateinit var footer: LinearLayout

    fun page(title: String, back: () -> Unit) {
        val root = column().apply { setBackgroundColor(surface) }
        val toolbar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(20), dp(6))
            setBackgroundColor(Color.WHITE)
            minimumHeight = dp(64)
        }
        toolbar.addView(ImageButton(activity).apply {
            setImageDrawable(CheckoutSymbol("back", navy))
            background = rounded(Color.WHITE, 12)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            contentDescription = "Kembali"
            setOnClickListener { back() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        toolbar.addView(text(title, 18, true).apply {
            setPadding(dp(8), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(toolbar)
        body = column().apply { setPadding(dp(20), dp(20), dp(20), dp(24)) }
        val scroll = NestedScrollView(activity).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        footer = column().apply {
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(8), dp(20), dp(16))
            elevation = dp(4).toFloat()
        }
        root.addView(footer)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        // Tinggi root harus memenuhi layar agar footer tidak mengikuti tinggi konten.
        activity.setContentView(root, ViewGroup.LayoutParams(-1, -1))
        ViewCompat.requestApplyInsets(root)
    }

    fun text(value: String, size: Int = 15, bold: Boolean = false): TextView =
        TextView(activity).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(navy)
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            setLineSpacing(dp(3).toFloat(), 1f)
            layoutParams = margins(bottom = 10)
        }

    fun column(): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = margins()
    }

    fun rounded(color: Int, radius: Int = 16, stroke: Int = line): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    fun panel(): LinearLayout = column().apply {
        background = rounded(Color.WHITE)
        setPadding(dp(16), dp(16), dp(16), dp(12))
        layoutParams = margins(bottom = 16)
    }

    fun card(vararg lines: String): LinearLayout = panel().apply {
        lines.forEachIndexed { index, value ->
            addView(text(value, if (index == 0) 17 else 14, index == 0).apply {
                if (index > 0) setTextColor(gray)
            })
        }
    }

    fun notice(title: String, description: String): LinearLayout = column().apply {
        background = rounded(soft, 12, soft)
        setPadding(dp(14), dp(12), dp(14), dp(4))
        addView(text(title, 13, true).apply { setTextColor(blue) })
        addView(text(description, 12).apply { setTextColor(gray) })
        layoutParams = margins(bottom = 16)
    }

    fun eventCard(title: String, subtitle: String): LinearLayout = panel().apply {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val sameEvent = title == activity.intent.getStringExtra("event_title")
        val poster = if (sameEvent) activity.intent.getIntExtra("event_image", 0) else 0
        if (poster != 0) {
            row.addView(android.widget.ImageView(activity).apply {
                setImageResource(poster)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                background = rounded(Color.WHITE, 10)
                clipToOutline = true
                contentDescription = "Poster $title"
            }, LinearLayout.LayoutParams(dp(66), dp(78)).apply { rightMargin = dp(12) })
        }
        val details = column()
        details.addView(text(title, 16, true))
        val schedule = if (sameEvent) activity.intent.getStringExtra("event_schedule").orEmpty() else ""
        if (schedule.isNotBlank()) {
            details.addView(text(schedule, 12).apply { setTextColor(gray) })
        }
        details.addView(text(subtitle, 13).apply { setTextColor(gray) })
        row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        addView(row)
    }

    fun steps(active: Int): View = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = margins(bottom = 20)
        listOf("Data", "Konfirmasi", "Bayar").forEachIndexed { index, label ->
            val number = index + 1
            val cell = column().apply { gravity = Gravity.CENTER }
            cell.addView(text(number.toString(), 13, true).apply {
                gravity = Gravity.CENTER
                background = rounded(if (number <= active) blue else Color.WHITE, 16)
                setTextColor(if (number <= active) Color.WHITE else gray)
            }, LinearLayout.LayoutParams(dp(32), dp(32)))
            cell.addView(text(label, 11, number == active).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, 0)
                setTextColor(if (number == active) blue else gray)
            })
            addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    fun field(title: String, value: String, type: Int): EditText {
        body.addView(text(title, 13, true).apply { layoutParams = margins(bottom = 6) })
        val input = EditText(activity).apply {
            inputType = type
            setSingleLine(true)
            setText(value)
            hint = when {
                title.startsWith("Email") -> "nama@email.com"
                title.startsWith("WhatsApp") -> "Contoh: 081234567890"
                else -> "Nama sesuai identitas"
            }
            textSize = 15f
            setTextColor(navy)
            setHintTextColor(gray)
            backgroundTintList = null
            background = rounded(Color.WHITE, 12)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            minimumHeight = dp(54)
            setOnFocusChangeListener { _, focused ->
                background = rounded(Color.WHITE, 12, if (focused) blue else line)
            }
        }
        body.addView(input, margins(bottom = 18))
        return input
    }

    fun amountRow(label: String, amount: String, total: Boolean = false): View =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            addView(text(label, if (total) 16 else 13, total).apply {
                setTextColor(if (total) navy else gray)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(text(amount, if (total) 18 else 14, total).apply {
                gravity = Gravity.END
                setTextColor(if (total) blue else navy)
            }, LinearLayout.LayoutParams(-2, -2))
        }

    fun costs(subtotal: String, fee: String, total: String): View = panel().apply {
        background = rounded(soft, 14, soft)
        addView(text("Rincian pembayaran", 16, true))
        addView(amountRow("Subtotal tiket", subtotal))
        addView(amountRow("Biaya layanan", fee))
        addView(View(activity).apply { setBackgroundColor(line) }, LinearLayout.LayoutParams(-1, dp(1)))
        addView(amountRow("Total", total, true))
    }

    fun methodCard(title: String, subtitle: String, selected: Boolean, click: () -> Unit): View =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(if (selected) soft else Color.WHITE, 14, if (selected) blue else line)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = margins(bottom = 10)
            minimumHeight = dp(70)
            val details = column()
            details.addView(text(title, 15, true).apply { layoutParams = margins(bottom = 3) })
            details.addView(text(subtitle, 11).apply {
                setTextColor(gray)
                layoutParams = margins()
            })
            addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            addView(android.widget.ImageView(activity).apply {
                setImageDrawable(CheckoutSymbol(if (selected) "selected" else "circle", blue))
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
            isClickable = true
            isFocusable = true
            isSelected = selected
            contentDescription = "$title. $subtitle. ${if (selected) "Dipilih" else "Belum dipilih"}"
            setOnClickListener { click() }
        }

    fun statusHero(title: String, description: String, success: Boolean): View = column().apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(12), 0, dp(12))
        val color = if (success) green else blue
        addView(android.widget.ImageView(activity).apply {
            setImageDrawable(CheckoutSymbol(if (success) "check" else "clock", color))
            background = rounded(if (success) Color.rgb(229, 248, 239) else soft, 44, Color.TRANSPARENT)
            setPadding(dp(22), dp(22), dp(22), dp(22))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(88), dp(88)).apply { bottomMargin = dp(20) })
        addView(text(title, 23, true).apply { gravity = Gravity.CENTER })
        addView(text(description, 13).apply { gravity = Gravity.CENTER; setTextColor(gray) })
    }

    fun stateColors(on: Int, off: Int): ColorStateList = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(on, off)
    )

    fun button(label: String, filled: Boolean = true, action: () -> Unit): MaterialButton =
        MaterialButton(activity).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            cornerRadius = dp(14)
            insetTop = 0
            insetBottom = 0
            minimumHeight = dp(52)
            minWidth = 0
            setPadding(dp(16), dp(10), dp(16), dp(10))
            backgroundTintList = ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(line, if (filled) blue else Color.WHITE)
            )
            setTextColor(ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(gray, if (filled) Color.WHITE else blue)
            ))
            strokeWidth = if (filled) 0 else dp(1)
            strokeColor = ColorStateList.valueOf(line)
            layoutParams = margins(bottom = 10)
            setOnClickListener { action() }
        }

    fun action(label: String, filled: Boolean = true, click: () -> Unit): MaterialButton =
        button(label, filled, click).also {
            footer.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }

    fun margins(bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(bottom) }

    fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + 0.5f).toInt()
}

/** Ikon vektor yang digambar langsung; tidak bergantung pada karakter font perangkat. */
internal class CheckoutSymbol(private val kind: String, private val tint: Int) : Drawable() {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint
        style = Paint.Style.STROKE
        strokeWidth = 2.3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
        when (kind) {
            "back" -> {
                canvas.drawLine(19f, 12f, 5f, 12f, pen)
                canvas.drawLine(5f, 12f, 11f, 6f, pen)
                canvas.drawLine(5f, 12f, 11f, 18f, pen)
            }
            "check" -> {
                canvas.drawLine(4f, 12f, 10f, 18f, pen)
                canvas.drawLine(10f, 18f, 20f, 6f, pen)
            }
            else -> {
                canvas.drawCircle(12f, 12f, 9f, pen)
                if (kind == "selected") {
                    pen.style = Paint.Style.FILL
                    canvas.drawCircle(12f, 12f, 5f, pen)
                    pen.style = Paint.Style.STROKE
                } else if (kind == "clock") {
                    canvas.drawLine(12f, 6f, 12f, 12f, pen)
                    canvas.drawLine(12f, 12f, 16f, 14f, pen)
                }
            }
        }
        canvas.restore()
    }
    override fun setAlpha(alpha: Int) { pen.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { pen.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
