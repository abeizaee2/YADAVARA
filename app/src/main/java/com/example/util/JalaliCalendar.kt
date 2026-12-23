package com.example.util

import java.util.Calendar
import java.util.TimeZone

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toEpochDay(): Long = JalaliCalendar.jalaliToEpochDay(year, month, day)

    fun formatNumeric(persianDigits: Boolean = true): String {
        val raw = "%04d/%02d/%02d".format(year, month, day)
        return if (persianDigits) JalaliCalendar.toPersianDigits(raw) else raw
    }

    fun formatShort(persianDigits: Boolean = true): String {
        val monthName = JalaliCalendar.MONTH_NAMES[month - 1]
        val raw = "$day $monthName"
        return if (persianDigits) JalaliCalendar.toPersianDigits(raw) else raw
    }

    fun formatMedium(persianDigits: Boolean = true): String {
        val monthName = JalaliCalendar.MONTH_NAMES[month - 1]
        val raw = "$day $monthName $year"
        return if (persianDigits) JalaliCalendar.toPersianDigits(raw) else raw
    }

    fun formatFull(persianDigits: Boolean = true): String {
        val weekday = JalaliCalendar.WEEKDAY_NAMES[JalaliCalendar.dayOfWeekPersian(toEpochDay())]
        val monthName = JalaliCalendar.MONTH_NAMES[month - 1]
        val raw = "$weekday، $day $monthName $year"
        return if (persianDigits) JalaliCalendar.toPersianDigits(raw) else raw
    }
}

object JalaliCalendar {

    val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    // 0 = Saturday .. 6 = Friday
    val WEEKDAY_NAMES = listOf(
        "شنبه",
        "یکشنبه",
        "دوشنبه",
        "سه‌شنبه",
        "چهارشنبه",
        "پنجشنبه",
        "جمعه"
    )

    val WEEKDAY_SHORT_NAMES = listOf(
        "ش", "ی", "د", "س", "چ", "پ", "ج"
    )

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(('۰'.code + (ch.code - '0'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNumber(value: Int, persianDigits: Boolean = true): String {
        val s = value.toString()
        return if (persianDigits) toPersianDigits(s) else s
    }

    fun formatTime(minutesOfDay: Int, persianDigits: Boolean = true): String {
        val safe = minutesOfDay.coerceIn(0, 1439)
        val h = safe / 60
        val m = safe % 60
        val raw = "%02d:%02d".format(h, m)
        return if (persianDigits) toPersianDigits(raw) else raw
    }

    fun todayEpochDay(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = nowMillis
        return civilToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentMinutesOfDay(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun epochDayToMillis(
        epochDay: Long,
        minutesOfDay: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val (gy, gm, gd) = epochDayToCivil(epochDay)
        val cal = Calendar.getInstance(timeZone)
        cal.clear()
        cal.set(Calendar.YEAR, gy)
        cal.set(Calendar.MONTH, gm - 1)
        cal.set(Calendar.DAY_OF_MONTH, gd)
        cal.set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
        cal.set(Calendar.MINUTE, minutesOfDay % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun fromMillis(
        millis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): JalaliDate {
        return fromEpochDay(todayEpochDay(millis, timeZone))
    }

    fun fromEpochDay(epochDay: Long): JalaliDate {
        val (gy, gm, gd) = epochDayToCivil(epochDay)
        return gregorianToJalali(gy, gm, gd)
    }

    fun jalaliToEpochDay(jy: Int, jm: Int, jd: Int): Long {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        return civilToEpochDay(gy, gm, gd)
    }

    /**
     * Returns 0 for Saturday (شنبه), 1 for Sunday (یکشنبه), ..., 6 for Friday (جمعه).
     * Unix epoch 1970-01-01 (epochDay = 0) was a Thursday (پنجشنبه = 5).
     */
    fun dayOfWeekPersian(epochDay: Long): Int {
        val mod = ((epochDay + 5L) % 7L + 7L) % 7L
        return mod.toInt()
    }

    fun isJalaliLeapYear(jy: Int): Boolean {
        val start = jalaliToEpochDay(jy, 1, 1)
        val nextStart = jalaliToEpochDay(jy + 1, 1, 1)
        return (nextStart - start) == 366L
    }

    fun daysInJalaliMonth(jy: Int, jm: Int): Int {
        return when {
            jm in 1..6 -> 31
            jm in 7..11 -> 30
            jm == 12 -> if (isJalaliLeapYear(jy)) 30 else 29
            else -> 30
        }
    }

    /**
     * Howard Hinnant civil-from-days / days-from-civil algorithm (exact proleptic Gregorian).
     */
    fun civilToEpochDay(year: Int, month: Int, day: Int): Long {
        val y = year.toLong() - if (month <= 2) 1L else 0L
        val era = (if (y >= 0) y else y - 399L) / 400L
        val yoe = y - era * 400L
        val m = month.toLong()
        val doy = (153L * (m + if (m > 2L) -3L else 9L) + 2L) / 5L + day.toLong() - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }

    fun epochDayToCivil(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = (if (z >= 0L) z else z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + if (mp < 10L) 3L else -9L
        val finalY = y + if (m <= 2L) 1L else 0L
        return Triple(finalY.toInt(), m.toInt(), d.toInt())
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + if (days < 186) (days % 31) else ((days - 186) % 30)
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jyInput: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy = jyInput + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd +
            if (jm < 7) ((jm - 1) * 31) else (((jm - 7) * 30) + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun formatRelativeDateLabel(
        epochDay: Long,
        todayEpochDay: Long,
        persianDigits: Boolean = true
    ): String {
        val jDate = fromEpochDay(epochDay)
        return when (epochDay - todayEpochDay) {
            0L -> "امروز • ${jDate.formatShort(persianDigits)}"
            1L -> "فردا • ${jDate.formatShort(persianDigits)}"
            -1L -> "دیروز • ${jDate.formatShort(persianDigits)}"
            else -> jDate.formatFull(persianDigits)
        }
    }
}
