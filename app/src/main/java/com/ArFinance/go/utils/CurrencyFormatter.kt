package com.ArFinance.go.utils

import java.text.NumberFormat
import java.util.Locale

object CurrencyFormatter {
    private val indoLocale = Locale("id", "ID")
    private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(indoLocale).apply {
        maximumFractionDigits = 0
    }

    fun formatRupiah(amount: Long, showPlusSign: Boolean = false): String {
        val absVal = kotlin.math.abs(amount)
        val formatted = numberFormat.format(absVal)
        return when {
            amount < 0L -> "-Rp $formatted"
            showPlusSign && amount > 0L -> "+Rp $formatted"
            else -> "Rp $formatted"
        }
    }

    fun formatCompact(amount: Long): String {
        val absVal = kotlin.math.abs(amount)
        val sign = if (amount < 0L) "-" else ""
        return when {
            absVal >= 1_000_000_000L -> String.format(indoLocale, "%s%.1fM", sign, absVal / 1_000_000_000.0)
            absVal >= 1_000_000L -> String.format(indoLocale, "%s%.1fjt", sign, absVal / 1_000_000.0)
            absVal >= 1_000L -> String.format(indoLocale, "%s%.0frb", sign, absVal / 1_000.0)
            else -> "$sign$absVal"
        }
    }
}
