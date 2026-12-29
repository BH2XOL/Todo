package com.bh2xol.todo.core.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TodayTaskProjectionTest {

    private val zone = ZoneId.of("UTC")

    private fun millis(y: Int, m: Int, d: Int, hh: Int, mm: Int): Long =
        LocalDateTime.of(y, m, d, hh, mm).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `shows today subtask instead of parent container when parent has scheduled subtasks`() {
        val todayEnd = millis(2026, 12, 29, 23, 59)
        val parent = TodoItem(
            id = "analog_elec",
            folderId = TodoFolder.ID_INBOX,
            title = "模拟电子",
            startAtMillis = millis(2026, 12, 20, 9, 0),
            endAtMillis = millis(2027, 1, 15, 18, 0),
        )
        val todaySub = TodoItem(
            id = "devices",
            folderId = TodoFolder.ID_INBOX,
            parentId = "analog_elec",
            title = "电子器件",
            startAtMillis = millis(2026, 12, 29, 14, 0),
            endAtMillis = millis(2026, 12, 29, 16, 0),
        )
        val futureSub = TodoItem(
            id = "amp",
            folderId = TodoFolder.ID_INBOX,
            parentId = "analog_elec",
            title = "基本放大电路",
            startAtMillis = millis(2026, 12, 31, 14, 0),
            endAtMillis = millis(2026, 12, 31, 16, 0),
        )
        val soloTask = TodoItem(
            id = "solo",
            folderId = TodoFolder.ID_INBOX,
            title = "买牛奶",
            startAtMillis = millis(2026, 12, 29, 18, 0),
        )
        val untimedChildrenParent = TodoItem(
            id = "p_untimed_subs",
            folderId = TodoFolder.ID_INBOX,
            title = "整理房间",
            startAtMillis = millis(2026, 12, 29, 10, 0),
        )
        val untimedChild = TodoItem(
            id = "c_untimed",
            folderId = TodoFolder.ID_INBOX,
            parentId = "p_untimed_subs",
            title = "擦桌子",
        )

        val todayItems = TodayTaskProjection.collectTodayItems(
            allItems = listOf(parent, todaySub, futureSub, soloTask, untimedChildrenParent, untimedChild),
            todayEndMillis = todayEnd,
        )

        // "模拟电子" delegates to "电子器件"; "买牛奶" and "整理房间" (untimed children) stay visible
        assertEquals(
            setOf("devices", "solo", "p_untimed_subs"),
            todayItems.map { it.id }.toSet(),
        )
    }

    @Test
    fun `delegates through child to grandchild and formats full ancestor breadcrumb`() {
        val todayEnd = millis(2026, 12, 29, 23, 59)
        val root = TodoItem(
            id = "course",
            folderId = TodoFolder.ID_INBOX,
            title = "模拟电子",
            startAtMillis = millis(2026, 12, 20, 9, 0),
            endAtMillis = millis(2027, 1, 15, 18, 0),
        )
        val child = TodoItem(
            id = "ch1",
            folderId = TodoFolder.ID_INBOX,
            parentId = "course",
            title = "第一章",
            startAtMillis = millis(2026, 12, 28, 9, 0),
            endAtMillis = millis(2026, 12, 30, 18, 0),
        )
        val grandToday = TodoItem(
            id = "pn",
            folderId = TodoFolder.ID_INBOX,
            parentId = "ch1",
            title = "PN结原理",
            startAtMillis = millis(2026, 12, 29, 14, 0),
            endAtMillis = millis(2026, 12, 29, 15, 0),
        )
        val grandFuture = TodoItem(
            id = "diode",
            folderId = TodoFolder.ID_INBOX,
            parentId = "ch1",
            title = "二极管应用",
            startAtMillis = millis(2026, 12, 30, 14, 0),
            endAtMillis = millis(2026, 12, 30, 15, 0),
        )

        val all = listOf(root, child, grandToday, grandFuture)
        val byId = all.associateBy { it.id }

        val todayItems = TodayTaskProjection.collectTodayItems(all, todayEnd)
        assertEquals(listOf("pn"), todayItems.map { it.id })
        assertEquals("模拟电子 › 第一章", TodayTaskProjection.ancestorPath(grandToday, byId))
        assertEquals("模拟电子", TodayTaskProjection.ancestorPath(child, byId))
        assertEquals(null, TodayTaskProjection.ancestorPath(root, byId))
    }
}
