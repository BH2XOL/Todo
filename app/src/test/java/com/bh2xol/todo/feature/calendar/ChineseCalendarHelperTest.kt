package com.bh2xol.todo.feature.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class ChineseCalendarHelperTest {

    @Test
    fun `spring festival 2026 maps to lunar new year day 1`() {
        val info = ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 2, 17))
        assertEquals(1, info.lunarMonth)
        assertEquals(1, info.lunarDay)
        assertEquals("春节", info.festival)
        assertEquals(HolidayBadge.NONE, info.holidayBadge)
    }

    @Test
    fun `holiday overrides inject statutory rest and makeup workday badges`() {
        val overrides = mapOf(
            LocalDate.of(2026, 2, 17) to HolidayBadge.REST,
            LocalDate.of(2026, 2, 14) to HolidayBadge.WORK,
        )
        assertEquals(
            HolidayBadge.REST,
            ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 2, 17), overrides).holidayBadge,
        )
        assertEquals(
            HolidayBadge.WORK,
            ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 2, 14), overrides).holidayBadge,
        )
    }

    @Test
    fun `qingming 2025 and 2026 resolve solar term and festival algorithmically`() {
        val info2026 = ChineseCalendarHelper.getDayInfo(LocalDate.of(2026, 4, 5))
        assertEquals("清明", info2026.solarTerm)
        assertEquals("清明", info2026.festival)
        assertEquals("清明", info2026.shortLabel)
        assertEquals("清明", ChineseCalendarHelper.getDayInfo(LocalDate.of(2025, 4, 4)).solarTerm)
    }

    @Test
    fun `national day and lunar festivals resolve without hardcoded year tables`() {
        val oct1 = ChineseCalendarHelper.getDayInfo(LocalDate.of(2028, 10, 1))
        assertEquals("国庆节", oct1.festival)
        assertNotNull(oct1.lunarDayName)

        // 2027 Spring Festival (Feb 6, 2027) and Eve (Feb 5, 2027)
        assertEquals("春节", ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 2, 6)).festival)
        assertEquals("除夕", ChineseCalendarHelper.getDayInfo(LocalDate.of(2027, 2, 5)).festival)
    }
}
