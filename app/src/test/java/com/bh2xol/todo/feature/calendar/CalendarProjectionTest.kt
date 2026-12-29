package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.RepeatRule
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

    @Test
    fun `weekSchedule splits cross-day tasks into continuous top strip and single-day tasks into 24h grid`() {
        val parent = TodoItem(
            id = "p1",
            folderId = TodoFolder.ID_INBOX,
            title = "年度版本发布",
            colorHex = 0xFF0B57D0,
            startAtMillis = millis(2026, 9, 7, 9, 0),
            endAtMillis = millis(2026, 9, 11, 18, 0),
        )
        val crossWeekChild = TodoItem(
            id = "c_cross",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "灰度测试",
            colorHex = 0xFF999999,
            startAtMillis = millis(2026, 9, 5, 10, 0),
            endAtMillis = millis(2026, 9, 15, 18, 0),
        )
        val singleDayChild = TodoItem(
            id = "c_single",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "上线评审会",
            startAtMillis = millis(2026, 9, 9, 14, 0),
            endAtMillis = millis(2026, 9, 9, 15, 30),
        )
        val standalone = TodoItem(
            id = "s_solo",
            folderId = TodoFolder.ID_INBOX,
            title = "独立单日事项",
            colorHex = 0xFF1E8E3E,
            startAtMillis = millis(2026, 9, 9, 14, 30),
            endAtMillis = millis(2026, 9, 9, 16, 0),
        )

        val weekStart = LocalDate.of(2026, 9, 7)
        val schedule = CalendarProjection.buildWeekSchedule(
            weekStart = weekStart,
            allItems = listOf(parent, crossWeekChild, singleDayChild, standalone),
            zone = zone,
        )

        // Cross-day child is ONLY in top strip as a single continuous bar clipped to [Sep 7, Sep 13]
        assertEquals(1, schedule.stripEntries.size)
        val strip = schedule.stripEntries[0]
        assertEquals("c_cross", strip.item.id)
        assertEquals("p1", strip.parentId)
        assertEquals("年度版本发布", strip.parentTitle)
        assertEquals(0xFF0B57D0, strip.rootColorHex)
        assertEquals(LocalDate.of(2026, 9, 7), strip.startDate)
        assertEquals(LocalDate.of(2026, 9, 13), strip.endDate)
        assertTrue(strip.continuesFromPrevWeek)
        assertTrue(strip.continuesToNextWeek)
        assertTrue(strip.isCrossDay)
        assertFalse(strip.isUntimed)

        // Single-day timed tasks are ONLY in bottom 24h grid, side-by-side when overlapping
        assertEquals(2, schedule.timedBlocks.size)
        assertTrue(schedule.timedBlocks.none { it.childItem.id == "c_cross" })
        val singleBlock = schedule.timedBlocks.first { it.childItem.id == "c_single" }
        val soloBlock = schedule.timedBlocks.first { it.childItem.id == "s_solo" }
        assertEquals("年度版本发布", singleBlock.parentTitle)
        assertEquals(0xFF0B57D0, singleBlock.colorHex)
        assertNull(soloBlock.parentTitle)
        assertEquals(2, singleBlock.columnCount)
        assertEquals(2, soloBlock.columnCount)
    }

    @Test
    fun `weekSchedule aligns untimed subtasks to parent range and omits when parent is untimed`() {
        val timedParent = TodoItem(
            id = "p_timed",
            folderId = TodoFolder.ID_INBOX,
            title = "有时间父任务",
            colorHex = 0xFF6750A4,
            startAtMillis = millis(2026, 9, 8, 9, 0),
            endAtMillis = millis(2026, 9, 10, 18, 0),
        )
        val untimedChildOfTimed = TodoItem(
            id = "c_align",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_timed",
            title = "补充文档",
        )
        val untimedParent = TodoItem(
            id = "p_untimed",
            folderId = TodoFolder.ID_INBOX,
            title = "无时间父任务",
        )
        val untimedChildOfUntimed = TodoItem(
            id = "c_omit",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_untimed",
            title = "应被省略",
        )

        val schedule = CalendarProjection.buildWeekSchedule(
            weekStart = LocalDate.of(2026, 9, 7),
            allItems = listOf(timedParent, untimedChildOfTimed, untimedParent, untimedChildOfUntimed),
            zone = zone,
        )

        assertEquals(listOf("c_align"), schedule.stripEntries.map { it.item.id })
        val aligned = schedule.stripEntries[0]
        assertTrue(aligned.isUntimed)
        assertFalse(aligned.isCrossDay)
        assertEquals("p_timed", aligned.parentId)
        assertEquals("有时间父任务", aligned.parentTitle)
        assertEquals(0xFF6750A4, aligned.rootColorHex)
        assertEquals(LocalDate.of(2026, 9, 8), aligned.startDate)
        assertEquals(LocalDate.of(2026, 9, 10), aligned.endDate)
        assertTrue(schedule.timedBlocks.isEmpty())
    }

    @Test
    fun `weekTaskSwimlanes stacks overlapping subtasks inside same parent row and reuses lanes for adjacent bars`() {
        val parent = TodoItem(
            id = "p1",
            folderId = TodoFolder.ID_INBOX,
            title = "主线项目",
            colorHex = 0xFF006A6A,
            startAtMillis = millis(2026, 10, 12, 9, 0),
            endAtMillis = millis(2026, 10, 16, 18, 0),
        )
        val barA = TodoItem(
            id = "a",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "设计",
            startAtMillis = millis(2026, 10, 12, 9, 0),
            endAtMillis = millis(2026, 10, 14, 18, 0),
        )
        val grandChildB = TodoItem(
            id = "b",
            folderId = TodoFolder.ID_INBOX,
            parentId = "a",
            title = "评审",
            startAtMillis = millis(2026, 10, 13, 10, 0),
            endAtMillis = millis(2026, 10, 15, 18, 0),
        )
        val barC = TodoItem(
            id = "c",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "提测",
            startAtMillis = millis(2026, 10, 15, 9, 0),
            endAtMillis = millis(2026, 10, 16, 18, 0),
        )
        val standalone = TodoItem(
            id = "p_solo",
            folderId = TodoFolder.ID_INBOX,
            title = "独立周任务",
            colorHex = 0xFF7D5700,
            startAtMillis = millis(2026, 10, 14, 9, 0),
            endAtMillis = millis(2026, 10, 14, 12, 0),
        )
        val abandonedChild = TodoItem(
            id = "c_abandoned",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "放弃项",
            status = TaskStatus.ABANDONED,
            startAtMillis = millis(2026, 10, 12, 9, 0),
            endAtMillis = millis(2026, 10, 16, 18, 0),
        )

        val lanes = CalendarProjection.buildWeekTaskSwimlanes(
            weekStart = LocalDate.of(2026, 10, 12),
            allItems = listOf(parent, barA, grandChildB, barC, standalone, abandonedChild),
            zone = zone,
        )

        assertEquals(listOf("p1", "p_solo"), lanes.map { it.parentId })
        val p1Lane = lanes[0]
        // Plan A leaf delegation: barA has scheduled grandchild B, so B replaces A (no side-by-side overlap!)
        val byId = p1Lane.bars.associateBy { it.childItem.id }
        assertEquals(setOf("b", "c"), byId.keys)
        // Grandchild resolves to root parent
        assertEquals("p1", byId.getValue("b").parentId)
        assertEquals("主线项目", byId.getValue("b").parentTitle)
        assertEquals(0xFF006A6A, byId.getValue("b").rootColorHex)
        // B (13..15) and C (15..16) overlap on day 15 -> 2 lanes
        assertEquals(2, p1Lane.laneCount)
        assertEquals(0, byId.getValue("b").laneIndex)
        assertEquals(1, byId.getValue("c").laneIndex)

        // Standalone root task still produces a 1-lane swimlane row
        val soloLane = lanes[1]
        assertEquals(1, soloLane.laneCount)
        assertTrue(soloLane.bars.isEmpty())
        assertEquals(LocalDate.of(2026, 10, 14), soloLane.parentStartDate)
    }

    @Test
    fun `childBlocksForWeek populates parentTitle for subtasks and null for standalone or orphan tasks`() {
        val root = TodoItem(
            id = "p1",
            folderId = TodoFolder.ID_INBOX,
            title = "父任务",
            colorHex = 0xFF0B57D0,
            startAtMillis = millis(2026, 11, 2, 9, 0),
            endAtMillis = millis(2026, 11, 2, 18, 0),
        )
        val child = TodoItem(
            id = "c1",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p1",
            title = "子任务",
            startAtMillis = millis(2026, 11, 2, 10, 0),
            endAtMillis = millis(2026, 11, 2, 11, 0),
        )
        val orphan = TodoItem(
            id = "c_orphan",
            folderId = TodoFolder.ID_INBOX,
            parentId = "missing",
            title = "孤儿",
            startAtMillis = millis(2026, 11, 2, 12, 0),
            endAtMillis = millis(2026, 11, 2, 13, 0),
        )
        val blocks = CalendarProjection.childBlocksForWeek(
            weekStart = LocalDate.of(2026, 11, 2),
            allItems = listOf(root, child, orphan),
            zone = zone,
        ).associateBy { it.childItem.id }

        assertEquals("父任务", blocks.getValue("c1").parentTitle)
        assertNull(blocks.getValue("c_orphan").parentTitle)
    }

    @Test
    fun `sequential short tasks keep exact end time and stay in a single column`() {
        val parent = TodoItem(
            id = "p_eve",
            folderId = TodoFolder.ID_INBOX,
            title = "晚间清单",
            colorHex = 0xFF0B57D0,
            startAtMillis = millis(2026, 12, 24, 20, 0),
            endAtMillis = millis(2026, 12, 24, 23, 30),
        )
        val specs = listOf(
            Triple("s1", 20 to 30, 20 to 40),
            Triple("s2", 20 to 40, 20 to 55),
            Triple("s3", 20 to 55, 21 to 15),
            Triple("s4", 21 to 15, 21 to 40),
            Triple("s5", 21 to 40, 21 to 50),
        )
        val children = specs.map { (id, start, end) ->
            TodoItem(
                id = id,
                folderId = TodoFolder.ID_INBOX,
                parentId = "p_eve",
                title = id,
                startAtMillis = millis(2026, 12, 24, start.first, start.second),
                endAtMillis = millis(2026, 12, 24, end.first, end.second),
            )
        }

        val blocks = CalendarProjection.childBlocksForWeek(
            weekStart = LocalDate.of(2026, 12, 21),
            allItems = listOf(parent) + children,
            zone = zone,
        ).associateBy { it.childItem.id }

        specs.forEach { (id, start, end) ->
            val b = blocks.getValue(id)
            assertEquals("Expected single column for $id", 1, b.columnCount)
            assertEquals(0, b.columnIndex)
            assertEquals(start.first * 60 + start.second, b.startMinuteOfDay)
            assertEquals(end.first * 60 + end.second, b.endMinuteOfDay)
        }

        val schedule = CalendarProjection.buildWeekSchedule(
            weekStart = LocalDate.of(2026, 12, 21),
            allItems = listOf(parent) + children,
            zone = zone,
        )
        val timedById = schedule.timedBlocks.associateBy { it.childItem.id }
        specs.forEach { (id, start, end) ->
            val b = timedById.getValue(id)
            assertEquals("Expected single column in buildWeekSchedule for $id", 1, b.columnCount)
            assertEquals(0, b.columnIndex)
            assertEquals(start.first * 60 + start.second, b.startMinuteOfDay)
            assertEquals(end.first * 60 + end.second, b.endMinuteOfDay)
        }
    }

    @Test
    fun `heatmap levels and completion counts follow NextTodo 4-tier rules`() {
        assertEquals(0, CalendarProjection.heatmapLevel(0))
        assertEquals(1, CalendarProjection.heatmapLevel(1))
        assertEquals(2, CalendarProjection.heatmapLevel(2))
        assertEquals(2, CalendarProjection.heatmapLevel(3))
        assertEquals(3, CalendarProjection.heatmapLevel(4))
        assertEquals(3, CalendarProjection.heatmapLevel(6))
        assertEquals(4, CalendarProjection.heatmapLevel(7))
        assertEquals(4, CalendarProjection.heatmapLevel(12))

        val d1 = LocalDate.of(2026, 12, 10)
        val d2 = LocalDate.of(2026, 12, 11)
        val items = listOf(
            TodoItem(
                id = "c1",
                folderId = "f1",
                title = "Done 1",
                status = TaskStatus.COMPLETED,
                completedAtMillis = millis(2026, 12, 10, 9, 0),
            ),
            TodoItem(
                id = "c2",
                folderId = "f1",
                title = "Done 2",
                status = TaskStatus.COMPLETED,
                completedAtMillis = millis(2026, 12, 10, 15, 0),
            ),
            TodoItem(
                id = "c3",
                folderId = "f2",
                title = "Done 3",
                status = TaskStatus.COMPLETED,
                completedAtMillis = millis(2026, 12, 11, 10, 0),
            ),
            TodoItem(
                id = "a1",
                folderId = "f1",
                title = "Active",
                status = TaskStatus.ACTIVE,
                startAtMillis = millis(2026, 12, 10, 10, 0),
            ),
        )

        val countsAll = CalendarProjection.completionCountsByDate(items, zone)
        assertEquals(2, countsAll[d1])
        assertEquals(1, countsAll[d2])

        val countsF1 = CalendarProjection.completionCountsByDate(items, zone, setOf("f1"))
        assertEquals(2, countsF1[d1])
        assertNull(countsF1[d2])
    }

    @Test
    fun `buildDayAgenda separates overdue, scheduled, and completed for today and other days`() {
        val today = LocalDate.of(2026, 12, 20)
        val overdueTask = TodoItem(
            id = "t_overdue",
            folderId = TodoFolder.ID_INBOX,
            title = "逾期任务",
            startAtMillis = millis(2026, 12, 18, 9, 0),
            endAtMillis = millis(2026, 12, 18, 10, 0),
        )
        val todayTask = TodoItem(
            id = "t_today",
            folderId = TodoFolder.ID_INBOX,
            title = "今日任务",
            startAtMillis = millis(2026, 12, 20, 14, 0),
            endAtMillis = millis(2026, 12, 20, 15, 0),
        )
        val doneToday = TodoItem(
            id = "t_done",
            folderId = TodoFolder.ID_INBOX,
            title = "今天完成",
            status = TaskStatus.COMPLETED,
            completedAtMillis = millis(2026, 12, 20, 11, 0),
        )

        val agendaToday = CalendarProjection.buildDayAgenda(
            date = today,
            allItems = listOf(overdueTask, todayTask, doneToday),
            today = today,
            showCompleted = true,
            zone = zone,
        )
        assertEquals(listOf("t_overdue"), agendaToday.overdue.map { it.item.id })
        assertEquals(listOf("t_today"), agendaToday.scheduled.map { it.item.id })
        assertEquals(listOf("t_done"), agendaToday.completed.map { it.item.id })

        val agendaHiddenDone = CalendarProjection.buildDayAgenda(
            date = today,
            allItems = listOf(overdueTask, todayTask, doneToday),
            today = today,
            showCompleted = false,
            zone = zone,
        )
        assertTrue(agendaHiddenDone.completed.isEmpty())

        val agendaTomorrow = CalendarProjection.buildDayAgenda(
            date = today.plusDays(1),
            allItems = listOf(overdueTask, todayTask, doneToday),
            today = today,
            showCompleted = true,
            zone = zone,
        )
        assertTrue(agendaTomorrow.overdue.isEmpty())
    }

    @Test
    fun `buildTimelineData puts 24h+ tasks in all-day strip and splits under-24h overnight tasks in grid`() {
        val days = (0 until 7).map { LocalDate.of(2026, 12, 21).plusDays(it.toLong()) }
        val longMultiDay = TodoItem(
            id = "long_multi",
            folderId = TodoFolder.ID_INBOX,
            title = "三日出差",
            startAtMillis = millis(2026, 12, 21, 9, 0),
            endAtMillis = millis(2026, 12, 23, 18, 0),
        )
        val overnightShort = TodoItem(
            id = "overnight",
            folderId = TodoFolder.ID_INBOX,
            title = "跨夜值班",
            startAtMillis = millis(2026, 12, 22, 22, 0),
            endAtMillis = millis(2026, 12, 23, 2, 0),
        )
        val normalTimed = TodoItem(
            id = "normal",
            folderId = TodoFolder.ID_INBOX,
            title = "午间例会",
            startAtMillis = millis(2026, 12, 22, 13, 0),
            endAtMillis = millis(2026, 12, 22, 14, 0),
        )

        val timeline = CalendarProjection.buildTimelineData(
            days = days,
            allItems = listOf(longMultiDay, overnightShort, normalTimed),
            zone = zone,
        )

        assertEquals(listOf("long_multi"), timeline.allDayEntries.map { it.item.id })
        assertEquals(1, timeline.allDayLaneCount)

        val overnightBlocks = timeline.timedBlocks.filter { it.childItem.id == "overnight" }
        assertEquals(2, overnightBlocks.size)
        assertTrue(overnightBlocks[0].continuesToNextDay)
        assertTrue(overnightBlocks[1].continuesFromPrevDay)
        assertEquals(1, timeline.timedBlocks.count { it.childItem.id == "normal" })
    }

    @Test
    fun `clusterDayBlocksForWidth merges overflow columns into a single +N cluster`() {
        val day = LocalDate.of(2026, 12, 22)
        val items = (1..4).map { i ->
            TodoItem(
                id = "b$i",
                folderId = TodoFolder.ID_INBOX,
                title = "重叠$i",
                startAtMillis = millis(2026, 12, 22, 10, 0),
                endAtMillis = millis(2026, 12, 22, 11, 0),
            )
        }
        val blocks = CalendarProjection.childBlocksForWeek(
            weekStart = LocalDate.of(2026, 12, 21),
            allItems = items,
            zone = zone,
        ).filter { it.date == day }

        // Cap at 3 columns: 2 visible individual blocks + 1 merged cluster of 2
        val (visible3, merged3) = CalendarProjection.clusterDayBlocksForWidth(blocks, maxVisibleCols = 3)
        assertEquals(2, visible3.size)
        assertEquals(1, merged3.size)
        assertEquals(2, merged3.first().blocks.size)
        assertEquals(2, merged3.first().columnIndex)
        assertEquals(3, merged3.first().columnCount)

        // Cap at 1 column (narrow phone 7-day): all 4 merge into 1 cluster
        val (visible1, merged1) = CalendarProjection.clusterDayBlocksForWidth(blocks, maxVisibleCols = 1)
        assertTrue(visible1.isEmpty())
        assertEquals(1, merged1.size)
        assertEquals(4, merged1.first().blocks.size)
    }

    @Test
    fun `repeating tasks project future occurrences across month, day agenda, and week timeline`() {
        val dailyTask = TodoItem(
            id = "rep_daily",
            folderId = TodoFolder.ID_INBOX,
            title = "每日背单词",
            startAtMillis = millis(2026, 12, 21, 9, 0),
            endAtMillis = millis(2026, 12, 21, 9, 30),
            isRangeMode = true,
            repeatRule = RepeatRule.DAILY,
        )
        val completedDaily = TodoItem(
            id = "rep_done_today",
            folderId = TodoFolder.ID_INBOX,
            title = "每日吃维生素",
            status = TaskStatus.COMPLETED,
            completedAtMillis = millis(2026, 12, 21, 8, 30),
            startAtMillis = millis(2026, 12, 21, 8, 0),
            endAtMillis = millis(2026, 12, 21, 8, 15),
            isRangeMode = true,
            repeatRule = RepeatRule.DAILY,
        )

        // Month spans for Dec 21..Dec 27: 7 occurrences for dailyTask (1 base + 6 future)
        val spans = CalendarProjection.parentSpansForRange(
            rangeStart = LocalDate.of(2026, 12, 21),
            rangeEnd = LocalDate.of(2026, 12, 27),
            allItems = listOf(dailyTask, completedDaily),
            zone = zone,
            includeFutureRepeats = true,
            showCompleted = false,
        )
        val dailySpans = spans.filter { it.item.id == "rep_daily" }
        assertEquals(7, dailySpans.size)
        assertEquals(1, dailySpans.count { !it.isFutureRepeat })
        assertEquals(6, dailySpans.count { it.isFutureRepeat })

        // Completed repeating task hides its completed Dec 21 base when showCompleted=false,
        // but still projects future Dec 22..27 occurrences!
        val doneFutureSpans = spans.filter { it.item.id == "rep_done_today" }
        assertEquals(6, doneFutureSpans.size)
        assertTrue(doneFutureSpans.all { it.isFutureRepeat })

        // When includeFutureRepeats = false, only the base occurrence appears
        val spansNoFuture = CalendarProjection.parentSpansForRange(
            rangeStart = LocalDate.of(2026, 12, 21),
            rangeEnd = LocalDate.of(2026, 12, 27),
            allItems = listOf(dailyTask),
            zone = zone,
            includeFutureRepeats = false,
            showCompleted = true,
        )
        assertEquals(1, spansNoFuture.size)

        // Day agenda on Dec 23 lists both as future repeat occurrences
        val agenda = CalendarProjection.buildDayAgenda(
            date = LocalDate.of(2026, 12, 23),
            allItems = listOf(dailyTask, completedDaily),
            today = LocalDate.of(2026, 12, 21),
            showCompleted = true,
            zone = zone,
            includeFutureRepeats = true,
        )
        assertEquals(2, agenda.scheduled.size)
        assertTrue(agenda.scheduled.all { it.isFutureRepeat })

        // Week timeline projects timed blocks for all 7 days of dailyTask
        val days = (0 until 7).map { LocalDate.of(2026, 12, 21).plusDays(it.toLong()) }
        val timeline = CalendarProjection.buildTimelineData(
            days = days,
            allItems = listOf(dailyTask),
            zone = zone,
            includeFutureRepeats = true,
            showCompleted = true,
        )
        assertEquals(7, timeline.timedBlocks.size)
        assertEquals(1, timeline.timedBlocks.count { !it.isFutureRepeat })
        assertEquals(6, timeline.timedBlocks.count { it.isFutureRepeat })
    }

    @Test
    fun `buildDayAgenda nests subtasks under root parent and never lists them alongside main tasks`() {
        val today = LocalDate.of(2026, 12, 22)
        val root = TodoItem(
            id = "root_1",
            folderId = TodoFolder.ID_INBOX,
            title = "主任务",
            startAtMillis = millis(2026, 12, 22, 9, 0),
            endAtMillis = millis(2026, 12, 22, 18, 0),
        )
        val child = TodoItem(
            id = "child_1",
            folderId = TodoFolder.ID_INBOX,
            parentId = "root_1",
            title = "一级子任务",
            startAtMillis = millis(2026, 12, 22, 10, 0),
            endAtMillis = millis(2026, 12, 22, 12, 0),
        )
        val grandChild = TodoItem(
            id = "grand_1",
            folderId = TodoFolder.ID_INBOX,
            parentId = "child_1",
            title = "二级孙任务",
            startAtMillis = millis(2026, 12, 22, 10, 30),
            endAtMillis = millis(2026, 12, 22, 11, 30),
        )

        val agenda = CalendarProjection.buildDayAgenda(
            date = today,
            allItems = listOf(root, child, grandChild),
            today = today,
            showCompleted = true,
            zone = zone,
        )

        // Only the root parent appears at top level — never child or grandchild side-by-side
        assertEquals(listOf("root_1"), agenda.scheduled.map { it.item.id })
        val subs = agenda.scheduled.first().subtasks
        assertEquals(listOf("child_1", "grand_1"), subs.map { it.item.id })
        assertEquals(listOf(0, 1), subs.map { it.depth })
        assertEquals(listOf("1", "1.1"), subs.map { it.outlineNumber })
    }

    @Test
    fun `buildTimelineData shows parent task bar in top strip while keeping timed subtasks in 24h grid`() {
        val days = (0 until 7).map { LocalDate.of(2026, 12, 21).plusDays(it.toLong()) }
        val parent = TodoItem(
            id = "p_week",
            folderId = TodoFolder.ID_INBOX,
            title = "周度主项目",
            colorHex = 0xFF0B57D0,
            startAtMillis = millis(2026, 12, 21, 9, 0),
            endAtMillis = millis(2026, 12, 25, 18, 0),
        )
        val timedSub = TodoItem(
            id = "c_timed",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_week",
            title = "方案评审",
            startAtMillis = millis(2026, 12, 22, 14, 0),
            endAtMillis = millis(2026, 12, 22, 15, 30),
        )

        val timeline = CalendarProjection.buildTimelineData(
            days = days,
            allItems = listOf(parent, timedSub),
            zone = zone,
        )

        assertEquals(listOf("p_week"), timeline.allDayEntries.map { it.item.id })
        assertEquals(LocalDate.of(2026, 12, 21), timeline.allDayEntries.first().startDate)
        assertEquals(LocalDate.of(2026, 12, 25), timeline.allDayEntries.first().endDate)
        assertEquals(listOf("c_timed"), timeline.timedBlocks.map { it.childItem.id })
    }

    @Test
    fun `buildTimelineData delegates through intermediate layers to leaf tasks across 4 levels`() {
        val days = (0 until 7).map { LocalDate.of(2026, 12, 21).plusDays(it.toLong()) }
        val root = TodoItem(
            id = "l1_root",
            folderId = TodoFolder.ID_INBOX,
            title = "模拟电子",
            startAtMillis = millis(2026, 12, 21, 8, 0),
            endAtMillis = millis(2026, 12, 27, 20, 0),
        )
        val chapter = TodoItem(
            id = "l2_ch",
            folderId = TodoFolder.ID_INBOX,
            parentId = "l1_root",
            title = "电子器件",
            startAtMillis = millis(2026, 12, 22, 9, 0),
            endAtMillis = millis(2026, 12, 22, 18, 0),
        )
        val section = TodoItem(
            id = "l3_sec",
            folderId = TodoFolder.ID_INBOX,
            parentId = "l2_ch",
            title = "PN结",
            startAtMillis = millis(2026, 12, 22, 14, 0),
            endAtMillis = millis(2026, 12, 22, 16, 0),
        )
        val leaf4 = TodoItem(
            id = "l4_leaf",
            folderId = TodoFolder.ID_INBOX,
            parentId = "l3_sec",
            title = "看视频记笔记",
            startAtMillis = millis(2026, 12, 22, 14, 0),
            endAtMillis = millis(2026, 12, 22, 15, 0),
        )

        val timeline = CalendarProjection.buildTimelineData(
            days = days,
            allItems = listOf(root, chapter, section, leaf4),
            zone = zone,
        )

        // Top strip has ONLY the root project; 24h grid has ONLY the 4th-level leaf (no intermediate overlap!)
        assertEquals(listOf("l1_root"), timeline.allDayEntries.map { it.item.id })
        assertEquals(listOf("l4_leaf"), timeline.timedBlocks.map { it.childItem.id })
        assertEquals("模拟电子 › 电子器件 › PN结", timeline.timedBlocks.first().parentTitle)
    }
}
