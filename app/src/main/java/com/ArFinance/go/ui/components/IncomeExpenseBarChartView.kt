package com.ArFinance.go.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.ArFinance.go.R
import com.ArFinance.go.models.PeriodChartPoint
import com.ArFinance.go.utils.CurrencyFormatter
import kotlin.math.max

class IncomeExpenseBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var points: List<PeriodChartPoint> = emptyList()

    private val incomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.semantic_income)
        style = Paint.Style.FILL
    }
    private val expensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.semantic_expense)
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.border_subtle)
        strokeWidth = 1.5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 26f
        textAlign = Paint.Align.CENTER
    }
    private val yTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 24f
        textAlign = Paint.Align.RIGHT
    }
    private val barRect = RectF()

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
        val rightPad = 24f
        val topPad = 28f
        val bottomPad = 60f
        val chartW = (w - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

        val maxVal = max(
            points.maxOfOrNull { max(it.income, it.expense) } ?: 0L,
            1000L
        )

        // Draw 3 horizontal grid lines + Y labels
        for (i in 0..2) {
            val fraction = i / 2f
            val y = topPad + chartH * (1f - fraction)
            canvas.drawLine(leftPad, y, w - rightPad, y, gridPaint)
            val labelVal = (maxVal * fraction).toLong()
            canvas.drawText(CurrencyFormatter.formatCompact(labelVal), leftPad - 12f, y + 8f, yTextPaint)
        }

        if (points.isEmpty()) {
            canvas.drawText("Belum ada data periode ini", leftPad + chartW / 2f, topPad + chartH / 2f, textPaint)
            return
        }

        val groupWidth = chartW / points.size
        val barWidth = (groupWidth * 0.28f).coerceIn(8f, 34f)
        val gap = (barWidth * 0.25f).coerceAtLeast(3f)
        val labelStep = max(1, points.size / 6)

        points.forEachIndexed { index, pt ->
            val centerX = leftPad + groupWidth * (index + 0.5f)
            val incomeH = (pt.income.toFloat() / maxVal.toFloat()) * chartH
            val expenseH = (pt.expense.toFloat() / maxVal.toFloat()) * chartH

            // Income bar
            barRect.set(
                centerX - barWidth - gap / 2f,
                topPad + chartH - incomeH,
                centerX - gap / 2f,
                topPad + chartH
            )
            if (pt.income > 0L) {
                canvas.drawRoundRect(barRect, 6f, 6f, incomePaint)
            }

            // Expense bar
            barRect.set(
                centerX + gap / 2f,
                topPad + chartH - expenseH,
                centerX + barWidth + gap / 2f,
                topPad + chartH
            )
            if (pt.expense > 0L) {
                canvas.drawRoundRect(barRect, 6f, 6f, expensePaint)
            }

            if (index % labelStep == 0 || index == points.lastIndex) {
                canvas.drawText(pt.label, centerX, h - 18f, textPaint)
            }
        }
    }
}
