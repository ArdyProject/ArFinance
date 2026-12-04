package com.ArFinance.go.domain

import com.ArFinance.go.models.DateFilterPreset
import com.ArFinance.go.models.DateRange
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateRangeHelper {
    val jakartaZone: ZoneId = ZoneId.of("Asia/Jakarta")
    private val indoLocale = Locale("id", "ID")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", indoLocale)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)
    private val monthTitleFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", indoLocale)
    private val csvDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun getRangeForPreset(
        preset: DateFilterPreset,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DateRange {
        val today = LocalDate.now(zoneId)
        return when (preset) {
            DateFilterPreset.TODAY -> DateRange(
                startMillis = startOfDayMillis(today, zoneId),
                endMillis = endOfDayMillis(today, zoneId),
                label = "Hari Ini"
            )
            DateFilterPreset.THIS_WEEK -> {
                val startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val endOfWeek = startOfWeek.plusDays(6)
                DateRange(
                    startMillis = startOfDayMillis(startOfWeek, zoneId),
                    endMillis = endOfDayMillis(endOfWeek, zoneId),
                    label = "Minggu Ini"
                )
            }
            DateFilterPreset.THIS_MONTH -> {
                val ym = YearMonth.from(today)
                DateRange(
                    startMillis = startOfDayMillis(ym.atDay(1), zoneId),
                    endMillis = endOfDayMillis(ym.atEndOfMonth(), zoneId),
                    label = "Bulan Ini"
                )
            }
            DateFilterPreset.THIS_YEAR -> {
                val startOfYear = LocalDate.of(today.year, 1, 1)
                val endOfYear = LocalDate.of(today.year, 12, 31)
                DateRange(
                    startMillis = startOfDayMillis(startOfYear, zoneId),
                    endMillis = endOfDayMillis(endOfYear, zoneId),
                    label = "Tahun Ini"
                )
            }
            DateFilterPreset.CUSTOM -> {
                val start = customStartMillis ?: startOfDayMillis(today.withDayOfMonth(1), zoneId)
                val end = customEndMillis ?: endOfDayMillis(today, zoneId)
                val safeStart = minOf(start, end)
                val safeEnd = maxOf(start, end)
                DateRange(
                    startMillis = safeStart,
                    endMillis = safeEnd,
                    label = "${formatDate(safeStart)} - ${formatDate(safeEnd)}"
                )
            }
        }
    }

    fun startOfDayMillis(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun endOfDayMillis(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return date.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun toLocalDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate {
        return Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
    }

    fun formatDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return toLocalDate(millis, zoneId).format(dateFormatter)
    }

    fun formatCsvDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return toLocalDate(millis, zoneId).format(csvDateFormatter)
    }

    fun parseCsvDateMillis(dateStr: String, zoneId: ZoneId = ZoneId.systemDefault()): Long? {
        return runCatching {
            val date = LocalDate.parse(dateStr.trim(), csvDateFormatter)
            startOfDayMillis(date, zoneId)
        }.getOrNull()
    }

    fun currentMonthYear(zoneId: ZoneId = ZoneId.systemDefault()): String {
        return YearMonth.now(zoneId).format(monthYearFormatter)
    }

    fun monthYearFromMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = toLocalDate(millis, zoneId)
        return YearMonth.from(date).format(monthYearFormatter)
    }

    fun formatMonthTitle(yearMonth: YearMonth): String {
        return yearMonth.format(monthTitleFormatter)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(indoLocale) else it.toString() }
    }

    fun monthRange(yearMonth: YearMonth, zoneId: ZoneId = ZoneId.systemDefault()): DateRange {
        return DateRange(
            startMillis = startOfDayMillis(yearMonth.atDay(1), zoneId),
            endMillis = endOfDayMillis(yearMonth.atEndOfMonth(), zoneId),
            label = formatMonthTitle(yearMonth)
        )
    }

    fun currentTimeString(zoneId: ZoneId = ZoneId.systemDefault()): String {
        return LocalTime.now(zoneId).format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
    }
}
