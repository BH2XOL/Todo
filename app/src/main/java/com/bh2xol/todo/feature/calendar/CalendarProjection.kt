package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.TaskStatus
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

enum class WeekSubMode {
    SCHEDULE,
    TASKS,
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
    val columnIndex: Int = 0,
    val columnCount: Int = 1,
    val parentTitle: String? = null,
)

data class WeekStripEntry(
    val item: TodoItem,
    val parentId: String,
    val parentTitle: String?,
    val rootColorHex: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val continuesFromPrevWeek: Boolean,
    val continuesToNextWeek: Boolean,
    val isCrossDay: Boolean,
    val isUntimed: Boolean,
    val laneIndex: Int = 0,
    val laneCount: Int = 1,
)

data class WeekScheduleData(
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val stripEntries: List<WeekStripEntry>,
    val timedBlocks: List<WeekChildBlock>,
)

data class WeekTaskBar(
    val childItem: TodoItem,
    val parentId: String,
    val parentTitle: String?,
    val rootColorHex: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val continuesFromPrevWeek: Boolean,
    val continuesToNextWeek: Boolean,
    val isUntimed: Boolean,
    val laneIndex: Int = 0,
)

data class WeekTaskSwimlane(
    val parentItem: TodoItem,
    val parentId: String,
    val parentTitle: String,
    val rootColorHex: Long,
    val parentStartDate: LocalDate?,
    val parentEndDate: LocalDate?,
    val continuesFromPrevWeek: Boolean,
    val continuesToNextWeek: Boolean,
    val bars: List<WeekTaskBar>,
    val laneCount: Int,
)

data class DayParentEntry(
    val item: TodoItem,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val colorHex: Long,
    val isMultiDay: Boolean,
)

data class DayChildEntry(
    val childItem: TodoItem,
    val parentItem: TodoItem?,
    val rootColorHex: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val continuesFromPrevDay: Boolean,
    val continuesToNextDay: Boolean,
)

data class DaySchedule(
    val date: LocalDate,
    val parentEntries: List<DayParentEntry>,
    val childEntries: List<DayChildEntry>,
) {
    val isEmpty: Boolean
        get() = parentEntries.isEmpty() && childEntries.isEmpty()
}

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
        val parents = allItems.filter {
            it.status != TaskStatus.ABANDONED && it.parentId == null && it.startAtMillis != null
        }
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
            .filter { it.status != TaskStatus.ABANDONED && it.parentId == null && it.startAtMillis != null }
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
        val activeItems = allItems.filter { it.status != TaskStatus.ABANDONED }

        // Only child tasks (plus standalone scheduled tasks if they have no active children)
        val hasChildrenIds = activeItems.mapNotNull { it.parentId }.toSet()
        val displayItems = activeItems.filter { item ->
            item.startAtMillis != null && (item.parentId != null || item.id !in hasChildrenIds)
        }

        val rawBlocks = mutableListOf<WeekChildBlock>()
        displayItems.forEach { child ->
            val rootParent = resolveRootParent(child, byId)
            val rootColor = rootParent?.colorHex ?: child.colorHex
            val rootParentId = if (child.parentId != null) (rootParent?.id ?: child.parentId) else child.id
            val parentTitle = if (child.parentId != null) rootParent?.title else null
            val sZdt = Instant.ofEpochMilli(child.startAtMillis!!).atZone(zone)
            val eZdt = Instant.ofEpochMilli(child.endAtMillis ?: child.startAtMillis).atZone(zone)
            val sDate = sZdt.toLocalDate()
            val eDate = if (eZdt.toLocalDate().isBefore(sDate)) sDate else eZdt.toLocalDate()

            if (eDate.isBefore(weekStart) || sDate.isAfter(weekEnd)) return@forEach

            var cur = maxDate(sDate, weekStart)
            // If a cross-day task ends exactly at 00:00 on eDate, its previous day already reaches 24:00.
            val effectiveEndDate = if (eDate.isAfter(sDate) && eZdt.toLocalTime().toMinuteOfDay() == 0) {
                eDate.minusDays(1)
            } else {
                eDate
            }
            if (effectiveEndDate.isBefore(weekStart) || sDate.isAfter(weekEnd)) return@forEach

            val last = minDate(effectiveEndDate, weekEnd)
            while (!cur.isAfter(last)) {
                val startMin = if (cur == sDate) sZdt.toLocalTime().toMinuteOfDay() else 0
                val endMinRaw = if (cur == effectiveEndDate && eDate == effectiveEndDate) {
                    eZdt.toLocalTime().toMinuteOfDay()
                } else {
                    24 * 60
                }
                val endMin = if (endMinRaw > startMin) {
                    endMinRaw.coerceAtMost(24 * 60)
                } else {
                    (startMin + 15).coerceAtMost(24 * 60)
                }

                rawBlocks.add(
                    WeekChildBlock(
                        childItem = child,
                        parentId = rootParentId,
                        date = cur,
                        colorHex = rootColor,
                        startMinuteOfDay = startMin,
                        endMinuteOfDay = endMin,
                        continuesFromPrevDay = cur.isAfter(sDate),
                        continuesToNextDay = cur.isBefore(effectiveEndDate),
                        parentTitle = parentTitle,
                    )
                )
                cur = cur.plusDays(1)
            }
        }
        return assignColumnsPerDay(rawBlocks)
    }

    /**
     * Week Schedule (Plan A):
     * - Top continuous strip (`stripEntries`): ALL cross-day tasks (never split per day)
     *   plus untimed subtasks aligned to their root parent's date range (omitted if parent also has no time).
     * - Bottom 24h grid (`timedBlocks`): ONLY single-day timed tasks (sDate == eDate).
     */
    fun buildWeekSchedule(
        weekStart: LocalDate,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WeekScheduleData {
        val weekEnd = weekStart.plusDays(6)
        val byId = allItems.associateBy { it.id }
        val activeItems = allItems.filter { it.status != TaskStatus.ABANDONED }
        val hasChildrenIds = activeItems.mapNotNull { it.parentId }.toSet()
        val displayItems = activeItems.filter { item ->
            item.parentId != null || item.id !in hasChildrenIds
        }

        val rawStrip = mutableListOf<WeekStripEntry>()
        val rawTimed = mutableListOf<WeekChildBlock>()

        displayItems.forEach { item ->
            val rootParent = resolveRootParent(item, byId)
            val rootColor = rootParent?.colorHex ?: item.colorHex
            val rootParentId = if (item.parentId != null) (rootParent?.id ?: item.parentId) else item.id
            val parentTitle = if (item.parentId != null) rootParent?.title else null

            val startMillis = item.startAtMillis
            if (startMillis != null) {
                val range = dateRangeInWeek(item, weekStart, weekEnd, zone) ?: return@forEach
                if (range.rawEnd.isAfter(range.rawStart)) {
                    // Cross-day task: always place as one continuous span in the top strip
                    rawStrip.add(
                        WeekStripEntry(
                            item = item,
                            parentId = rootParentId,
                            parentTitle = parentTitle,
                            rootColorHex = rootColor,
                            startDate = range.clippedStart,
                            endDate = range.clippedEnd,
                            continuesFromPrevWeek = range.continuesFromPrevWeek,
                            continuesToNextWeek = range.continuesToNextWeek,
                            isCrossDay = true,
                            isUntimed = false,
                        )
                    )
                } else {
                    // Single-day timed task: place in bottom 24h grid
                    val sZdt = Instant.ofEpochMilli(startMillis).atZone(zone)
                    val eZdt = Instant.ofEpochMilli(item.endAtMillis ?: startMillis).atZone(zone)
                    val startMin = sZdt.toLocalTime().toMinuteOfDay()
                    val endMinRaw = eZdt.toLocalTime().toMinuteOfDay()
                    val endMin = if (endMinRaw > startMin) {
                        endMinRaw.coerceAtMost(24 * 60)
                    } else {
                        (startMin + 15).coerceAtMost(24 * 60)
                    }
                    rawTimed.add(
                        WeekChildBlock(
                            childItem = item,
                            parentId = rootParentId,
                            date = range.rawStart,
                            colorHex = rootColor,
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin,
                            continuesFromPrevDay = false,
                            continuesToNextDay = false,
                            parentTitle = parentTitle,
                        )
                    )
                }
            } else if (item.parentId != null) {
                // Untimed subtask: align to active root parent's range in this week; omit if parent has no time
                if (rootParent != null && rootParent.status != TaskStatus.ABANDONED) {
                    val parentRange = dateRangeInWeek(rootParent, weekStart, weekEnd, zone) ?: return@forEach
                    rawStrip.add(
                        WeekStripEntry(
                            item = item,
                            parentId = rootParent.id,
                            parentTitle = rootParent.title,
                            rootColorHex = rootParent.colorHex,
                            startDate = parentRange.clippedStart,
                            endDate = parentRange.clippedEnd,
                            continuesFromPrevWeek = parentRange.continuesFromPrevWeek,
                            continuesToNextWeek = parentRange.continuesToNextWeek,
                            isCrossDay = false,
                            isUntimed = true,
                        )
                    )
                }
            }
        }

        val (assignedStrip, stripLaneCount) = assignHorizontalLanes(
            items = rawStrip,
            startOf = { it.startDate },
            endOf = { it.endDate },
            sortOrderOf = { it.item.sortOrder },
            idOf = { it.item.id },
        )
        val finalStrip = assignedStrip.map { (entry, lane) ->
            entry.copy(laneIndex = lane, laneCount = stripLaneCount)
        }

        return WeekScheduleData(
            weekStart = weekStart,
            weekEnd = weekEnd,
            stripEntries = finalStrip,
            timedBlocks = assignColumnsPerDay(rawTimed),
        )
    }

    /**
     * Week Tasks (weekly swimlane / Gantt):
     * - X axis: 7 days of week [weekStart..weekEnd]
     * - Y axis: parent task rows
     * - Inside each parent row: horizontal subtask bars; overlapping bars stack vertically in the same row.
     */
    fun buildWeekTaskSwimlanes(
        weekStart: LocalDate,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<WeekTaskSwimlane> {
        val weekEnd = weekStart.plusDays(6)
        val byId = allItems.associateBy { it.id }
        val activeItems = allItems.filter { it.status != TaskStatus.ABANDONED }

        val roots = activeItems.filter { it.parentId == null }
        val descendantsByRoot = HashMap<String, MutableList<TodoItem>>()
        activeItems.filter { it.parentId != null }.forEach { child ->
            val root = resolveRootParent(child, byId)
            if (root != null && root.status != TaskStatus.ABANDONED) {
                descendantsByRoot.getOrPut(root.id) { mutableListOf() }.add(child)
            }
        }

        val swimlanes = mutableListOf<WeekTaskSwimlane>()
        roots.forEach { root ->
            val parentRange = dateRangeInWeek(root, weekStart, weekEnd, zone)
            val descendants = descendantsByRoot[root.id].orEmpty()
            val rawBars = mutableListOf<WeekTaskBar>()

            descendants.forEach { child ->
                if (child.startAtMillis != null) {
                    val childRange = dateRangeInWeek(child, weekStart, weekEnd, zone) ?: return@forEach
                    rawBars.add(
                        WeekTaskBar(
                            childItem = child,
                            parentId = root.id,
                            parentTitle = root.title,
                            rootColorHex = root.colorHex,
                            startDate = childRange.clippedStart,
                            endDate = childRange.clippedEnd,
                            continuesFromPrevWeek = childRange.continuesFromPrevWeek,
                            continuesToNextWeek = childRange.continuesToNextWeek,
                            isUntimed = false,
                        )
                    )
                } else if (parentRange != null) {
                    rawBars.add(
                        WeekTaskBar(
                            childItem = child,
                            parentId = root.id,
                            parentTitle = root.title,
                            rootColorHex = root.colorHex,
                            startDate = parentRange.clippedStart,
                            endDate = parentRange.clippedEnd,
                            continuesFromPrevWeek = parentRange.continuesFromPrevWeek,
                            continuesToNextWeek = parentRange.continuesToNextWeek,
                            isUntimed = true,
                        )
                    )
                }
            }

            if (parentRange == null && rawBars.isEmpty()) return@forEach

            val (assignedBars, laneCount) = assignHorizontalLanes(
                items = rawBars,
                startOf = { it.startDate },
                endOf = { it.endDate },
                sortOrderOf = { it.childItem.sortOrder },
                idOf = { it.childItem.id },
            )
            val finalBars = assignedBars.map { (bar, lane) -> bar.copy(laneIndex = lane) }

            swimlanes.add(
                WeekTaskSwimlane(
                    parentItem = root,
                    parentId = root.id,
                    parentTitle = root.title,
                    rootColorHex = root.colorHex,
                    parentStartDate = parentRange?.clippedStart,
                    parentEndDate = parentRange?.clippedEnd,
                    continuesFromPrevWeek = parentRange?.continuesFromPrevWeek ?: false,
                    continuesToNextWeek = parentRange?.continuesToNextWeek ?: false,
                    bars = finalBars,
                    laneCount = laneCount,
                )
            )
        }

        return swimlanes.sortedWith(
            compareBy<WeekTaskSwimlane> { it.parentItem.status.isDoneOrAbandoned }
                .thenByDescending { it.parentItem.priority.rank }
                .thenBy { it.parentStartDate ?: weekEnd.plusDays(1) }
                .thenBy { it.parentItem.sortOrder }
                .thenBy { it.parentItem.id }
        )
    }

    @Deprecated(
        message = "Day view has been removed from calendar UI; retained for backwards compatibility with existing tests.",
    )
    fun buildDaySchedule(
        date: LocalDate,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DaySchedule {
        val byId = allItems.associateBy { it.id }
        val activeItems = allItems.filter { it.status != TaskStatus.ABANDONED }

        val parentEntries = activeItems
            .filter { it.parentId == null && it.startAtMillis != null }
            .mapNotNull { parent ->
                val sDate = Instant.ofEpochMilli(parent.startAtMillis!!).atZone(zone).toLocalDate()
                val eDate = Instant.ofEpochMilli(parent.endAtMillis ?: parent.startAtMillis)
                    .atZone(zone)
                    .toLocalDate()
                    .let { if (it.isBefore(sDate)) sDate else it }
                if (date.isBefore(sDate) || date.isAfter(eDate)) {
                    null
                } else {
                    DayParentEntry(
                        item = parent,
                        startDate = sDate,
                        endDate = eDate,
                        colorHex = parent.colorHex,
                        isMultiDay = eDate.isAfter(sDate),
                    )
                }
            }
            .sortedWith(
                compareBy<DayParentEntry> { it.item.status.isDoneOrAbandoned }
                    .thenByDescending { it.item.priority.rank }
                    .thenBy { it.startDate }
                    .thenBy { it.item.sortOrder }
                    .thenBy { it.item.id }
            )

        val childEntries = activeItems
            .filter { it.parentId != null && it.startAtMillis != null }
            .mapNotNull { child ->
                val sZdt = Instant.ofEpochMilli(child.startAtMillis!!).atZone(zone)
                val eZdt = Instant.ofEpochMilli(child.endAtMillis ?: child.startAtMillis).atZone(zone)
                val sDate = sZdt.toLocalDate()
                val eDate = if (eZdt.toLocalDate().isBefore(sDate)) sDate else eZdt.toLocalDate()
                if (date.isBefore(sDate) || date.isAfter(eDate)) {
                    null
                } else {
                    val startMin = if (date == sDate) sZdt.toLocalTime().toMinuteOfDay() else 0
                    val endMin = if (date == eDate) {
                        eZdt.toLocalTime().toMinuteOfDay().coerceAtLeast(startMin)
                    } else {
                        24 * 60
                    }
                    DayChildEntry(
                        childItem = child,
                        parentItem = byId[child.parentId],
                        rootColorHex = resolveRootColor(child, byId),
                        startMinuteOfDay = startMin,
                        endMinuteOfDay = endMin,
                        continuesFromPrevDay = date.isAfter(sDate),
                        continuesToNextDay = date.isBefore(eDate),
                    )
                }
            }
            .sortedWith(
                compareBy<DayChildEntry> { it.startMinuteOfDay }
                    .thenBy { it.endMinuteOfDay }
                    .thenBy { it.childItem.sortOrder }
                    .thenBy { it.childItem.id }
            )

        return DaySchedule(
            date = date,
            parentEntries = parentEntries,
            childEntries = childEntries,
        )
    }

    fun startOfWeek(date: LocalDate, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): LocalDate {
        var cur = date
        while (cur.dayOfWeek != firstDayOfWeek) {
            cur = cur.minusDays(1)
        }
        return cur
    }

    private fun assignColumnsPerDay(blocks: List<WeekChildBlock>): List<WeekChildBlock> {
        if (blocks.isEmpty()) return emptyList()
        val result = mutableListOf<WeekChildBlock>()
        blocks.groupBy { it.date }.toSortedMap().values.forEach { dayBlocks ->
            val sorted = dayBlocks.sortedWith(
                compareBy<WeekChildBlock> { it.startMinuteOfDay }
                    .thenByDescending { it.endMinuteOfDay }
                    .thenBy { it.childItem.id }
            )
            var idx = 0
            while (idx < sorted.size) {
                val cluster = mutableListOf<WeekChildBlock>()
                var clusterEnd = sorted[idx].endMinuteOfDay
                cluster.add(sorted[idx])
                idx++
                while (idx < sorted.size && sorted[idx].startMinuteOfDay < clusterEnd) {
                    val next = sorted[idx]
                    cluster.add(next)
                    if (next.endMinuteOfDay > clusterEnd) {
                        clusterEnd = next.endMinuteOfDay
                    }
                    idx++
                }

                val colEnds = mutableListOf<Int>()
                val assigned = mutableListOf<Pair<WeekChildBlock, Int>>()
                cluster.forEach { b ->
                    var col = colEnds.indexOfFirst { it <= b.startMinuteOfDay }
                    if (col == -1) {
                        col = colEnds.size
                        colEnds.add(b.endMinuteOfDay)
                    } else {
                        colEnds[col] = b.endMinuteOfDay
                    }
                    assigned.add(b to col)
                }
                val totalCols = colEnds.size.coerceAtLeast(1)
                assigned.forEach { (b, col) ->
                    result.add(b.copy(columnIndex = col, columnCount = totalCols))
                }
            }
        }
        return result
    }

    private data class WeekDateRange(
        val rawStart: LocalDate,
        val rawEnd: LocalDate,
        val clippedStart: LocalDate,
        val clippedEnd: LocalDate,
        val continuesFromPrevWeek: Boolean,
        val continuesToNextWeek: Boolean,
    )

    private fun dateRangeInWeek(
        item: TodoItem,
        weekStart: LocalDate,
        weekEnd: LocalDate,
        zone: ZoneId,
    ): WeekDateRange? {
        val startMillis = item.startAtMillis ?: return null
        val sDate = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
        val eDate = Instant.ofEpochMilli(item.endAtMillis ?: startMillis)
            .atZone(zone)
            .toLocalDate()
            .let { if (it.isBefore(sDate)) sDate else it }
        if (eDate.isBefore(weekStart) || sDate.isAfter(weekEnd)) return null
        return WeekDateRange(
            rawStart = sDate,
            rawEnd = eDate,
            clippedStart = maxDate(sDate, weekStart),
            clippedEnd = minDate(eDate, weekEnd),
            continuesFromPrevWeek = sDate.isBefore(weekStart),
            continuesToNextWeek = eDate.isAfter(weekEnd),
        )
    }

    /**
     * Greedy horizontal lane packing for inclusive [LocalDate] ranges.
     * Adjacent non-overlapping ranges (lastEnd < nextStart) reuse the same lane;
     * ranges overlapping by even 1 day stack vertically into distinct lanes.
     */
    private fun <T> assignHorizontalLanes(
        items: List<T>,
        startOf: (T) -> LocalDate,
        endOf: (T) -> LocalDate,
        sortOrderOf: (T) -> Int,
        idOf: (T) -> String,
    ): Pair<List<Pair<T, Int>>, Int> {
        if (items.isEmpty()) return emptyList<Pair<T, Int>>() to 1
        val sorted = items.sortedWith(
            compareBy<T> { startOf(it) }
                .thenByDescending { endOf(it) }
                .thenBy { sortOrderOf(it) }
                .thenBy { idOf(it) }
        )
        val laneEnds = mutableListOf<LocalDate>()
        val assigned = ArrayList<Pair<T, Int>>(sorted.size)
        sorted.forEach { item ->
            val start = startOf(item)
            val end = endOf(item)
            var lane = laneEnds.indexOfFirst { it.isBefore(start) }
            if (lane == -1) {
                lane = laneEnds.size
                laneEnds.add(end)
            } else {
                laneEnds[lane] = end
            }
            assigned.add(item to lane)
        }
        return assigned to laneEnds.size.coerceAtLeast(1)
    }

    private fun resolveRootParent(item: TodoItem, byId: Map<String, TodoItem>): TodoItem? {
        var cursor = item
        val visited = HashSet<String>()
        while (cursor.parentId != null && visited.add(cursor.id)) {
            val next = byId[cursor.parentId] ?: return null
            cursor = next
        }
        return cursor
    }

    private fun resolveRootColor(item: TodoItem, byId: Map<String, TodoItem>): Long =
        resolveRootParent(item, byId)?.colorHex ?: item.colorHex

    private fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute
    private fun maxDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isAfter(b)) a else b
    private fun minDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isBefore(b)) a else b
}
