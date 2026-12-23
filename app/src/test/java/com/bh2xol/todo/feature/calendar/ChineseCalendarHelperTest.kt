package com.bh2xol.todo.feature.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class ChineseCalendarHelperTest {

    @Test
    fun `spring festival 2026 maps to lunar new year day 1 and rest badge`() {
        val info = ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 2, 17))
        assertEquals(1, info.lunarMonth)
        assertEquals(1, info.lunarDay)
        assertEquals("春节", info.festival)
        assertEquals(HolidayBadge.REST, info.holidayBadge)
    }

    @Test
    fun `statutory makeup workday has work badge`() {
        val info = ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 2, 14))
        assertEquals(HolidayBadge.WORK, info.holidayBadge)
    }

    @Test
    fun `qingming 2026 resolves solar term and festival`() {
        val info = ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 4, 5))
        assertEquals("清明", info.solarTerm)
        assertEquals("清明", info.festival)
        assertEquals("清明", info.shortLabel)
    }

    @Test
    fun `national day 2026 has festival and rest badge`() {
        val info = ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 10, 1))
        assertEquals("国庆节", info.festival)
        assertEquals(HolidayBadge.REST, info.holidayBadge)
        assertNotNull(info.lunarDayName)
    }

    @Test
    fun `2025 spring festival and makeup workday badges match statutory schedule`() {
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2025, 1, 28)).holidayBadge)
        assertEquals(HolidayBadge.WORK, ChineseCalendarHelper.getDayInfo(LocalDate.of(2025, 1, 26)).holidayBadge)
        assertEquals("清明", ChineseCalendarHelper.getDayInfo(LocalDate.of(2025, 4, 4)).solarTerm)
    }

    @Test
    fun `2027 statutory rest days, makeup workdays, and key festivals are configured`() {
        // New Year's Day 2027 (Jan 1-3 rest)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 1, 1)).holidayBadge)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 1, 3)).holidayBadge)
        // Spring Festival 2027 (Feb 5-13 rest, Jan 31 & Feb 14 makeup work)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 2, 5)).holidayBadge)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 2, 13)).holidayBadge)
        assertEquals(HolidayBadge.WORK, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 1, 31)).holidayBadge)
        assertEquals(HolidayBadge.WORK, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 2, 14)).holidayBadge)
        // Qingming 2027
        val qingming = ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 4, 5))
        assertEquals("清明", qingming.solarTerm)
        assertEquals(HolidayBadge.REST, qingming.holidayBadge)
        // Labor Day 2027 (May 1-5 rest, May 8 makeup work)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 5, 1)).holidayBadge)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 5, 5)).holidayBadge)
        assertEquals(HolidayBadge.WORK, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 5, 8)).holidayBadge)
        // Dragon Boat & Mid-Autumn 2027
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 6, 9)).holidayBadge)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 9, 15)).holidayBadge)
        // National Day 2027 (Oct 1-7 rest, Sep 26 & Oct 9 makeup work)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 10, 1)).holidayBadge)
        assertEquals(HolidayBadge.REST, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 10, 7)).holidayBadge)
        assertEquals(HolidayBadge.WORK, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 9, 26)).holidayBadge)
        assertEquals(HolidayBadge.WORK, ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 10, 9)).holidayBadge)
    }
}
