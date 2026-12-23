package com.bh2xol.todo.feature.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class HolidayBadge {
    NONE,
    REST, // 休
    WORK, // 班
}

data class ChineseDayInfo(
    val lunarMonth: Int,
    val lunarDay: Int,
    val isLeapMonth: Boolean,
    val lunarMonthName: String,
    val lunarDayName: String,
    val solarTerm: String? = null,
    val festival: String? = null,
    val holidayBadge: HolidayBadge = HolidayBadge.NONE,
) {
    /**
     * Concise display label shown under the Gregorian day number in Month view.
     * Priority: festival > solarTerm > 初一 shows month name > lunar day name.
     */
    val shortLabel: String
        get() = when {
            !festival.isNullOrBlank() -> festival
            !solarTerm.isNullOrBlank() -> solarTerm
            lunarDay == 1 -> lunarMonthName
            else -> lunarDayName
        }

    val isSpecialLabel: Boolean
        get() = !festival.isNullOrBlank() || !solarTerm.isNullOrBlank()
}

/**
 * Pure-Kotlin Chinese lunar calendar (1900–2100), 24 solar terms,
 * traditional/public festivals, and China statutory holiday badges (休 / 班).
 */
object ChineseCalendarHelper {

    private val BASE_DATE: LocalDate = LocalDate.of(1900, 1, 31)

    // Bitmask table for lunar years 1900..2100 (standard compact encoding)
    // Bits 0..3: leap month (0 = none)
    // Bits 4..15: months 1..12 length (1 = 30 days, 0 = 29 days)
    // Bit 16: leap month length (1 = 30 days, 0 = 29 days)
    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0,
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
        0x0d520,
    )

    private val LUNAR_MONTH_NAMES = arrayOf(
        "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月",
    )

    private val LUNAR_DAY_NAMES = arrayOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十",
    )

    private val SOLAR_TERMS = arrayOf(
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分",
        "清明", "谷雨", "立夏", "小满", "芒种", "夏至",
        "小暑", "大暑", "立秋", "处暑", "白露", "秋分",
        "寒露", "霜降", "立冬", "小雪", "大雪", "冬至",
    )

    // 21st century (2000–2099) C-constants for ShouXing solar term approximation
    private val TERM_C_21 = doubleArrayOf(
        5.4055, 20.12, 3.87, 18.73, 5.63, 20.646,
        4.81, 20.1, 5.52, 21.04, 5.678, 21.37,
        7.108, 22.83, 7.5, 23.13, 7.646, 23.042,
        8.318, 23.438, 7.438, 22.36, 7.18, 21.94,
    )

    private val TERM_C_20 = doubleArrayOf(
        6.11, 20.84, 4.6295, 19.4599, 6.3826, 21.4155,
        5.59, 20.888, 6.318, 21.86, 6.5, 22.2,
        7.928, 23.65, 8.35, 23.95, 8.44, 23.822,
        9.098, 24.218, 8.218, 23.08, 7.9, 22.6,
    )

    // Official China statutory rest days & makeup workdays for 2025–2027
    private val STATUTORY_REST_DAYS: Set<LocalDate> = buildSet {
        // 2025
        add(LocalDate.of(2025, 1, 1))
        for (d in 28..31) add(LocalDate.of(2025, 1, d))
        for (d in 1..4) add(LocalDate.of(2025, 2, d))
        for (d in 4..6) add(LocalDate.of(2025, 4, d))
        for (d in 1..5) add(LocalDate.of(2025, 5, d))
        add(LocalDate.of(2025, 5, 31))
        for (d in 1..2) add(LocalDate.of(2025, 6, d))
        for (d in 1..8) add(LocalDate.of(2025, 10, d))
        // 2026
        for (d in 1..3) add(LocalDate.of(2026, 1, d))
        for (d in 15..23) add(LocalDate.of(2026, 2, d))
        for (d in 4..6) add(LocalDate.of(2026, 4, d))
        for (d in 1..5) add(LocalDate.of(2026, 5, d))
        for (d in 19..21) add(LocalDate.of(2026, 6, d))
        for (d in 25..27) add(LocalDate.of(2026, 9, d))
        for (d in 1..7) add(LocalDate.of(2026, 10, d))
        // 2027
        for (d in 1..3) add(LocalDate.of(2027, 1, d))   // 元旦
        for (d in 5..13) add(LocalDate.of(2027, 2, d))  // 春节（含除夕）
        for (d in 3..5) add(LocalDate.of(2027, 4, d))   // 清明
        for (d in 1..5) add(LocalDate.of(2027, 5, d))   // 劳动节
        add(LocalDate.of(2027, 6, 9))                   // 端午
        add(LocalDate.of(2027, 9, 15))                  // 中秋
        for (d in 1..7) add(LocalDate.of(2027, 10, d))  // 国庆
    }

    private val STATUTORY_WORK_DAYS: Set<LocalDate> = setOf(
        // 2025
        LocalDate.of(2025, 1, 26),
        LocalDate.of(2025, 2, 8),
        LocalDate.of(2025, 4, 27),
        LocalDate.of(2025, 9, 28),
        LocalDate.of(2025, 10, 11),
        // 2026
        LocalDate.of(2026, 1, 4),
        LocalDate.of(2026, 2, 14),
        LocalDate.of(2026, 2, 28),
        LocalDate.of(2026, 5, 9),
        LocalDate.of(2026, 9, 20),
        LocalDate.of(2026, 10, 10),
        // 2027
        LocalDate.of(2027, 1, 31), // 春节调休
        LocalDate.of(2027, 2, 14), // 春节调休
        LocalDate.of(2027, 5, 8),  // 劳动节调休
        LocalDate.of(2027, 9, 26), // 国庆调休
        LocalDate.of(2027, 10, 9), // 国庆调休
    )

    private val SOLAR_FESTIVALS: Map<Pair<Int, Int>, String> = mapOf(
        (1 to 1) to "元旦",
        (2 to 14) to "情人节",
        (3 to 8) to "妇女节",
        (5 to 1) to "劳动节",
        (6 to 1) to "儿童节",
        (10 to 1) to "国庆节",
        (12 to 25) to "圣诞节",
    )

    private val LUNAR_FESTIVALS: Map<Pair<Int, Int>, String> = mapOf(
        (1 to 1) to "春节",
        (1 to 15) to "元宵",
        (5 to 5) to "端午",
        (7 to 7) to "七夕",
        (8 to 15) to "中秋",
        (9 to 9) to "重阳",
        (12 to 8) to "腊八",
    )

    fun getDayInfo(date: LocalDate): ChineseDayInfo {
        val (lYear, lMonth, lDay, isLeap) = solarToLunar(date)
        val monthPrefix = if (isLeap) "闰" else ""
        val monthName = monthPrefix + LUNAR_MONTH_NAMES[(lMonth - 1).coerceIn(0, 11)]
        val dayName = LUNAR_DAY_NAMES[(lDay - 1).coerceIn(0, 29)]
        val term = solarTermOf(date)

        val lunarFest = if (!isLeap) {
            LUNAR_FESTIVALS[lMonth to lDay]
                ?: if (lMonth == 12 && lDay == lunarMonthDays(lYear, 12)) "除夕" else null
        } else {
            null
        }
        val solarFest = SOLAR_FESTIVALS[date.monthValue to date.dayOfMonth]
        val festival = lunarFest ?: solarFest ?: if (term == "清明") "清明" else null

        val badge = when {
            date in STATUTORY_REST_DAYS -> HolidayBadge.REST
            date in STATUTORY_WORK_DAYS -> HolidayBadge.WORK
            else -> HolidayBadge.NONE
        }

        return ChineseDayInfo(
            lunarMonth = lMonth,
            lunarDay = lDay,
            isLeapMonth = isLeap,
            lunarMonthName = monthName,
            lunarDayName = dayName,
            solarTerm = term,
            festival = festival,
            holidayBadge = badge,
        )
    }

    private fun solarTermOf(date: LocalDate): String? {
        val year = date.year
        if (year !in 1901..2099) return null
        val y = year % 100
        val table = if (year >= 2000) TERM_C_21 else TERM_C_20
        val m = date.monthValue
        val idx1 = (m - 1) * 2
        val idx2 = idx1 + 1
        val d = 0.2422
        val day1 = (y * d + table[idx1]).toInt() - (y - 1) / 4
        val day2 = (y * d + table[idx2]).toInt() - (y - 1) / 4
        return when (date.dayOfMonth) {
            day1 -> SOLAR_TERMS[idx1]
            day2 -> SOLAR_TERMS[idx2]
            else -> null
        }
    }

    private fun solarToLunar(date: LocalDate): LunarDate {
        if (date.year !in 1900..2100) {
            return LunarDate(date.year, date.monthValue, date.dayOfMonth, false)
        }
        var offset = ChronoUnit.DAYS.between(BASE_DATE, date).toInt()
        if (offset < 0) return LunarDate(1900, 1, 1, false)

        var year = 1900
        while (year <= 2100 && offset >= lunarYearDays(year)) {
            offset -= lunarYearDays(year)
            year++
        }

        val leap = leapMonth(year)
        var isLeap = false
        var month = 1
        while (month <= 12) {
            val daysInMonth: Int
            if (leap > 0 && month == leap + 1 && !isLeap) {
                --month
                isLeap = true
                daysInMonth = leapMonthDays(year)
            } else {
                daysInMonth = lunarMonthDays(year, month)
            }

            if (offset < daysInMonth) {
                return LunarDate(year, month, offset + 1, isLeap)
            }
            offset -= daysInMonth

            if (isLeap && month == leap) {
                isLeap = false
            }
            month++
        }
        return LunarDate(year, 12, (offset + 1).coerceIn(1, 30), false)
    }

    private fun lunarYearDays(year: Int): Int {
        var sum = 348
        var bit = 0x8000
        val info = LUNAR_INFO[year - 1900]
        while (bit > 0x8) {
            if ((info and bit) != 0) sum += 1
            bit = bit shr 1
        }
        return sum + leapMonthDays(year)
    }

    private fun leapMonth(year: Int): Int = LUNAR_INFO[year - 1900] and 0xF

    private fun leapMonthDays(year: Int): Int =
        if (leapMonth(year) != 0) {
            if ((LUNAR_INFO[year - 1900] and 0x10000) != 0) 30 else 29
        } else {
            0
        }

    private fun lunarMonthDays(year: Int, month: Int): Int =
        if ((LUNAR_INFO[year - 1900] and (0x10000 shr month)) != 0) 30 else 29

    private data class LunarDate(
        val year: Int,
        val month: Int,
        val day: Int,
        val isLeap: Boolean,
    )
}
