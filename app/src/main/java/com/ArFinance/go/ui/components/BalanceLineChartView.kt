package com.ArFinance.go.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.ArFinance.go.R
import com.ArFinance.go.models.PeriodChartPoint
import com.ArFinance.go.utils.CurrencyFormatter
import kotlin.math.max

class BalanceLineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var points: List<PeriodChartPoint> = emptyList()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.accent_primary)
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.accent_primary)
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.border_subtle)
        strokeWidth = 1.5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }
    private val yTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 22f
        textAlign = Paint.Align.RIGHT
    }
    private val linePath = Path()

    fun setData(data: List<PeriodChartPoint>) {
        points = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val leftPad = 120f
        val rightPad = 28f
        val topPad = 28f
        val bottomPad = 56f
        val chartW = (w - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

        if (points.isEmpty()) {
            canvas.drawText("Belum ada riwayat saldo", leftPad + chartW / 2f, topPad + chartH / 2f, textPaint)
            return
        }

        val minVal = points.minOf { it.netBalance }
        val maxVal = points.maxOf { it.netBalance }
        val span = max(maxVal - minVal, 1_000L)

        for (i in 0..2) {
            val fraction = i / 2f
            val y = topPad + chartH * (1f - fraction)
            canvas.drawLine(leftPad, y, w - rightPad, y, gridPaint)
            val valLabel = minVal + (span * fraction).toLong()
            canvas.drawText(CurrencyFormatter.formatCompact(valLabel), leftPad - 12f, y + 8f, yTextPaint)
        }

        linePath.reset()
        val count = points.size
        val labelStep = max(1, count / 5)

        points.forEachIndexed { idx, pt ->
            val x = if (count == 1) {
                leftPad + chartW / 2f
            } else {
                leftPad + (idx.toFloat() / (count - 1).toFloat()) * chartW
            }
            val norm = (pt.netBalance - minVal).toFloat() / span.toFloat()
            val y = topPad + chartH * (1f - norm)
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }
        canvas.drawPath(linePath, linePaint)

        points.forEachIndexed { idx, pt ->
            val x = if (count == 1) {
                leftPad + chartW / 2f
            } else {
                leftPad + (idx.toFloat() / (count - 1).toFloat()) * chartW
            }
            val norm = (pt.netBalance - minVal).toFloat() / span.toFloat()
            val y = topPad + chartH * (1f - norm)
            canvas.drawCircle(x, y, 7f, dotPaint)
            if (idx % labelStep == 0 || idx == points.lastIndex) {
                canvas.drawText(pt.label, x, h - 18f, textPaint)
            }
        }
    }
}
