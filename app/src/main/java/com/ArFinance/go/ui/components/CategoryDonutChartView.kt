package com.ArFinance.go.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.ArFinance.go.R
import com.ArFinance.go.models.CategorySpendingPoint
import com.ArFinance.go.utils.CurrencyFormatter
import kotlin.math.min

class CategoryDonutChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var segments: List<CategorySpendingPoint> = emptyList()
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val emptyTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.border_subtle)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 26f
        textAlign = Paint.Align.CENTER
    }
    private val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_primary)
        textSize = 32f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val arcBounds = RectF()

    fun setData(data: List<CategorySpendingPoint>) {
        segments = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val diameter = min(w, h) - 48f
        if (diameter <= 20f) return

        val strokeW = (diameter * 0.16f).coerceIn(20f, 44f)
        arcPaint.strokeWidth = strokeW
        emptyTrackPaint.strokeWidth = strokeW

        val cx = w / 2f
        val cy = h / 2f
        val half = diameter / 2f
        arcBounds.set(cx - half, cy - half, cx + half, cy + half)

        val total = segments.sumOf { it.totalAmount }
        if (total <= 0L) {
            canvas.drawArc(arcBounds, 0f, 360f, false, emptyTrackPaint)
            canvas.drawText("Pengeluaran", cx, cy - 8f, titlePaint)
            canvas.drawText("Rp 0", cx, cy + 32f, totalPaint)
            return
        }

        var startAngle = -90f
        segments.forEach { seg ->
            val sweep = (seg.totalAmount.toFloat() / total.toFloat()) * 360f
            arcPaint.color = runCatching { Color.parseColor(seg.colorHex) }
                .getOrDefault(ContextCompat.getColor(context, R.color.accent_primary))
            val gap = if (segments.size > 1) 1.5f else 0f
            canvas.drawArc(arcBounds, startAngle, (sweep - gap).coerceAtLeast(1f), false, arcPaint)
            startAngle += sweep
        }

        canvas.drawText("Total", cx, cy - 10f, titlePaint)
        canvas.drawText(CurrencyFormatter.formatCompact(total), cx, cy + 28f, totalPaint)
    }
}
