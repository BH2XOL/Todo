package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CalendarDragMathTest {

    private val zone = ZoneId.of("UTC")

    private fun millis(y: Int, m: Int, d: Int, hh: Int, mm: Int): Long =
        LocalDateTime.of(y, m, d, hh, mm).atZone(zone).toInstant().toEpochMilli()

    private fun sampleItem(
        start: Long,
        end: Long,
        isRange: Boolean = true,
    ) = TodoItem(
        id = "t1",
        folderId = TodoFolder.ID_INBOX,
        title = "Sample",
        startAtMillis = start,
        endAtMillis = end,
        isRangeMode = isRange,
    )

    @Test
    fun `month bar move snaps across columns and week rows`() {
        val snap = CalendarDragMath.snap(
            axis = CalendarDragAxis.DAYS,
            mode = CalendarDragMode.MOVE,
            dx = 210f,
            dy = 120f,
            colWidthPx = 100f,
            rowHeightPx = 110f,
        )
        assertEquals(CalendarDragSnap(deltaDays = 9, deltaMinutes = 0), snap)
    }

    @Test
    fun `days resize end clamps so end never precedes start`() {
        val item = sampleItem(
            start = millis(2026, 4, 10, 9, 0),
            end = millis(2026, 4, 12, 18, 0),
        )
        val shrunk = CalendarDragMath.resolve(
            item = item,
            axis = CalendarDragAxis.DAYS,
            mode = CalendarDragMode.RESIZE_END,
            snap = CalendarDragSnap(deltaDays = -5, deltaMinutes = 0),
            zone = zone,
            nowMillis = 1000L,
        )
        assertEquals(item.startAtMillis, shrunk.startAtMillis)
        assertEquals(item.startAtMillis, shrunk.endAtMillis)
        assertFalse(shrunk.isRangeMode)
    }

    @Test
    fun `days resize start extends range backward and enables range mode`() {
        val item = sampleItem(
            start = millis(2026, 4, 10, 9, 0),
            end = millis(2026, 4, 10, 9, 0),
            isRange = false,
        )
        val extended = CalendarDragMath.resolve(
            item = item,
            axis = CalendarDragAxis.DAYS,
            mode = CalendarDragMode.RESIZE_START,
            snap = CalendarDragSnap(deltaDays = -2, deltaMinutes = 0),
            zone = zone,
            nowMillis = 1000L,
        )
        assertEquals(millis(2026, 4, 8, 9, 0), extended.startAtMillis)
        assertEquals(millis(2026, 4, 10, 9, 0), extended.endAtMillis)
        assertTrue(extended.isRangeMode)
    }

    @Test
    fun `timed move snaps to 15-minute steps and shifts days`() {
        val snap = CalendarDragMath.snap(
            axis = CalendarDragAxis.TIMED,
            mode = CalendarDragMode.MOVE,
            dx = -98f,
            dy = 26f,
            colWidthPx = 100f,
            rowHeightPx = 60f,
        )
        assertEquals(CalendarDragSnap(deltaDays = -1, deltaMinutes = 30), snap)

        val item = sampleItem(
            start = millis(2026, 4, 10, 9, 0),
            end = millis(2026, 4, 10, 10, 0),
        )
        val moved = CalendarDragMath.resolve(
            item = item,
            axis = CalendarDragAxis.TIMED,
            mode = CalendarDragMode.MOVE,
            snap = snap,
            zone = zone,
            nowMillis = 1000L,
        )
        assertEquals(millis(2026, 4, 9, 9, 30), moved.startAtMillis)
        assertEquals(millis(2026, 4, 9, 10, 30), moved.endAtMillis)
    }

    @Test
    fun `timed resize enforces minimum 30 minute duration`() {
        val item = sampleItem(
            start = millis(2026, 4, 10, 9, 0),
            end = millis(2026, 4, 10, 10, 0),
        )
        val shrunk = CalendarDragMath.resolve(
            item = item,
            axis = CalendarDragAxis.TIMED,
            mode = CalendarDragMode.RESIZE_END,
            snap = CalendarDragSnap(deltaDays = 0, deltaMinutes = -90),
            zone = zone,
            nowMillis = 1000L,
        )
        assertEquals(millis(2026, 4, 10, 9, 0), shrunk.startAtMillis)
        assertEquals(millis(2026, 4, 10, 9, 30), shrunk.endAtMillis)
    }

    @Test
    fun `timed resize end and move crossing 24_00 spill naturally into next day`() {
        val item = sampleItem(
            start = millis(2026, 4, 10, 22, 30),
            end = millis(2026, 4, 10, 23, 30),
        )
        val extended = CalendarDragMath.resolve(
            item = item,
            axis = CalendarDragAxis.TIMED,
            mode = CalendarDragMode.RESIZE_END,
            snap = CalendarDragSnap(deltaDays = 0, deltaMinutes = 90),
            zone = zone,
            nowMillis = 1000L,
        )
        assertEquals(millis(2026, 4, 10, 22, 30), extended.startAtMillis)
        assertEquals(millis(2026, 4, 11, 1, 0), extended.endAtMillis)

        val shiftedDown = CalendarDragMath.resolve(
            item = item,
            axis = CalendarDragAxis.TIMED,
            mode = CalendarDragMode.MOVE,
            snap = CalendarDragSnap(deltaDays = 0, deltaMinutes = 120),
            zone = zone,
            nowMillis = 1000L,
        )
        assertEquals(millis(2026, 4, 11, 0, 30), shiftedDown.startAtMillis)
        assertEquals(millis(2026, 4, 11, 1, 30), shiftedDown.endAtMillis)
    }
}
