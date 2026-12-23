package com.kelompok7.atik.auth.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

/**
 * Wadah formulir dengan siluet tiket.
 *
 * Gambar dekoratif dipisahkan dari kolom dan tombol,
 * sehingga isinya tetap komponen Android biasa.
 */
class TicketFormLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val ticketPath = Path()
    private val cutoutPath = Path()

    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val perforationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(166, 205, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        pathEffect = DashPathEffect(
            floatArrayOf(dp(5f), dp(5f)),
            0f
        )
    }

    private var perforationY = 0f

    init {
        orientation = VERTICAL

        // LinearLayout harus ikut menggambar latarnya sendiri.
        setWillNotDraw(false)
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int
    ) {
        super.onLayout(changed, left, top, right, bottom)

        updateTicketShape()
    }

    private fun updateTicketShape() {
        if (width == 0 || height == 0) return

        val panelWidth = width.toFloat()
        val panelHeight = height.toFloat()
        val cornerRadius = dp(14f)

        ticketPath.reset()
        ticketPath.addRoundRect(
            0f,
            0f,
            panelWidth,
            panelHeight,
            cornerRadius,
            cornerRadius,
            Path.Direction.CW
        )

        cutoutPath.reset()

        addEdgeCutouts(panelWidth, panelHeight)
        updatePerforationPosition()
        addSideCutouts(panelWidth)

        ticketPath.op(cutoutPath, Path.Op.DIFFERENCE)

        invalidate()
    }

    private fun addEdgeCutouts(
        panelWidth: Float,
        panelHeight: Float
    ) {
        val cutoutCount = 9
        val spacing = panelWidth / (cutoutCount + 1)
        val radius = minOf(dp(7f), spacing * 0.3f)

        for (index in 1..cutoutCount) {
            val centerX = spacing * index

            cutoutPath.addCircle(
                centerX,
                0f,
                radius,
                Path.Direction.CW
            )

            cutoutPath.addCircle(
                centerX,
                panelHeight,
                radius,
                Path.Direction.CW
            )
        }
    }

    private fun updatePerforationPosition() {
        val separator = findViewWithTag<View>(PERFORATION_TAG)

        perforationY = if (separator != null) {
            separator.top + separator.height / 2f
        } else {
            height * 0.33f
        }
    }

    private fun addSideCutouts(panelWidth: Float) {
        val radius = dp(13f)

        cutoutPath.addCircle(
            0f,
            perforationY,
            radius,
            Path.Direction.CW
        )

        cutoutPath.addCircle(
            panelWidth,
            perforationY,
            radius,
            Path.Direction.CW
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        canvas.drawPath(ticketPath, surfacePaint)

        canvas.drawLine(
            dp(17f),
            perforationY,
            width.toFloat() - dp(17f),
            perforationY,
            perforationPaint
        )
    }

    private fun dp(value: Float): Float {
        return value * resources.displayMetrics.density
    }

    companion object {
        private const val PERFORATION_TAG = "ticket_perforation"
    }
}