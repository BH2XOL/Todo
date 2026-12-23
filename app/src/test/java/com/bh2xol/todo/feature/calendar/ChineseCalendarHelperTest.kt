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
}
