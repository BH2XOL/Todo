package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun `week view assigns side-by-side columns for overlapping blocks and resolves root parent id`() {
        val root = TodoItem(
            id = "root",
            folderId = TodoFolder.ID_INBOX,
            title = "主任务",
            colorHex = 0xFF1E8E3E,
            startAtMillis = millis(2026, 6, 1, 8, 0),
            endAtMillis = millis(2026, 6, 1, 20, 0),
        )
        val childA = TodoItem(
            id = "a",
            folderId = TodoFolder.ID_INBOX,
            parentId = "root",
            title = "任务A",
            startAtMillis = millis(2026, 6, 1, 9, 0),
            endAtMillis = millis(2026, 6, 1, 11, 0),
        )
        val grandChildB = TodoItem(
            id = "b",
            folderId = TodoFolder.ID_INBOX,
            parentId = "a",
            title = "子任务B",
            startAtMillis = millis(2026, 6, 1, 10, 0),
            endAtMillis = millis(2026, 6, 1, 12, 0),
        )
        val childC = TodoItem(
            id = "c",
            folderId = TodoFolder.ID_INBOX,
            parentId = "root",
            title = "任务C",
            startAtMillis = millis(2026, 6, 1, 11, 0),
            endAtMillis = millis(2026, 6, 1, 13, 0),
        )
        val isolated = TodoItem(
            id = "d",
            folderId = TodoFolder.ID_INBOX,
            parentId = "root",
            title = "独立任务D",
            startAtMillis = millis(2026, 6, 1, 15, 0),
            endAtMillis = millis(2026, 6, 1, 16, 0),
        )

        val blocks = CalendarProjection.childBlocksForWeek(
            weekStart = LocalDate.of(2026, 6, 1),
            allItems = listOf(root, childA, grandChildB, childC, isolated),
            zone = zone,
        )
        val byId = blocks.associateBy { it.childItem.id }

        // Grandchild resolves all the way up to top-level root
        assertEquals("root", byId.getValue("b").parentId)
        assertEquals(0xFF1E8E3E, byId.getValue("b").colorHex)

        // A (9-11), B (10-12), C (11-13) share a 2-column cluster: A=col0, B=col1, C=col0
        assertEquals(2, byId.getValue("a").columnCount)
        assertEquals(0, byId.getValue("a").columnIndex)
        assertEquals(2, byId.getValue("b").columnCount)
        assertEquals(1, byId.getValue("b").columnIndex)
        assertEquals(2, byId.getValue("c").columnCount)
        assertEquals(0, byId.getValue("c").columnIndex)

        // D (15-16) does not overlap and takes full width
        assertEquals(1, byId.getValue("d").columnCount)
        assertEquals(0, byId.getValue("d").columnIndex)
    }

    @Test
    fun `abandoned tasks are excluded from year, month, and week projections`() {
        val activeParent = TodoItem(
            id = "p_active",
            folderId = TodoFolder.ID_INBOX,
            title = "有效项目",
            status = TaskStatus.ACTIVE,
            startAtMillis = millis(2026, 7, 6, 9, 0),
            endAtMillis = millis(2026, 7, 6, 12, 0),
        )
        val abandonedParent = TodoItem(
            id = "p_abandoned",
            folderId = TodoFolder.ID_INBOX,
            title = "已放弃项目",
            status = TaskStatus.ABANDONED,
            startAtMillis = millis(2026, 7, 7, 9, 0),
            endAtMillis = millis(2026, 7, 7, 12, 0),
        )
        val abandonedChild = TodoItem(
            id = "c_abandoned",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_active",
            title = "已放弃子项",
            status = TaskStatus.ABANDONED,
            startAtMillis = millis(2026, 7, 6, 10, 0),
            endAtMillis = millis(2026, 7, 6, 11, 0),
        )
        val items = listOf(activeParent, abandonedParent, abandonedChild)

        val busy = CalendarProjection.busyDatesForYear(2026, items, zone)
        assertEquals(setOf(LocalDate.of(2026, 7, 6)), busy)

        val spans = CalendarProjection.parentSpansForMonth(YearMonth.of(2026, 7), items, zone)
        assertEquals(listOf("p_active"), spans.map { it.item.id })

        val blocks = CalendarProjection.childBlocksForWeek(LocalDate.of(2026, 7, 6), items, zone)
        assertEquals(listOf("p_active"), blocks.map { it.childItem.id })
    }

    @Test
    fun `buildDaySchedule returns parent tasks, child time ranges with parent context, and cross-day flags`() {
        val multiDayParent = TodoItem(
            id = "p_multi",
            folderId = TodoFolder.ID_INBOX,
            title = "年度发布会",
            colorHex = 0xFF0B57D0,
            startAtMillis = millis(2026, 8, 10, 9, 0),
            endAtMillis = millis(2026, 8, 12, 18, 0),
        )
        val singleDayParent = TodoItem(
            id = "p_single",
            folderId = TodoFolder.ID_INBOX,
            title = "晨会",
            colorHex = 0xFF1E8E3E,
            startAtMillis = millis(2026, 8, 11, 8, 30),
            endAtMillis = millis(2026, 8, 11, 9, 30),
        )
        val crossDayChild = TodoItem(
            id = "c_cross",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_multi",
            title = "彩排准备",
            colorHex = 0xFF888888,
            startAtMillis = millis(2026, 8, 10, 20, 0),
            endAtMillis = millis(2026, 8, 11, 11, 15),
        )
        val grandChild = TodoItem(
            id = "gc_1",
            folderId = TodoFolder.ID_INBOX,
            parentId = "c_cross",
            title = "调试音频",
            colorHex = 0xFF777777,
            startAtMillis = millis(2026, 8, 11, 14, 0),
            endAtMillis = millis(2026, 8, 11, 15, 30),
        )
        val abandonedChild = TodoItem(
            id = "c_abandoned",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_multi",
            title = "已放弃环节",
            status = TaskStatus.ABANDONED,
            startAtMillis = millis(2026, 8, 11, 16, 0),
            endAtMillis = millis(2026, 8, 11, 17, 0),
        )
        val items = listOf(multiDayParent, singleDayParent, crossDayChild, grandChild, abandonedChild)

        val day11 = CalendarProjection.buildDaySchedule(LocalDate.of(2026, 8, 11), items, zone)
        assertFalse(day11.isEmpty)
        assertEquals(listOf("p_multi", "p_single"), day11.parentEntries.map { it.item.id })
        assertTrue(day11.parentEntries.first { it.item.id == "p_multi" }.isMultiDay)
        assertFalse(day11.parentEntries.first { it.item.id == "p_single" }.isMultiDay)

        assertEquals(listOf("c_cross", "gc_1"), day11.childEntries.map { it.childItem.id })
        val crossEntry = day11.childEntries[0]
        assertTrue(crossEntry.continuesFromPrevDay)
        assertFalse(crossEntry.continuesToNextDay)
        assertEquals(0, crossEntry.startMinuteOfDay)
        assertEquals(11 * 60 + 15, crossEntry.endMinuteOfDay)
        assertEquals("p_multi", crossEntry.parentItem?.id)
        assertEquals(0xFF0B57D0, crossEntry.rootColorHex)

        val grandEntry = day11.childEntries[1]
        assertFalse(grandEntry.continuesFromPrevDay)
        assertFalse(grandEntry.continuesToNextDay)
        assertEquals(14 * 60, grandEntry.startMinuteOfDay)
        assertEquals(15 * 60 + 30, grandEntry.endMinuteOfDay)
        assertEquals("c_cross", grandEntry.parentItem?.id)
        assertEquals(0xFF0B57D0, grandEntry.rootColorHex)

        val emptyDay = CalendarProjection.buildDaySchedule(LocalDate.of(2026, 8, 15), items, zone)
        assertTrue(emptyDay.isEmpty)
        assertTrue(emptyDay.parentEntries.isEmpty())
        assertTrue(emptyDay.childEntries.isEmpty())

        // Verify unscheduled day returns null parentItem cleanly when parent is missing
        val orphanChild = TodoItem(
            id = "orphan",
            folderId = TodoFolder.ID_INBOX,
            parentId = "missing_parent",
            title = "独立子任务",
            colorHex = 0xFF6750A4,
            startAtMillis = millis(2026, 8, 20, 10, 0),
        )
        val day20 = CalendarProjection.buildDaySchedule(LocalDate.of(2026, 8, 20), listOf(orphanChild), zone)
        assertEquals(1, day20.childEntries.size)
        assertNull(day20.childEntries[0].parentItem)
        assertEquals(10 * 60, day20.childEntries[0].startMinuteOfDay)
        assertEquals(10 * 60, day20.childEntries[0].endMinuteOfDay)
    }
}
