package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.TodoItem
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

enum class CalendarMode {
    YEAR,
    MONTH,
    WEEK,
}

data class MonthParentSpan(
    val item: TodoItem,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val colorHex: Long,
)

data class WeekChildBlock(
    val childItem: TodoItem,
    val parentId: String,
    val date: LocalDate,
    val colorHex: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val continuesFromPrevDay: Boolean,
    val continuesToNextDay: Boolean,
)

/**
 * Pure projection engine for Year / Month / Week calendar views:
 * - Year: marks all dates covered by parent tasks in one uniform color + counts busy days.
 * - Month: shows parent tasks in distinct colors, continuous across multi-day spans.
 * - Week: 7-day x 24h grid showing child tasks inheriting parent color; same child connects across days,
 *         while distinct children stay separated even when sharing parent color.
 */
object CalendarProjection {

    fun busyDatesForYear(year: Int, allItems: List<TodoItem>, zone: ZoneId = ZoneId.systemDefault()): Set<LocalDate> {
        val yearStart = LocalDate.of(year, 1, 1)
        val yearEnd = LocalDate.of(year, 12, 31)
        val parents = allItems.filter { it.parentId == null && it.startAtMillis != null }
        val busy = HashSet<LocalDate>()

        parents.forEach { parent ->
            val s = Instant.ofEpochMilli(parent.startAtMillis!!).atZone(zone).toLocalDate()
            val e = (parent.endAtMillis ?: parent.startAtMillis).let {
                Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
            }.let { if (it.isBefore(s)) s else it }

            var cur = if (s.isBefore(yearStart)) yearStart else s
            val last = if (e.isAfter(yearEnd)) yearEnd else e
            while (!cur.isAfter(last)) {
                busy.add(cur)
                cur = cur.plusDays(1)
            }
        }
        return busy
    }

    fun parentSpansForMonth(
        month: YearMonth,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MonthParentSpan> {
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        return allItems
            .filter { it.parentId == null && it.startAtMillis != null }
            .mapNotNull { parent ->
                val s = Instant.ofEpochMilli(parent.startAtMillis!!).atZone(zone).toLocalDate()
                val e = (parent.endAtMillis ?: parent.startAtMillis).let {
                    Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                }.let { if (it.isBefore(s)) s else it }
                if (e.isBefore(monthStart) || s.isAfter(monthEnd)) {
                    null
                } else {
                    MonthParentSpan(
                        item = parent,
                        startDate = maxDate(s, monthStart),
                        endDate = minDate(e, monthEnd),
                        colorHex = parent.colorHex,
                    )
                }
            }
    }

    fun childBlocksForWeek(
        weekStart: LocalDate,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<WeekChildBlock> {
        val weekEnd = weekStart.plusDays(6)
        val byId = allItems.associateBy { it.id }

        // Only child tasks (plus standalone scheduled tasks if they have no children)
        val hasChildrenIds = allItems.mapNotNull { it.parentId }.toSet()
        val displayItems = allItems.filter { item ->
            item.startAtMillis != null && (item.parentId != null || item.id !in hasChildrenIds)
        }

        val blocks = mutableListOf<WeekChildBlock>()
        displayItems.forEach { child ->
            val rootColor = resolveRootColor(child, byId)
            val rootParentId = resolveRootParentId(child)
            val sZdt = Instant.ofEpochMilli(child.startAtMillis!!).atZone(zone)
            val eZdt = Instant.ofEpochMilli(child.endAtMillis ?: child.startAtMillis).atZone(zone)
            val sDate = sZdt.toLocalDate()
            val eDate = if (eZdt.toLocalDate().isBefore(sDate)) sDate else eZdt.toLocalDate()

            if (eDate.isBefore(weekStart) || sDate.isAfter(weekEnd)) return@forEach

            var cur = maxDate(sDate, weekStart)
            val last = minDate(eDate, weekEnd)
            while (!cur.isAfter(last)) {
                val startMin = if (cur == sDate) sZdt.toLocalTime().toMinuteOfDay() else 0
                val endMinRaw = if (cur == eDate) eZdt.toLocalTime().toMinuteOfDay() else 24 * 60
                val endMin = maxOf(startMin + 30, endMinRaw).coerceAtMost(24 * 60)

                blocks.add(
                    WeekChildBlock(
                        childItem = child,
                        parentId = rootParentId,
                        date = cur,
                        colorHex = rootColor,
                        startMinuteOfDay = startMin,
                        endMinuteOfDay = endMin,
                        continuesFromPrevDay = cur.isAfter(sDate),
                        continuesToNextDay = cur.isBefore(eDate),
                    )
                )
                cur = cur.plusDays(1)
            }
        }
        return blocks
    }

    fun startOfWeek(date: LocalDate, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): LocalDate {
        var cur = date
        while (cur.dayOfWeek != firstDayOfWeek) {
            cur = cur.minusDays(1)
        }
        return cur
    }

    private fun resolveRootParentId(item: TodoItem): String = item.parentId ?: item.id

    private fun resolveRootColor(item: TodoItem, byId: Map<String, TodoItem>): Long {
        var cursor = item
        val visited = HashSet<String>()
        while (cursor.parentId != null && visited.add(cursor.id)) {
            cursor = byId[cursor.parentId] ?: break
        }
        return cursor.colorHex
    }

    private fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute
    private fun maxDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isAfter(b)) a else b
    private fun minDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isBefore(b)) a else b
}
