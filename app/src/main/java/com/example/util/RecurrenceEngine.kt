package com.example.util

import com.example.data.local.RecurrenceRuleEntity
import com.example.data.local.RecurrenceType

object RecurrenceEngine {

    /**
     * Computes the next valid occurrence epochDay strictly after [fromDateEpochDay],
     * respecting optional [endDateEpochDay]. Returns null if no further occurrence exists.
     */
    fun computeNextOccurrenceDateEpochDay(
        fromDateEpochDay: Long,
        type: RecurrenceType,
        intervalDays: Int = 1,
        weekdaysMask: Int = 0,
        jalaliDayOfMonth: Int = 1,
        endDateEpochDay: Long? = null
    ): Long? {
        if (type == RecurrenceType.NONE) return null

        val candidate: Long = when (type) {
            RecurrenceType.NONE -> return null
            RecurrenceType.DAILY -> fromDateEpochDay + 1L
            RecurrenceType.WEEKLY -> fromDateEpochDay + 7L
            RecurrenceType.CUSTOM_INTERVAL -> fromDateEpochDay + intervalDays.coerceAtLeast(1).toLong()
            RecurrenceType.SPECIFIC_WEEKDAYS -> {
                if (weekdaysMask == 0) {
                    fromDateEpochDay + 7L
                } else {
                    var found: Long? = null
                    for (offset in 1..7) {
                        val d = fromDateEpochDay + offset
                        val dow = JalaliCalendar.dayOfWeekPersian(d)
                        if ((weekdaysMask and (1 shl dow)) != 0) {
                            found = d
                            break
                        }
                    }
                    found ?: (fromDateEpochDay + 7L)
                }
            }
            RecurrenceType.MONTHLY -> {
                val j = JalaliCalendar.fromEpochDay(fromDateEpochDay)
                val nextYear = if (j.month == 12) j.year + 1 else j.year
                val nextMonth = if (j.month == 12) 1 else j.month + 1
                val maxDays = JalaliCalendar.daysInJalaliMonth(nextYear, nextMonth)
                val targetDay = jalaliDayOfMonth.coerceIn(1, maxDays)
                JalaliCalendar.jalaliToEpochDay(nextYear, nextMonth, targetDay)
            }
        }

        return if (endDateEpochDay != null && candidate > endDateEpochDay) null else candidate
    }

    /**
     * Adjusts the initial start date if [type] == SPECIFIC_WEEKDAYS and the chosen start date
     * isn't in [weekdaysMask] (picks the first matching day >= startDateEpochDay).
     */
    fun alignInitialOccurrenceDate(
        startDateEpochDay: Long,
        type: RecurrenceType,
        weekdaysMask: Int,
        endDateEpochDay: Long?
    ): Long? {
        val candidate = if (type == RecurrenceType.SPECIFIC_WEEKDAYS && weekdaysMask != 0) {
            var found: Long? = null
            for (offset in 0..6) {
                val d = startDateEpochDay + offset
                val dow = JalaliCalendar.dayOfWeekPersian(d)
                if ((weekdaysMask and (1 shl dow)) != 0) {
                    found = d
                    break
                }
            }
            found ?: startDateEpochDay
        } else {
            startDateEpochDay
        }
        return if (endDateEpochDay != null && candidate > endDateEpochDay) null else candidate
    }

    fun computeNextOccurrenceForRule(
        rule: RecurrenceRuleEntity,
        fromDateEpochDay: Long
    ): Long? {
        if (!rule.isActive) return null
        return computeNextOccurrenceDateEpochDay(
            fromDateEpochDay = fromDateEpochDay,
            type = rule.recurrenceType,
            intervalDays = rule.intervalDays,
            weekdaysMask = rule.weekdaysMask,
            jalaliDayOfMonth = rule.jalaliDayOfMonth,
            endDateEpochDay = rule.endDateEpochDay
        )
    }

    fun describeRecurrence(
        type: RecurrenceType,
        intervalDays: Int = 1,
        weekdaysMask: Int = 0,
        jalaliDayOfMonth: Int = 1,
        endDateEpochDay: Long? = null,
        persianDigits: Boolean = true
    ): String {
        val base = when (type) {
            RecurrenceType.NONE -> "بدون تکرار"
            RecurrenceType.DAILY -> "هر روز"
            RecurrenceType.WEEKLY -> "هر هفته"
            RecurrenceType.MONTHLY -> {
                val d = JalaliCalendar.formatNumber(jalaliDayOfMonth, persianDigits)
                "هر ماه روز $d"
            }
            RecurrenceType.CUSTOM_INTERVAL -> {
                val n = JalaliCalendar.formatNumber(intervalDays.coerceAtLeast(1), persianDigits)
                "هر $n روز یکبار"
            }
            RecurrenceType.SPECIFIC_WEEKDAYS -> {
                val names = (0..6).mapNotNull { dow ->
                    if ((weekdaysMask and (1 shl dow)) != 0) JalaliCalendar.WEEKDAY_NAMES[dow] else null
                }
                if (names.isEmpty()) "روزهای خاص هفته" else names.joinToString("، ")
            }
        }
        return if (endDateEpochDay != null && type != RecurrenceType.NONE) {
            val endStr = JalaliCalendar.fromEpochDay(endDateEpochDay).formatNumeric(persianDigits)
            "$base (تا $endStr)"
        } else {
            base
        }
    }
}
