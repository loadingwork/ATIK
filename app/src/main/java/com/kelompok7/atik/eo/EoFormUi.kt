package com.kelompok7.atik.eo

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.button.MaterialButton

internal class EoFormUi(private val context: Context) {
    val blue = Color.rgb(18, 90, 242)
    val navy = Color.rgb(16, 42, 67)
    val muted = Color.rgb(88, 105, 123)
    val border = Color.rgb(218, 226, 237)
    val pale = Color.rgb(242, 246, 252)

    fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun label(
        value: String,
        size: Float = 14f,
        strong: Boolean = false
    ): TextView = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(if (strong) navy else muted)
        if (strong) {
            setTypeface(typeface, Typeface.BOLD)
        }
        setLineSpacing(dp(2).toFloat(), 1f)
    }

    fun helper(value: String): TextView =
        label(value, 12f, false).apply {
            setPadding(0, dp(4), 0, dp(8))
        }

    fun textAction(
        title: String,
        onClick: () -> Unit
    ): TextView = label(title, 14f, true).apply {
        setTextColor(blue)
        letterSpacing = 0f
        gravity = Gravity.CENTER
        minWidth = dp(72)
        minimumHeight = dp(48)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    fun section(title: String): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), border)
            }
            addView(
                label(title, 17f, true),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            )
        }

    fun message(value: String): TextView =
        label(value).apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(pale)
                cornerRadius = dp(8).toFloat()
            }
        }

    fun action(
        title: String,
        primary: Boolean,
        onClick: () -> Unit
    ): MaterialButton = MaterialButton(context).apply {
        text = title
        isAllCaps = false
        textSize = 14f
        letterSpacing = 0f
        cornerRadius = dp(10)
        minHeight = dp(48)
        minimumHeight = dp(48)
        backgroundTintList = ColorStateList.valueOf(
            if (primary) blue else Color.TRANSPARENT
        )
        setTextColor(if (primary) Color.WHITE else blue)
        strokeWidth = if (primary) 0 else dp(1)
        strokeColor = ColorStateList.valueOf(border)
        setOnClickListener { onClick() }
    }

    fun styleSpinner(spinner: Spinner) {
        val bg = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(10).toFloat()
            setStroke(dp(1), border)
        }
        val arrow = context.getDrawable(android.R.drawable.arrow_down_float)?.mutate()?.apply {
            setTint(navy)
        }
        if (arrow != null) {
            val layer = LayerDrawable(arrayOf(bg, arrow)).apply {
                setLayerGravity(1, Gravity.END or Gravity.CENTER_VERTICAL)
                setLayerInset(1, 0, 0, dp(12), 0)
            }
            spinner.background = layer
        } else {
            spinner.background = bg
        }
        spinner.setPadding(dp(12), 0, dp(36), 0)
        spinner.minimumHeight = dp(56)
    }

    fun stepper(current: Int): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val titles = listOf(
                "Identitas", "Alamat", "Rekening", "Dokumen"
            )
            titles.forEachIndexed { index, title ->
                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                }

                val numCircle = TextView(context).apply {
                    text = (index + 1).toString()
                    textSize = 12f
                    gravity = Gravity.CENTER
                    val isActive = index == current
                    val isPast = index < current
                    setTextColor(if (isActive) Color.WHITE else if (isPast) blue else muted)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isActive) blue else Color.WHITE)
                        if (!isActive) {
                            setStroke(dp(1), if (isPast) blue else border)
                        }
                    }
                }
                col.addView(numCircle, LinearLayout.LayoutParams(dp(24), dp(24)))

                val labelText = label(title, 11f, index == current).apply {
                    gravity = Gravity.CENTER
                    setTextColor(if (index <= current) navy else muted)
                    setPadding(0, dp(4), 0, 0)
                }
                col.addView(labelText)

                addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            }
        }
}
