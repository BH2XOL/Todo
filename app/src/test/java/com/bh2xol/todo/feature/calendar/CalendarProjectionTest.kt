package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class CalendarProjectionTest {

    private val zone = ZoneId.of("UTC")

    private fun millis(y: Int, m: Int, d: Int, hh: Int, mm: Int): Long =
        LocalDateTime.of(y, m, d, hh, mm).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `year view counts unique busy days covered by parent tasks`() {
        val p1 = TodoItem(
            id = "p1",
            folderId = TodoFolder.ID_INBOX,
            title = "项目A",
            startAtMillis = millis(2026, 3, 10, 9, 0),
            endAtMillis = millis(2026, 3, 12, 18, 0),
        )
        val p2 = TodoItem(
            id = "p2",
            folderId = TodoFolder.ID_INBOX,
            title = "项目B",
            startAtMillis = millis(2026, 3, 12, 10, 0),
            endAtMillis = millis(2026, 3, 13, 12, 0),
        )

        val busy = CalendarProjection.busyDatesForYear(2026, listOf(p1, p2), zone)
        // March 10, 11, 12, 13 => 4 unique busy days
        assertEquals(4, busy.size)
        assertTrue(LocalDate.of(2026, 3, 11) in busy)
    }

    @Test
    fun `month view clips continuous parent task spans with distinct colors`() {
        val p1 = TodoItem(
            id = "p1",
            folderId = TodoFolder.ID_INBOX,
            title = "跨月项目",
            colorHex = 0xFF112233,
            startAtMillis = millis(2026, 3, 30, 9, 0),
            endAtMillis = millis(2026, 4, 2, 18, 0),
        )
        val aprilSpans = CalendarProjection.parentSpansForMonth(YearMonth.of(2026, 4), listOf(p1), zone)
        assertEquals(1, aprilSpans.size)
        assertEquals(LocalDate.of(2026, 4, 1), aprilSpans[0].startDate)
        assertEquals(LocalDate.of(2026, 4, 2), aprilSpans[0].endDate)
        assertEquals(0xFF112233, aprilSpans[0].colorHex)
    }

    @Test
    fun `week view inherits parent color, separates distinct children, and connects same cross-day child`() {
        val parent = TodoItem(
            id = "p1",
            folderId = TodoFolder.ID_INBOX,
            title = "做Todo软件",
            colorHex = 0xFF0B57D0,
            startAtMillis = millis(2026, 5, 4, 8, 0),
            endAtMillis = millis(2026, 5, 8, 22, 0),
        )
        val childCrossDay = TodoItem(
            id = "c1",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "UI设计",
            colorHex = 0xFF999999, // should inherit parent's 0xFF0B57D0
            startAtMillis = millis(2026, 5, 4, 9, 0),
            endAtMillis = millis(2026, 5, 5, 11, 30),
        )
        val childShort = TodoItem(
            id = "c2",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "写测试",
            startAtMillis = millis(2026, 5, 5, 14, 0),
            endAtMillis = millis(2026, 5, 5, 15, 0),
        )

        val blocks = CalendarProjection.childBlocksForWeek(
            weekStart = LocalDate.of(2026, 5, 4),
            allItems = listOf(parent, childCrossDay, childShort),
            zone = zone,
        )
        assertEquals(3, blocks.size) // c1 on May 4 + May 5, c2 on May 5
        assertTrue(blocks.all { it.colorHex == 0xFF0B57D0 })

        val c1Day1 = blocks.first { it.childItem.id == "c1" && it.date == LocalDate.of(2026, 5, 4) }
        val c1Day2 = blocks.first { it.childItem.id == "c1" && it.date == LocalDate.of(2026, 5, 5) }
        val c2Day2 = blocks.first { it.childItem.id == "c2" }

        assertTrue(c1Day1.continuesToNextDay)
        assertTrue(c1Day2.continuesFromPrevDay)
        assertFalse(c2Day2.continuesFromPrevDay)
        assertFalse(c2Day2.continuesToNextDay)

        // Check height/minute proportions: c2 is 60 mins vs c1Day2 690 mins
        assertEquals(60, c2Day2.endMinuteOfDay - c2Day2.startMinuteOfDay)
        assertEquals(11 * 60 + 30, c1Day2.endMinuteOfDay - c1Day2.startMinuteOfDay)
    }
}
