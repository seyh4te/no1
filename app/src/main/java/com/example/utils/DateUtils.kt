package com.example.utils

import com.example.domain.model.RecurringFrequency
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {

    private val threadFormatters = ThreadLocal.withInitial { HashMap<String, SimpleDateFormat>() }

    private fun formatter(pattern: String, locale: Locale): SimpleDateFormat {
        val map = threadFormatters.get()!!
        val key = "$pattern|${locale.toLanguageTag()}"
        return map.getOrPut(key) { SimpleDateFormat(pattern, locale) }
    }

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun monthKeyFromMillis(millis: Long): String = currentMonthKey(millis)

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val cal = parseMonthKeyToCalendar(monthKey)
        cal.add(Calendar.MONTH, deltaMonths)
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun monthRangeMillis(monthKey: String): Pair<Long, Long> {
        val start = parseMonthKeyToCalendar(monthKey).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun dayRangeMillis(dayMillis: Long): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = dayMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun lastNDaysStartMillis(days: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_MONTH, -(days - 1))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysInMonth(monthKey: String): Int {
        val cal = parseMonthKeyToCalendar(monthKey)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfMonth(millis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    fun formatMonthDisplay(monthKey: String, locale: Locale = Locale.getDefault()): String {
        val cal = parseMonthKeyToCalendar(monthKey)
        return formatter("MMMM yyyy", locale).format(cal.time)
    }

    fun formatShortMonth(monthKey: String, locale: Locale = Locale.getDefault()): String {
        val cal = parseMonthKeyToCalendar(monthKey)
        return formatter("MMM", locale).format(cal.time)
    }

    fun formatDate(millis: Long, locale: Locale = Locale.getDefault()): String {
        return formatter("MMM dd, yyyy", locale).format(Date(millis))
    }

    fun formatDateShort(millis: Long, locale: Locale = Locale.getDefault()): String {
        return formatter("dd MMM", locale).format(Date(millis))
    }

    fun formatExecutionDayKey(millis: Long): String {
        return formatter("yyyyMMdd", Locale.US).format(Date(millis))
    }

    fun formatIsoDate(millis: Long): String {
        return formatter("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    fun startOfDayMillis(millis: Long): Long {
        return dayRangeMillis(millis).first
    }

    data class RecurrencePatternInfo(
        val pattern: String,
        val dayOfWeek: Int?,
        val dayOfMonth: Int?
    )

    fun buildRecurrencePattern(
        frequency: RecurringFrequency,
        intervalDays: Int,
        anchorMillis: Long
    ): RecurrencePatternInfo {
        val cal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
        return when (frequency) {
            RecurringFrequency.DAILY -> RecurrencePatternInfo(
                pattern = "DAILY",
                dayOfWeek = null,
                dayOfMonth = null
            )
            RecurringFrequency.WEEKLY -> {
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                RecurrencePatternInfo(
                    pattern = "WEEKLY:DOW_$dow",
                    dayOfWeek = dow,
                    dayOfMonth = null
                )
            }
            RecurringFrequency.MONTHLY -> {
                val dom = cal.get(Calendar.DAY_OF_MONTH)
                RecurrencePatternInfo(
                    pattern = "MONTHLY:DOM_$dom",
                    dayOfWeek = null,
                    dayOfMonth = dom
                )
            }
            RecurringFrequency.CUSTOM_DAYS -> {
                val days = intervalDays.coerceAtLeast(1)
                RecurrencePatternInfo(
                    pattern = "CUSTOM:${days}D",
                    dayOfWeek = null,
                    dayOfMonth = null
                )
            }
        }
    }

    fun computeNextDueDate(
        currentDueMillis: Long,
        frequency: RecurringFrequency,
        intervalDays: Int,
        dayOfMonth: Int? = null,
        dayOfWeek: Int? = null
    ): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = currentDueMillis }
        when (frequency) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_MONTH, 1)
            RecurringFrequency.WEEKLY -> {
                cal.add(Calendar.DAY_OF_YEAR, 7)
                if (dayOfWeek != null && dayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY) {
                    val diff = (dayOfWeek - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
                    if (diff != 0) {
                        cal.add(Calendar.DAY_OF_YEAR, diff)
                    }
                }
            }
            RecurringFrequency.MONTHLY -> {
                cal.add(Calendar.MONTH, 1)
                if (dayOfMonth != null && dayOfMonth in 1..31) {
                    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    cal.set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceAtMost(maxDay))
                }
            }
            RecurringFrequency.CUSTOM_DAYS -> cal.add(Calendar.DAY_OF_MONTH, intervalDays.coerceAtLeast(1))
        }
        return cal.timeInMillis
    }

    private fun parseMonthKeyToCalendar(monthKey: String): Calendar {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month.coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
}
