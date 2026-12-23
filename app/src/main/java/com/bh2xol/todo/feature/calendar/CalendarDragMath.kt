package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.TodoItem
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** Which coordinate system a drag session lives in. */
internal enum class CalendarDragAxis {
    /** Horizontal day bars (month grid, week all-day strip, week swimlanes). */
    DAYS,

    /** Timed blocks inside the 24h week grid (x = day column, y = minutes). */
    TIMED,
}

internal enum class CalendarDragMode { MOVE, RESIZE_START, RESIZE_END }

/** Snapped result of a drag gesture expressed in calendar units. */
internal data class CalendarDragSnap(val deltaDays: Int, val deltaMinutes: Int) {
    val isZero: Boolean get() = deltaDays == 0 && deltaMinutes == 0
}

/**
 * Pure (UI-free) math for calendar drag / resize so it can be unit tested on the JVM.
 */
internal object CalendarDragMath {
    const val MINUTES_PER_STEP = 15
    const val MIN_TIMED_DURATION_MINUTES = 30

    fun snapMinutes(rawMinutes: Float): Int =
        (rawMinutes / MINUTES_PER_STEP).roundToInt() * MINUTES_PER_STEP

    /**
     * @param rowHeightPx for [CalendarDragAxis.DAYS]: month week-row height (0 = no vertical moves);
     *                    for [CalendarDragAxis.TIMED]: hour height in px.
     */
    fun snap(
        axis: CalendarDragAxis,
        mode: CalendarDragMode,
        dx: Float,
        dy: Float,
        colWidthPx: Float,
        rowHeightPx: Float,
    ): CalendarDragSnap {
        val colW = colWidthPx.coerceAtLeast(1f)
        return when (axis) {
            CalendarDragAxis.DAYS -> when (mode) {
                CalendarDragMode.MOVE -> {
                    val cols = (dx / colW).roundToInt()
                    val rows = if (rowHeightPx > 0f) (dy / rowHeightPx).roundToInt() else 0
                    CalendarDragSnap(cols + rows * 7, 0)
                }
                CalendarDragMode.RESIZE_START,
                CalendarDragMode.RESIZE_END -> CalendarDragSnap((dx / colW).roundToInt(), 0)
            }
            CalendarDragAxis.TIMED -> {
                val hourPx = rowHeightPx.coerceAtLeast(1f)
                val minutes = snapMinutes((dy / hourPx) * 60f)
                when (mode) {
                    CalendarDragMode.MOVE -> CalendarDragSnap((dx / colW).roundToInt(), minutes)
                    else -> CalendarDragSnap(0, minutes)
                }
            }
        }
    }

    fun resolve(
        item: TodoItem,
        axis: CalendarDragAxis,
        mode: CalendarDragMode,
        snap: CalendarDragSnap,
        zone: ZoneId,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem = when (axis) {
        CalendarDragAxis.DAYS -> when (mode) {
            CalendarDragMode.MOVE -> shiftItemByDaysAndMinutes(item, snap.deltaDays, 0, zone, nowMillis)
            CalendarDragMode.RESIZE_START -> resizeItemStartByDays(item, snap.deltaDays, zone, nowMillis)
            CalendarDragMode.RESIZE_END -> resizeItemEndByDays(item, snap.deltaDays, zone, nowMillis)
        }
        CalendarDragAxis.TIMED -> when (mode) {
            CalendarDragMode.MOVE -> shiftTimedBlock(item, snap.deltaDays, snap.deltaMinutes, zone, nowMillis)
            CalendarDragMode.RESIZE_START -> resizeTimedStartByMinutes(item, snap.deltaMinutes, zone, nowMillis)
            CalendarDragMode.RESIZE_END -> resizeTimedEndByMinutes(item, snap.deltaMinutes, zone, nowMillis)
        }
    }

    fun shiftItemByDaysAndMinutes(
        item: TodoItem,
        deltaDays: Int,
        deltaMinutes: Int,
        zone: ZoneId,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem {
        val startMs = item.startAtMillis ?: return item
        fun shift(ms: Long): Long = Instant.ofEpochMilli(ms).atZone(zone)
            .plusDays(deltaDays.toLong())
            .plusMinutes(deltaMinutes.toLong())
            .toInstant()
            .toEpochMilli()
        return item.copy(
            startAtMillis = shift(startMs),
            endAtMillis = item.endAtMillis?.let { shift(it) },
            updatedAtMillis = nowMillis,
        )
    }

    /**
     * Shifts a single-day timed block while clamping it inside `[00:00, 23:59]` of the target date
     * so dragging near midnight never spills into tomorrow and ejects the block to the all-day strip.
     */
    fun shiftTimedBlock(
        item: TodoItem,
        deltaDays: Int,
        deltaMinutes: Int,
        zone: ZoneId,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem {
        val startMs = item.startAtMillis ?: return item
        val startZdt = Instant.ofEpochMilli(startMs).atZone(zone)
        val targetDate = startZdt.toLocalDate().plusDays(deltaDays.toLong())
        val dayStart = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = targetDate.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()

        val rawNewStart = startZdt.plusDays(deltaDays.toLong())
            .plusMinutes(deltaMinutes.toLong())
            .toInstant()
            .toEpochMilli()
        val endMs = item.endAtMillis
        if (endMs == null) {
            return item.copy(
                startAtMillis = rawNewStart.coerceIn(dayStart, dayEnd),
                updatedAtMillis = nowMillis,
            )
        }
        val duration = (endMs - startMs).coerceAtLeast(0L).coerceAtMost(dayEnd - dayStart)
        val clampedStart = rawNewStart.coerceIn(dayStart, (dayEnd - duration).coerceAtLeast(dayStart))
        return item.copy(
            startAtMillis = clampedStart,
            endAtMillis = (clampedStart + duration).coerceAtMost(dayEnd),
            updatedAtMillis = nowMillis,
        )
    }

    fun resizeItemStartByDays(
        item: TodoItem,
        deltaDays: Int,
        zone: ZoneId,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem {
        val startMs = item.startAtMillis ?: return item
        val endMs = item.endAtMillis ?: startMs
        val newStart = Instant.ofEpochMilli(startMs).atZone(zone).plusDays(deltaDays.toLong()).toInstant().toEpochMilli()
        val clampedStart = newStart.coerceAtMost(endMs)
        return item.copy(
            startAtMillis = clampedStart,
            endAtMillis = endMs,
            isRangeMode = endMs > clampedStart,
            updatedAtMillis = nowMillis,
        )
    }

    fun resizeItemEndByDays(
        item: TodoItem,
        deltaDays: Int,
        zone: ZoneId,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem {
        val startMs = item.startAtMillis ?: return item
        val endMs = item.endAtMillis ?: startMs
        val newEnd = Instant.ofEpochMilli(endMs).atZone(zone).plusDays(deltaDays.toLong()).toInstant().toEpochMilli()
        val clampedEnd = newEnd.coerceAtLeast(startMs)
        return item.copy(
            startAtMillis = startMs,
            endAtMillis = clampedEnd,
            isRangeMode = clampedEnd > startMs,
            updatedAtMillis = nowMillis,
        )
    }

    fun resizeTimedStartByMinutes(
        item: TodoItem,
        deltaMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem {
        val startMs = item.startAtMillis ?: return item
        val startDate = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
        val dayStart = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = startDate.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        val minDurMs = MIN_TIMED_DURATION_MINUTES * 60_000L
        val endMs = (item.endAtMillis ?: (startMs + minDurMs)).coerceIn(startMs, dayEnd)
            .coerceAtLeast((startMs + minDurMs).coerceAtMost(dayEnd))
        val maxStart = (endMs - minDurMs).coerceAtLeast(dayStart)
        val newStart = (startMs + deltaMinutes * 60_000L).coerceIn(dayStart, maxStart)
        return item.copy(
            startAtMillis = newStart,
            endAtMillis = endMs,
            isRangeMode = true,
            updatedAtMillis = nowMillis,
        )
    }

    fun resizeTimedEndByMinutes(
        item: TodoItem,
        deltaMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem {
        val startMs = item.startAtMillis ?: return item
        val startDate = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
        val dayEnd = startDate.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        val minDurMs = MIN_TIMED_DURATION_MINUTES * 60_000L
        val minEnd = (startMs + minDurMs).coerceAtMost(dayEnd)
        val endMs = (item.endAtMillis ?: minEnd).coerceIn(minEnd, dayEnd)
        val newEnd = (endMs + deltaMinutes * 60_000L).coerceIn(minEnd, dayEnd)
        return item.copy(
            startAtMillis = startMs,
            endAtMillis = newEnd,
            isRangeMode = true,
            updatedAtMillis = nowMillis,
        )
    }
}
