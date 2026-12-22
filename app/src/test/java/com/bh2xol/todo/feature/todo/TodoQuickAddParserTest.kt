package com.bh2xol.todo.feature.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TodoQuickAddParserTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    // Wednesday 2026-04-08 10:00 UTC
    private val now: LocalDateTime = LocalDateTime.of(2026, 4, 8, 10, 0)

    private fun millis(y: Int, m: Int, d: Int, hh: Int, mm: Int): Long =
        LocalDateTime.of(y, m, d, hh, mm).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `parses chinese relative date time and tag with empty-title fallback`() {
        val parsed = TodoQuickAddParser.parse("明天 15:00 #工作", now = now, zoneId = zone)

        assertEquals("明天 15:00 #工作", parsed.title)
        assertEquals(millis(2026, 4, 9, 15, 0), parsed.startAtMillis)
        assertNull(parsed.endAtMillis)
        assertEquals(listOf("工作"), parsed.tags)
        assertTrue(parsed.hasTime)
    }

    @Test
    fun `extracts title date time and deduplicates multiple tags`() {
        val parsed = TodoQuickAddParser.parse(
            "明天 15:00 写周报 #工作 #紧急 #工作",
            now = now,
            zoneId = zone,
        )

        assertEquals("写周报", parsed.title)
        assertEquals(millis(2026, 4, 9, 15, 0), parsed.startAtMillis)
        assertNull(parsed.endAtMillis)
        assertEquals(listOf("工作", "紧急"), parsed.tags)
        assertTrue(parsed.hasTime)
    }

    @Test
    fun `parses date-only relative expressions using full-day bounds`() {
        val todayParsed = TodoQuickAddParser.parse("今天 提交报销", now = now, zoneId = zone)
        assertEquals("提交报销", todayParsed.title)
        assertEquals(millis(2026, 4, 8, 0, 0), todayParsed.startAtMillis)
        assertEquals(millis(2026, 4, 8, 23, 59), todayParsed.endAtMillis)
        assertFalse(todayParsed.hasTime)

        val dayAfterTomorrow = TodoQuickAddParser.parse("后天 体检", now = now, zoneId = zone)
        assertEquals("体检", dayAfterTomorrow.title)
        assertEquals(millis(2026, 4, 10, 0, 0), dayAfterTomorrow.startAtMillis)
        assertEquals(millis(2026, 4, 10, 23, 59), dayAfterTomorrow.endAtMillis)

        val threeDaysLater = TodoQuickAddParser.parse("大后天 出差", now = now, zoneId = zone)
        assertEquals("出差", threeDaysLater.title)
        assertEquals(millis(2026, 4, 11, 0, 0), threeDaysLater.startAtMillis)
        assertEquals(millis(2026, 4, 11, 23, 59), threeDaysLater.endAtMillis)
    }

    @Test
    fun `parses english relative dates case-insensitively`() {
        val todayEn = TodoQuickAddParser.parse("Today review PR #dev", now = now, zoneId = zone)
        assertEquals("review PR", todayEn.title)
        assertEquals(millis(2026, 4, 8, 0, 0), todayEn.startAtMillis)
        assertEquals(millis(2026, 4, 8, 23, 59), todayEn.endAtMillis)
        assertEquals(listOf("dev"), todayEn.tags)

        val tomorrowEn = TodoQuickAddParser.parse("TOMORROW 9:30 standup", now = now, zoneId = zone)
        assertEquals("standup", tomorrowEn.title)
        assertEquals(millis(2026, 4, 9, 9, 30), tomorrowEn.startAtMillis)
        assertNull(tomorrowEn.endAtMillis)
        assertTrue(tomorrowEn.hasTime)
    }

    @Test
    fun `parses chinese weekdays and next-week expressions`() {
        // now is Wednesday 2026-04-08 -> this Monday is 2026-04-06, next Monday is 2026-04-13
        val nextMon = TodoQuickAddParser.parse("下周一 晨会", now = now, zoneId = zone)
        assertEquals("晨会", nextMon.title)
        assertEquals(millis(2026, 4, 13, 0, 0), nextMon.startAtMillis)

        val nextSun = TodoQuickAddParser.parse("下周日 家庭聚餐", now = now, zoneId = zone)
        assertEquals("家庭聚餐", nextSun.title)
        assertEquals(millis(2026, 4, 19, 0, 0), nextSun.startAtMillis)

        val thisFri = TodoQuickAddParser.parse("周五 发版", now = now, zoneId = zone)
        assertEquals("发版", thisFri.title)
        assertEquals(millis(2026, 4, 10, 0, 0), thisFri.startAtMillis)
    }

    @Test
    fun `parses iso date and chinese month-day and slash month-day`() {
        val iso = TodoQuickAddParser.parse("2026-05-01 劳动节旅行 #旅行", now = now, zoneId = zone)
        assertEquals("劳动节旅行", iso.title)
        assertEquals(millis(2026, 5, 1, 0, 0), iso.startAtMillis)
        assertEquals(millis(2026, 5, 1, 23, 59), iso.endAtMillis)
        assertEquals(listOf("旅行"), iso.tags)

        val cnDate = TodoQuickAddParser.parse("5月20日 买礼物", now = now, zoneId = zone)
        assertEquals("买礼物", cnDate.title)
        assertEquals(millis(2026, 5, 20, 0, 0), cnDate.startAtMillis)
        assertEquals(millis(2026, 5, 20, 23, 59), cnDate.endAtMillis)

        val slashDate = TodoQuickAddParser.parse("12/25 圣诞派对", now = now, zoneId = zone)
        assertEquals("圣诞派对", slashDate.title)
        assertEquals(millis(2026, 12, 25, 0, 0), slashDate.startAtMillis)

        // Past month/day wraps cleanly to next year
        val rollover = TodoQuickAddParser.parse("1月5日 年度体检", now = now, zoneId = zone)
        assertEquals("年度体检", rollover.title)
        assertEquals(millis(2027, 1, 5, 0, 0), rollover.startAtMillis)
    }

    @Test
    fun `parses time-only and chinese period time expressions`() {
        val timeOnly = TodoQuickAddParser.parse("9:30 团队同步", now = now, zoneId = zone)
        assertEquals("团队同步", timeOnly.title)
        assertEquals(millis(2026, 4, 8, 9, 30), timeOnly.startAtMillis)
        assertNull(timeOnly.endAtMillis)
        assertTrue(timeOnly.hasTime)

        val morning = TodoQuickAddParser.parse("明天 上午9点 面试", now = now, zoneId = zone)
        assertEquals("面试", morning.title)
        assertEquals(millis(2026, 4, 9, 9, 0), morning.startAtMillis)

        val afternoonHalf = TodoQuickAddParser.parse("明天 下午3点半 茶歇", now = now, zoneId = zone)
        assertEquals("茶歇", afternoonHalf.title)
        assertEquals(millis(2026, 4, 9, 15, 30), afternoonHalf.startAtMillis)

        val evening = TodoQuickAddParser.parse("晚上8点 跑步 #运动", now = now, zoneId = zone)
        assertEquals("跑步", evening.title)
        assertEquals(millis(2026, 4, 8, 20, 0), evening.startAtMillis)
        assertEquals(listOf("运动"), evening.tags)

        val eveningExact = TodoQuickAddParser.parse("明天 晚上8点15分 电话", now = now, zoneId = zone)
        assertEquals("电话", eveningExact.title)
        assertEquals(millis(2026, 4, 9, 20, 15), eveningExact.startAtMillis)
    }

    @Test
    fun `avoids false positives on chinese phrases and handles blank or tag-only inputs`() {
        val phrase = TodoQuickAddParser.parse("有一点累 明天 3点 20个苹果", now = now, zoneId = zone)
        assertEquals("有一点累 20个苹果", phrase.title)
        assertEquals(millis(2026, 4, 9, 3, 0), phrase.startAtMillis)

        val tagOnly = TodoQuickAddParser.parse("#生活", now = now, zoneId = zone)
        assertEquals("#生活", tagOnly.title)
        assertNull(tagOnly.startAtMillis)
        assertEquals(listOf("生活"), tagOnly.tags)

        val blank = TodoQuickAddParser.parse("   ", now = now, zoneId = zone)
        assertEquals("", blank.title)
        assertNull(blank.startAtMillis)
        assertNull(blank.endAtMillis)
        assertTrue(blank.tags.isEmpty())

        val invalidDate = TodoQuickAddParser.parse("2026-02-30 检查", now = now, zoneId = zone)
        assertEquals("2026-02-30 检查", invalidDate.title)
        assertNull(invalidDate.startAtMillis)
    }

    @Test
    fun `tonight expression defaults evening hour when meridiem omitted`() {
        val tonight = TodoQuickAddParser.parse("今晚 8点 看电影", now = now, zoneId = zone)
        assertEquals("看电影", tonight.title)
        assertNotNull(tonight.startAtMillis)
        val parsedDate = java.time.Instant.ofEpochMilli(tonight.startAtMillis!!).atZone(zone).toLocalDate()
        assertEquals(LocalDate.of(2026, 4, 8), parsedDate)
        assertEquals(millis(2026, 4, 8, 20, 0), tonight.startAtMillis)
    }
}
