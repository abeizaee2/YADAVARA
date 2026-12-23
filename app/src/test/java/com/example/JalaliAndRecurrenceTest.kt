package com.example

import com.example.data.local.RecurrenceType
import com.example.util.EndOfDayHelper
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.RecurrenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class JalaliAndRecurrenceTest {

    @Test
    fun jalaliConversions_areAccurateAndRoundTrip() {
        val nowruz1405 = JalaliCalendar.civilToEpochDay(2026, 3, 21)
        assertEquals(JalaliDate(1405, 1, 1), JalaliCalendar.fromEpochDay(nowruz1405))

        val azar7 = JalaliCalendar.civilToEpochDay(2026, 11, 28)
        assertEquals(JalaliDate(1405, 9, 7), JalaliCalendar.fromEpochDay(azar7))
        // 2026-11-28 is Saturday -> Persian day of week 0
        assertEquals(0, JalaliCalendar.dayOfWeekPersian(azar7))

        // Leap year 1403 vs non-leap 1404
        assertTrue(JalaliCalendar.isJalaliLeapYear(1403))
        assertFalse(JalaliCalendar.isJalaliLeapYear(1404))
        assertEquals(30, JalaliCalendar.daysInJalaliMonth(1403, 12))
        assertEquals(29, JalaliCalendar.daysInJalaliMonth(1404, 12))

        // Round trip 1500 consecutive days
        val start = JalaliCalendar.civilToEpochDay(2023, 1, 1)
        for (offset in 0 until 1500) {
            val day = start + offset
            val j = JalaliCalendar.fromEpochDay(day)
            assertEquals(day, j.toEpochDay())
        }
    }

    @Test
    fun recurrenceEngine_handlesMonthlyClampingAndEndDate() {
        // 31 Shahrivar 1404 -> next month (Mehr) has 30 days -> should clamp to 30 Mehr 1404
        val shahrivar31 = JalaliCalendar.jalaliToEpochDay(1404, 6, 31)
        val nextMehr = RecurrenceEngine.computeNextOccurrenceDateEpochDay(
            fromDateEpochDay = shahrivar31,
            type = RecurrenceType.MONTHLY,
            jalaliDayOfMonth = 31,
            endDateEpochDay = null
        )
        assertEquals(JalaliCalendar.jalaliToEpochDay(1404, 7, 30), nextMehr)

        // End date stops recurrence
        val endLimit = JalaliCalendar.jalaliToEpochDay(1404, 7, 15)
        val blocked = RecurrenceEngine.computeNextOccurrenceDateEpochDay(
            fromDateEpochDay = shahrivar31,
            type = RecurrenceType.MONTHLY,
            jalaliDayOfMonth = 31,
            endDateEpochDay = endLimit
        )
        assertNull(blocked)
    }

    @Test
    fun recurrenceEngine_handlesSpecificWeekdays() {
        // Saturday (dow = 0) -> mask for Monday (dow = 2) and Thursday (dow = 5)
        val sat = JalaliCalendar.civilToEpochDay(2026, 11, 28) // Saturday
        val mask = (1 shl 2) or (1 shl 5)
        val next = RecurrenceEngine.computeNextOccurrenceDateEpochDay(
            fromDateEpochDay = sat,
            type = RecurrenceType.SPECIFIC_WEEKDAYS,
            weekdaysMask = mask
        )
        assertEquals(sat + 2L, next) // Monday
    }

    @Test
    fun endOfDayHelper_evaluatesMidnightEveningAndLateNight() {
        val tz = TimeZone.getTimeZone("UTC")
        val day = JalaliCalendar.civilToEpochDay(2026, 11, 28)

        // Evening EOD at 22:00 (1320 mins)
        val at2100 = JalaliCalendar.epochDayToMillis(day, 21 * 60, tz)
        val statusBefore = EndOfDayHelper.evaluate(at2100, 22 * 60, tz)
        assertEquals(day, statusBefore.activeDayEpochDay)
        assertEquals(day - 1L, statusBefore.reviewCutoffEpochDay)

        val at2230 = JalaliCalendar.epochDayToMillis(day, 22 * 60 + 30, tz)
        val statusAfter = EndOfDayHelper.evaluate(at2230, 22 * 60, tz)
        assertEquals(day, statusAfter.activeDayEpochDay)
        assertEquals(day, statusAfter.reviewCutoffEpochDay)

        // Late-night EOD at 02:00 (120 mins)
        val at0130 = JalaliCalendar.epochDayToMillis(day, 90, tz)
        val statusLateNight = EndOfDayHelper.evaluate(at0130, 120, tz)
        assertEquals(day - 1L, statusLateNight.activeDayEpochDay)
        assertEquals(day - 2L, statusLateNight.reviewCutoffEpochDay)
    }
}
