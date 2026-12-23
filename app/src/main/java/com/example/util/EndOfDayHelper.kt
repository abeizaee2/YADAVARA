package com.example.util

import java.util.TimeZone

data class EndOfDayStatus(
    val activeDayEpochDay: Long,
    val reviewCutoffEpochDay: Long,
    val currentCycleEpochDay: Long,
    val nextEodTriggerMillis: Long
)

object EndOfDayHelper {

    /**
     * Computes logical active day and the latest scheduled date eligible for End-of-Day review.
     *
     * Rules:
     * - endOfDayMinutes == 0 (00:00): standard midnight rollover. Active day = calendar today;
     *   unfinished tasks on dates <= calendar today - 1 are pending EOD review.
     * - endOfDayMinutes in 1..359 (00:01..05:59, late-night mode): before cutoff, active day is still
     *   yesterday; after cutoff, active day advances to calendar today and yesterday becomes reviewable.
     * - endOfDayMinutes in 360..1439 (06:00..23:59, evening cutoff): active day is calendar today;
     *   once clock reaches endOfDayMinutes, today's unfinished tasks also enter EOD review.
     */
    fun evaluate(
        nowMillis: Long = System.currentTimeMillis(),
        endOfDayMinutes: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): EndOfDayStatus {
        val safeEod = endOfDayMinutes.coerceIn(0, 1439)
        val calToday = JalaliCalendar.todayEpochDay(nowMillis, timeZone)
        val calMin = JalaliCalendar.currentMinutesOfDay(nowMillis, timeZone)

        val activeDay: Long
        val reviewCutoff: Long
        val nextEodDay: Long

        when {
            safeEod == 0 -> {
                activeDay = calToday
                reviewCutoff = calToday - 1L
                nextEodDay = calToday + 1L
            }
            safeEod < 360 -> {
                if (calMin < safeEod) {
                    activeDay = calToday - 1L
                    reviewCutoff = calToday - 2L
                    nextEodDay = calToday
                } else {
                    activeDay = calToday
                    reviewCutoff = calToday - 1L
                    nextEodDay = calToday + 1L
                }
            }
            else -> {
                activeDay = calToday
                if (calMin >= safeEod) {
                    reviewCutoff = calToday
                    nextEodDay = calToday + 1L
                } else {
                    reviewCutoff = calToday - 1L
                    nextEodDay = calToday
                }
            }
        }

        val nextTriggerMillis = JalaliCalendar.epochDayToMillis(nextEodDay, safeEod, timeZone)
        return EndOfDayStatus(
            activeDayEpochDay = activeDay,
            reviewCutoffEpochDay = reviewCutoff,
            currentCycleEpochDay = reviewCutoff,
            nextEodTriggerMillis = nextTriggerMillis
        )
    }
}
