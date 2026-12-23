package com.bh2xol.todo.feature.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class SystemHolidayProviderTest {

    @Test
    fun `identifies holiday calendars by Chinese and English names`() {
        assertTrue(HolidayEventClassifier.isHolidayCalendar("中国节假日", "local"))
        assertTrue(HolidayEventClassifier.isHolidayCalendar("China Holidays", "holidays@group.v.calendar.google.com"))
        assertFalse(HolidayEventClassifier.isHolidayCalendar("工作日程", "user@example.com"))
    }

    @Test
    fun `classifies rest and makeup workday events accurately without mislabeling personal events`() {
        assertEquals(
            HolidayBadge.REST,
            HolidayEventClassifier.classify("春节放假", isHolidayCalendar = true, isAllDay = true),
        )
        assertEquals(
            HolidayBadge.WORK,
            HolidayEventClassifier.classify("春节调休补班", isHolidayCalendar = true, isAllDay = true),
        )
        assertEquals(
            HolidayBadge.WORK,
            HolidayEventClassifier.classify("上班（班）", isHolidayCalendar = true, isAllDay = true),
        )
        // Personal event in normal calendar is ignored
        assertEquals(
            HolidayBadge.NONE,
            HolidayEventClassifier.classify("春节聚餐", isHolidayCalendar = false, isAllDay = true),
        )
        // Explicit marker in normal calendar is accepted
        assertEquals(
            HolidayBadge.REST,
            HolidayEventClassifier.classify("国庆节（休）", isHolidayCalendar = false, isAllDay = true),
        )
    }

    @Test
    fun `all-day UTC midnight bounds extract exact local dates without off-by-one shift`() {
        val begin = LocalDate.of(2027, 10, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = LocalDate.of(2027, 10, 4).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dates = HolidayEventClassifier.extractDates(
            isAllDay = true,
            beginMs = begin,
            endMs = end,
            zone = ZoneId.of("Asia/Shanghai"),
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 10, 1),
                LocalDate.of(2027, 10, 2),
                LocalDate.of(2027, 10, 3),
            ),
            dates,
        )

        val nonAllDayStart = LocalDateTime.of(2027, 5, 1, 9, 0)
            .atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()
        val nonAllDayEnd = LocalDateTime.of(2027, 5, 1, 18, 0)
            .atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()
        assertEquals(
            listOf(LocalDate.of(2027, 5, 1)),
            HolidayEventClassifier.extractDates(
                isAllDay = false,
                beginMs = nonAllDayStart,
                endMs = nonAllDayEnd,
                zone = ZoneId.of("Asia/Shanghai"),
            ),
        )
    }

    @Test
    fun `parses holiday-cn annual JSON into rest and makeup workday badges`() {
        val sampleJson = """
            {
              "year": 2027,
              "days": [
                { "name": "元旦", "date": "2027-01-01", "isOffDay": true },
                { "name": "春节", "date": "2027-01-31", "isOffDay": false },
                { "name": "春节", "date": "2027-02-06", "isOffDay": true }
              ]
            }
        """.trimIndent()
        val parsed = HolidayEventClassifier.parseHolidayCnJson(sampleJson)
        assertEquals(HolidayBadge.REST, parsed[LocalDate.of(2027, 1, 1)])
        assertEquals(HolidayBadge.WORK, parsed[LocalDate.of(2027, 1, 31)])
        assertEquals(HolidayBadge.REST, parsed[LocalDate.of(2027, 2, 6)])
    }
}
