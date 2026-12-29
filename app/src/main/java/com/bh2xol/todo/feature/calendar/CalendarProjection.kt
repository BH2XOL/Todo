package com.bh2xol.todo.feature.calendar

import com.bh2xol.todo.core.model.RepeatRule
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodayTaskProjection
import com.bh2xol.todo.core.model.TodoItem
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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
    val rawStartDate: LocalDate = startDate,
    val rawEndDate: LocalDate = endDate,
    val isFutureRepeat: Boolean = false,
)

data class MonthWeekSpanSlot(
    val span: MonthParentSpan,
    val startCol: Int,
    val endCol: Int,
    val leftConnected: Boolean,
    val rightConnected: Boolean,
    val laneIndex: Int,
)

data class DayAgendaSubtask(
    val item: TodoItem,
    val depth: Int,
    val outlineNumber: String,
    val isOverdue: Boolean,
    val isFutureRepeat: Boolean = false,
)

data class DayAgendaEntry(
    val item: TodoItem,
    val parentTitle: String?,
    val colorHex: Long,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val isMultiDay: Boolean,
    val isOverdue: Boolean,
    val isFutureRepeat: Boolean = false,
    val subtasks: List<DayAgendaSubtask> = emptyList(),
)

data class NextTodoDayAgenda(
    val date: LocalDate,
    val overdue: List<DayAgendaEntry>,
    val scheduled: List<DayAgendaEntry>,
    val completed: List<DayAgendaEntry>,
) {
    val isEmpty: Boolean
        get() = overdue.isEmpty() && scheduled.isEmpty() && completed.isEmpty()
}

data class MergedBlockCluster(
    val date: LocalDate,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val columnIndex: Int,
    val columnCount: Int,
    val blocks: List<WeekChildBlock>,
    val primaryColorHex: Long,
)

data class TimelineWeekData(
    val days: List<LocalDate>,
    val allDayEntries: List<WeekStripEntry>,
    val allDayLaneCount: Int,
    val timedBlocks: List<WeekChildBlock>,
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
    val isFutureRepeat: Boolean = false,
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
    val isFutureRepeat: Boolean = false,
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

    fun busyDatesForYear(
        year: Int,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
        includeFutureRepeats: Boolean = true,
    ): Set<LocalDate> {
        val yearStart = LocalDate.of(year, 1, 1)
        val yearEnd = LocalDate.of(year, 12, 31)
        val parents = allItems.filter {
            it.status != TaskStatus.ABANDONED && it.parentId == null && it.startAtMillis != null
        }
        val busy = HashSet<LocalDate>()

        parents.forEach { parent ->
            repeatOccurrencesInRange(parent, yearStart, yearEnd, includeFutureRepeats, zone).forEach { occ ->
                var cur = maxDate(occ.startDate, yearStart)
                val last = minDate(occ.endDate, yearEnd)
                while (!cur.isAfter(last)) {
                    busy.add(cur)
                    cur = cur.plusDays(1)
                }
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
        val byParent = activeItems.filter { it.parentId != null }.groupBy { it.parentId!! }
        val hasChildrenIds = byParent.keys

        fun hasScheduledDescendant(itemId: String, visited: MutableSet<String> = HashSet()): Boolean {
            if (!visited.add(itemId)) return false
            val children = byParent[itemId].orEmpty()
            for (c in children) {
                if (c.startAtMillis != null) return true
                if (hasScheduledDescendant(c.id, visited)) return true
            }
            return false
        }

        // Plan A (leaf delegation):
        // - Root tasks with children are shown in the top horizontal parent strip.
        // - Mid-level containers (child/grandchild...) that have scheduled descendants delegate to
        //   those descendants so intermediate levels never overlap side-by-side in the 24h grid.
        val displayItems = activeItems.filter { item ->
            val isRootWithChildren = item.parentId == null && item.id in hasChildrenIds
            if (isRootWithChildren) {
                false
            } else {
                !hasScheduledDescendant(item.id)
            }
        }

        val rawStrip = mutableListOf<WeekStripEntry>()
        val rawTimed = mutableListOf<WeekChildBlock>()

        displayItems.forEach { item ->
            val rootParent = resolveRootParent(item, byId)
            val rootColor = rootParent?.colorHex ?: item.colorHex
            val rootParentId = if (item.parentId != null) (rootParent?.id ?: item.parentId) else item.id
            val parentTitle = TodayTaskProjection.ancestorPath(item, byId)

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
        val byParent = activeItems.filter { it.parentId != null }.groupBy { it.parentId!! }

        fun hasScheduledDescendant(itemId: String, visited: MutableSet<String> = HashSet()): Boolean {
            if (!visited.add(itemId)) return false
            val children = byParent[itemId].orEmpty()
            for (c in children) {
                if (c.startAtMillis != null) return true
                if (hasScheduledDescendant(c.id, visited)) return true
            }
            return false
        }

        val roots = activeItems.filter { it.parentId == null }
        val descendantsByRoot = HashMap<String, MutableList<TodoItem>>()
        activeItems.filter { it.parentId != null }.forEach { child ->
            // Plan A (leaf delegation): if a mid-level subtask has scheduled descendants,
            // delegate to those descendants so parent & child bars never appear side-by-side.
            if (hasScheduledDescendant(child.id)) return@forEach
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

    /**
     * Filters calendar items by completion visibility and optional folder filter.
     * Abandoned items are always excluded.
     */
    fun filterItems(
        allItems: List<TodoItem>,
        showCompleted: Boolean = true,
        selectedFolderIds: Set<String>? = null,
    ): List<TodoItem> {
        return allItems.filter { item ->
            if (item.status == TaskStatus.ABANDONED) return@filter false
            if (!showCompleted && item.status == TaskStatus.COMPLETED) return@filter false
            if (selectedFolderIds != null && item.folderId !in selectedFolderIds) return@filter false
            true
        }
    }

    /**
     * Counts completed items per local completion date for NextTodo-style 4-level heatmaps.
     * Always counts completed items even when "showCompleted" is toggled off in calendar display.
     */
    fun completionCountsByDate(
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
        selectedFolderIds: Set<String>? = null,
    ): Map<LocalDate, Int> {
        val counts = HashMap<LocalDate, Int>()
        allItems.forEach { item ->
            if (item.status != TaskStatus.COMPLETED) return@forEach
            if (selectedFolderIds != null && item.folderId !in selectedFolderIds) return@forEach
            val ts = item.completedAtMillis ?: item.endAtMillis ?: item.startAtMillis ?: item.updatedAtMillis
            val date = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
            counts[date] = (counts[date] ?: 0) + 1
        }
        return counts
    }

    /**
     * NextTodo 4-tier heatmap level:
     * 0 -> 0, 1 -> 1, 2..3 -> 2, 4..6 -> 3, 7+ -> 4.
     */
    fun heatmapLevel(completedCount: Int): Int = when {
        completedCount <= 0 -> 0
        completedCount == 1 -> 1
        completedCount <= 3 -> 2
        completedCount <= 6 -> 3
        else -> 4
    }

    /**
     * Builds 4 to 6 full 7-day rows for [month], padding leading/trailing cells with adjacent month dates.
     */
    fun buildMonthGridDates(
        month: YearMonth,
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): List<List<LocalDate>> {
        val first = month.atDay(1)
        val shift = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val totalDays = shift + month.lengthOfMonth()
        val weekCount = ((totalDays + 6) / 7).coerceIn(4, 6)
        val gridStart = first.minusDays(shift.toLong())
        return (0 until weekCount).map { w ->
            (0 until 7).map { c -> gridStart.plusDays((w * 7 + c).toLong()) }
        }
    }

    /**
     * Parent task spans clipped to an arbitrary visible date range [rangeStart..rangeEnd]
     * (including leading/trailing dates in a month grid) with optional future repeat expansion.
     */
    fun parentSpansForRange(
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
        includeFutureRepeats: Boolean = true,
        showCompleted: Boolean = true,
    ): List<MonthParentSpan> {
        val result = mutableListOf<MonthParentSpan>()
        allItems
            .filter { it.status != TaskStatus.ABANDONED && it.parentId == null && it.startAtMillis != null }
            .forEach { parent ->
                repeatOccurrencesInRange(parent, rangeStart, rangeEnd, includeFutureRepeats, zone).forEach { occ ->
                    if (!occ.isFutureRepeat && !showCompleted && parent.status == TaskStatus.COMPLETED) {
                        return@forEach
                    }
                    result.add(
                        MonthParentSpan(
                            item = parent,
                            startDate = maxDate(occ.startDate, rangeStart),
                            endDate = minDate(occ.endDate, rangeEnd),
                            colorHex = parent.colorHex,
                            rawStartDate = occ.startDate,
                            rawEndDate = occ.endDate,
                            isFutureRepeat = occ.isFutureRepeat,
                        )
                    )
                }
            }
        return result.sortedWith(
            compareBy<MonthParentSpan> { !it.isFutureRepeat && it.item.status.isDoneOrAbandoned }
                .thenBy { it.isFutureRepeat }
                .thenBy { it.startDate }
                .thenByDescending { it.endDate }
                .thenBy { it.item.sortOrder }
                .thenBy { it.item.id }
        )
    }

    /**
     * Packs spans within a single 7-day month row into non-overlapping horizontal lanes.
     */
    fun assignMonthWeekLanes(
        spans: List<MonthParentSpan>,
        weekDates: List<LocalDate>,
    ): Pair<List<MonthWeekSpanSlot>, Int> {
        if (weekDates.size != 7 || spans.isEmpty()) return emptyList<MonthWeekSpanSlot>() to 0
        val weekStart = weekDates.first()
        val weekEnd = weekDates.last()
        val visible = spans.filter { !it.endDate.isBefore(weekStart) && !it.startDate.isAfter(weekEnd) }
        if (visible.isEmpty()) return emptyList<MonthWeekSpanSlot>() to 0

        val clipped = visible.map { span ->
            val s = maxDate(span.startDate, weekStart)
            val e = minDate(span.endDate, weekEnd)
            Triple(span, s, e)
        }
        val (assigned, laneCount) = assignHorizontalLanes(
            items = clipped,
            startOf = { it.second },
            endOf = { it.third },
            sortOrderOf = { it.first.item.sortOrder },
            idOf = { it.first.item.id },
        )
        val slots = assigned.map { (triple, lane) ->
            val (span, s, e) = triple
            val startCol = ChronoUnit.DAYS.between(weekStart, s).toInt().coerceIn(0, 6)
            val endCol = ChronoUnit.DAYS.between(weekStart, e).toInt().coerceIn(startCol, 6)
            MonthWeekSpanSlot(
                span = span,
                startCol = startCol,
                endCol = endCol,
                leftConnected = s.isAfter(span.rawStartDate),
                rightConnected = e.isBefore(span.rawEndDate),
                laneIndex = lane,
            )
        }
        return slots to laneCount
    }

    /**
     * NextTodo-style selected-day agenda with strict parent-child hierarchy:
     * - Top-level rows are ALWAYS root tasks (`parentId == null`); subtasks are nested under their root
     *   in [DayAgendaEntry.subtasks] with outline numbers and depth, never side-by-side with main tasks.
     * - Overdue: only when date == today; incomplete root tasks whose endDate < today.
     * - Scheduled: incomplete root tasks covering [date] (or having active subtasks covering [date]),
     *   plus future repeat occurrences falling on [date].
     * - Completed: completed root tasks covering [date] OR completed on [date] (deduped).
     */
    fun buildDayAgenda(
        date: LocalDate,
        allItems: List<TodoItem>,
        today: LocalDate,
        showCompleted: Boolean = true,
        zone: ZoneId = ZoneId.systemDefault(),
        includeFutureRepeats: Boolean = true,
    ): NextTodoDayAgenda {
        val byId = allItems.associateBy { it.id }
        val activeItems = allItems.filter { it.status != TaskStatus.ABANDONED }
        val roots = activeItems.filter { it.parentId == null }

        fun collectSubtasksForRoot(rootId: String, parentIsFutureRepeat: Boolean): List<DayAgendaSubtask> {
            val outline = TimeConstraintValidator.buildOutline(rootId, activeItems)
            if (outline.isEmpty()) return emptyList()
            return outline.mapNotNull { node ->
                val sub = node.item
                if (!showCompleted && sub.status == TaskStatus.COMPLETED && !parentIsFutureRepeat) {
                    return@mapNotNull null
                }
                val occs = if (sub.startAtMillis != null) {
                    repeatOccurrencesInRange(sub, date, date, includeFutureRepeats, zone)
                } else {
                    emptyList()
                }
                val matchesDate = sub.startAtMillis == null || occs.isNotEmpty() || parentIsFutureRepeat
                if (!matchesDate) return@mapNotNull null
                val occ = occs.firstOrNull()
                val isFuture = parentIsFutureRepeat || (occ?.isFutureRepeat == true)
                val isOverdue = !isFuture && sub.status == TaskStatus.ACTIVE && occ != null && occ.endDate.isBefore(today)
                DayAgendaSubtask(
                    item = sub,
                    depth = node.depth,
                    outlineNumber = node.numberLabel,
                    isOverdue = isOverdue,
                    isFutureRepeat = isFuture,
                )
            }
        }

        val overdue = if (date == today) {
            roots
                .filter { it.status == TaskStatus.ACTIVE && it.startAtMillis != null }
                .mapNotNull { root ->
                    val sDate = Instant.ofEpochMilli(root.startAtMillis!!).atZone(zone).toLocalDate()
                    val eDate = Instant.ofEpochMilli(root.endAtMillis ?: root.startAtMillis)
                        .atZone(zone)
                        .toLocalDate()
                        .let { if (it.isBefore(sDate)) sDate else it }
                    if (eDate.isBefore(today)) {
                        DayAgendaEntry(
                            item = root,
                            parentTitle = null,
                            colorHex = root.colorHex,
                            startDate = sDate,
                            endDate = eDate,
                            isMultiDay = eDate.isAfter(sDate),
                            isOverdue = true,
                            subtasks = collectSubtasksForRoot(root.id, parentIsFutureRepeat = false),
                        )
                    } else null
                }
                .sortedWith(
                    compareBy<DayAgendaEntry> { it.endDate }
                        .thenBy { it.item.startAtMillis ?: Long.MAX_VALUE }
                        .thenBy { it.item.id }
                )
        } else {
            emptyList()
        }

        val scheduledByRootId = LinkedHashMap<String, DayAgendaEntry>()
        roots
            .filter { it.startAtMillis != null }
            .forEach { root ->
                val occurrences = repeatOccurrencesInRange(root, date, date, includeFutureRepeats, zone)
                occurrences.forEach { occ ->
                    if (!occ.isFutureRepeat && root.status != TaskStatus.ACTIVE) return@forEach
                    scheduledByRootId.putIfAbsent(
                        root.id,
                        DayAgendaEntry(
                            item = root,
                            parentTitle = null,
                            colorHex = root.colorHex,
                            startDate = occ.startDate,
                            endDate = occ.endDate,
                            isMultiDay = occ.endDate.isAfter(occ.startDate),
                            isOverdue = !occ.isFutureRepeat && occ.endDate.isBefore(today),
                            isFutureRepeat = occ.isFutureRepeat,
                            subtasks = collectSubtasksForRoot(root.id, parentIsFutureRepeat = occ.isFutureRepeat),
                        ),
                    )
                }
            }

        // If a subtask is scheduled on [date] while its active root parent wasn't directly matched,
        // still group it under its root parent so subtasks never float alongside main tasks.
        activeItems
            .filter { it.parentId != null && it.startAtMillis != null }
            .forEach { sub ->
                val occs = repeatOccurrencesInRange(sub, date, date, includeFutureRepeats, zone)
                val matchingOcc = occs.firstOrNull { it.isFutureRepeat || sub.status == TaskStatus.ACTIVE } ?: return@forEach
                val root = resolveRootParent(sub, byId) ?: return@forEach
                if (root.status != TaskStatus.ACTIVE || root.id in scheduledByRootId) return@forEach
                val sDate = root.startAtMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
                val eDate = (root.endAtMillis ?: root.startAtMillis)?.let {
                    Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                }
                scheduledByRootId[root.id] = DayAgendaEntry(
                    item = root,
                    parentTitle = null,
                    colorHex = root.colorHex,
                    startDate = sDate,
                    endDate = eDate,
                    isMultiDay = sDate != null && eDate != null && eDate.isAfter(sDate),
                    isOverdue = !matchingOcc.isFutureRepeat && eDate != null && eDate.isBefore(today),
                    isFutureRepeat = matchingOcc.isFutureRepeat,
                    subtasks = collectSubtasksForRoot(root.id, parentIsFutureRepeat = matchingOcc.isFutureRepeat),
                )
            }

        val scheduled = scheduledByRootId.values.sortedWith(
            compareBy<DayAgendaEntry> { it.isFutureRepeat }
                .thenByDescending { it.isMultiDay }
                .thenBy { it.item.startAtMillis ?: Long.MAX_VALUE }
                .thenByDescending { it.item.priority.rank }
                .thenBy { it.item.sortOrder }
                .thenBy { it.item.id }
        )

        val completed = if (showCompleted) {
            val seen = HashSet<String>()
            roots
                .filter { it.status == TaskStatus.COMPLETED }
                .mapNotNull { root ->
                    val coversDate = if (root.startAtMillis != null) {
                        val sDate = Instant.ofEpochMilli(root.startAtMillis).atZone(zone).toLocalDate()
                        val eDate = Instant.ofEpochMilli(root.endAtMillis ?: root.startAtMillis)
                            .atZone(zone)
                            .toLocalDate()
                            .let { if (it.isBefore(sDate)) sDate else it }
                        !date.isBefore(sDate) && !date.isAfter(eDate)
                    } else false
                    val completedDate = root.completedAtMillis?.let {
                        Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                    }
                    if ((coversDate || completedDate == date) && seen.add(root.id)) {
                        val sDate = root.startAtMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
                        val eDate = (root.endAtMillis ?: root.startAtMillis)?.let {
                            Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                        }
                        DayAgendaEntry(
                            item = root,
                            parentTitle = null,
                            colorHex = root.colorHex,
                            startDate = sDate,
                            endDate = eDate,
                            isMultiDay = sDate != null && eDate != null && eDate.isAfter(sDate),
                            isOverdue = false,
                            subtasks = collectSubtasksForRoot(root.id, parentIsFutureRepeat = false),
                        )
                    } else null
                }
                .sortedWith(
                    compareByDescending<DayAgendaEntry> { it.item.completedAtMillis ?: it.item.updatedAtMillis }
                        .thenBy { it.item.id }
                )
        } else {
            emptyList()
        }

        return NextTodoDayAgenda(
            date = date,
            overdue = overdue,
            scheduled = scheduled,
            completed = completed,
        )
    }

    /**
     * NextTodo-style Timeline projection for an arbitrary contiguous list of [days] (e.g. 3-day or 7-day):
     * - Top fixed All-Day strip: tasks >= 24h, all-day tasks (00:00..00:00 or non-range 00:00..23:59),
     *   or untimed subtasks of timed parents.
     * - Bottom 24h timed grid: single-day timed tasks and < 24h cross-day tasks (split across their two days).
     * - Expands repeating tasks into future occurrences when [includeFutureRepeats] is true.
     */
    fun buildTimelineData(
        days: List<LocalDate>,
        allItems: List<TodoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
        includeFutureRepeats: Boolean = true,
        showCompleted: Boolean = true,
    ): TimelineWeekData {
        if (days.isEmpty()) {
            return TimelineWeekData(emptyList(), emptyList(), 0, emptyList())
        }
        val rangeStart = days.first()
        val rangeEnd = days.last()
        val byId = allItems.associateBy { it.id }
        val activeItems = allItems.filter { it.status != TaskStatus.ABANDONED }
        val byParent = activeItems.filter { it.parentId != null }.groupBy { it.parentId!! }
        val hasChildrenIds = byParent.keys

        fun hasScheduledDescendant(itemId: String, visited: MutableSet<String> = HashSet()): Boolean {
            if (!visited.add(itemId)) return false
            val children = byParent[itemId].orEmpty()
            for (c in children) {
                if (c.startAtMillis != null) return true
                if (hasScheduledDescendant(c.id, visited)) return true
            }
            return false
        }

        // Plan A (leaf delegation):
        // - Root tasks with children are shown in the top horizontal parent strip.
        // - Mid-level containers (child/grandchild...) that have scheduled descendants delegate to
        //   those descendants so intermediate levels never overlap side-by-side in the 24h grid.
        val displayItems = activeItems.filter { item ->
            val isRootWithChildren = item.parentId == null && item.id in hasChildrenIds
            if (isRootWithChildren) {
                false
            } else {
                !hasScheduledDescendant(item.id)
            }
        }

        val rawAllDay = mutableListOf<WeekStripEntry>()
        val rawTimed = mutableListOf<WeekChildBlock>()
        val twentyFourHoursMs = 24L * 60L * 60L * 1000L

        // Always include scheduled root parent tasks that have children in the top horizontal strip,
        // just like Month view bars, so users can quickly drag/resize parent task spans in Week Schedule.
        activeItems
            .filter { it.parentId == null && it.id in hasChildrenIds && it.startAtMillis != null }
            .forEach { parent ->
                repeatOccurrencesInRange(parent, rangeStart, rangeEnd, includeFutureRepeats, zone).forEach { occ ->
                    if (!occ.isFutureRepeat && !showCompleted && parent.status == TaskStatus.COMPLETED) {
                        return@forEach
                    }
                    rawAllDay.add(
                        WeekStripEntry(
                            item = parent,
                            parentId = parent.id,
                            parentTitle = null,
                            rootColorHex = parent.colorHex,
                            startDate = maxDate(occ.startDate, rangeStart),
                            endDate = minDate(occ.endDate, rangeEnd),
                            continuesFromPrevWeek = occ.startDate.isBefore(rangeStart),
                            continuesToNextWeek = occ.endDate.isAfter(rangeEnd),
                            isCrossDay = occ.endDate.isAfter(occ.startDate),
                            isUntimed = false,
                            isFutureRepeat = occ.isFutureRepeat,
                        )
                    )
                }
            }

        displayItems.forEach { item ->
            val rootParent = resolveRootParent(item, byId)
            val rootColor = rootParent?.colorHex ?: item.colorHex
            val rootParentId = if (item.parentId != null) (rootParent?.id ?: item.parentId) else item.id
            val parentTitle = TodayTaskProjection.ancestorPath(item, byId)

            val startMillis = item.startAtMillis
            if (startMillis != null) {
                repeatOccurrencesInRange(item, rangeStart, rangeEnd, includeFutureRepeats, zone).forEach { occ ->
                    if (!occ.isFutureRepeat && !showCompleted && item.status == TaskStatus.COMPLETED) {
                        return@forEach
                    }
                    val sZdt = Instant.ofEpochMilli(occ.startMillis).atZone(zone)
                    val eZdt = Instant.ofEpochMilli(occ.endMillis).atZone(zone)
                    val sDate = occ.startDate
                    val effectiveEndDate = occ.endDate
                    val eDateRaw = eZdt.toLocalDate().let { if (it.isBefore(sDate)) sDate else it }
                    val durationMs = (occ.endMillis - occ.startMillis).coerceAtLeast(0L)
                    val sMin = sZdt.toLocalTime().toMinuteOfDay()
                    val eMin = eZdt.toLocalTime().toMinuteOfDay()
                    val isMidnightAllDay = sMin == 0 && eMin == 0 && (durationMs == 0L || effectiveEndDate.isAfter(sDate))
                    val isNonRangeFullDay = !item.isRangeMode && sMin == 0 && eMin == 23 * 60 + 59 && effectiveEndDate == sDate
                    val goesToAllDay = durationMs >= twentyFourHoursMs || isMidnightAllDay || isNonRangeFullDay

                    if (goesToAllDay) {
                        rawAllDay.add(
                            WeekStripEntry(
                                item = item,
                                parentId = rootParentId,
                                parentTitle = parentTitle,
                                rootColorHex = rootColor,
                                startDate = maxDate(sDate, rangeStart),
                                endDate = minDate(effectiveEndDate, rangeEnd),
                                continuesFromPrevWeek = sDate.isBefore(rangeStart),
                                continuesToNextWeek = effectiveEndDate.isAfter(rangeEnd),
                                isCrossDay = effectiveEndDate.isAfter(sDate),
                                isUntimed = (isMidnightAllDay && durationMs == 0L) || isNonRangeFullDay,
                                isFutureRepeat = occ.isFutureRepeat,
                            )
                        )
                    } else {
                        var cur = maxDate(sDate, rangeStart)
                        val last = minDate(effectiveEndDate, rangeEnd)
                        while (!cur.isAfter(last)) {
                            val startMin = if (cur == sDate) sMin else 0
                            val endMinRaw = if (cur == effectiveEndDate && eDateRaw == effectiveEndDate) {
                                eMin
                            } else {
                                24 * 60
                            }
                            val endMin = if (endMinRaw > startMin) {
                                endMinRaw.coerceAtMost(24 * 60)
                            } else {
                                (startMin + 15).coerceAtMost(24 * 60)
                            }
                            rawTimed.add(
                                WeekChildBlock(
                                    childItem = item,
                                    parentId = rootParentId,
                                    date = cur,
                                    colorHex = rootColor,
                                    startMinuteOfDay = startMin,
                                    endMinuteOfDay = endMin,
                                    continuesFromPrevDay = cur.isAfter(sDate),
                                    continuesToNextDay = cur.isBefore(effectiveEndDate),
                                    parentTitle = parentTitle,
                                    isFutureRepeat = occ.isFutureRepeat,
                                )
                            )
                            cur = cur.plusDays(1)
                        }
                    }
                }
            } else if (item.parentId != null) {
                if (!showCompleted && item.status == TaskStatus.COMPLETED) return@forEach
                if (rootParent != null && rootParent.status != TaskStatus.ABANDONED) {
                    val parentRange = dateRangeInWeek(rootParent, rangeStart, rangeEnd, zone) ?: return@forEach
                    rawAllDay.add(
                        WeekStripEntry(
                            item = item,
                            parentId = rootParent.id,
                            parentTitle = rootParent.title,
                            rootColorHex = rootParent.colorHex,
                            startDate = parentRange.clippedStart,
                            endDate = parentRange.clippedEnd,
                            continuesFromPrevWeek = parentRange.continuesFromPrevWeek,
                            continuesToNextWeek = parentRange.continuesToNextWeek,
                            isCrossDay = parentRange.rawEnd.isAfter(parentRange.rawStart),
                            isUntimed = true,
                        )
                    )
                }
            }
        }

        val (assignedAllDay, allDayLaneCount) = assignHorizontalLanes(
            items = rawAllDay,
            startOf = { it.startDate },
            endOf = { it.endDate },
            sortOrderOf = { it.item.sortOrder },
            idOf = { it.item.id },
        )
        val finalAllDay = assignedAllDay.map { (entry, lane) ->
            entry.copy(laneIndex = lane, laneCount = allDayLaneCount)
        }

        return TimelineWeekData(
            days = days,
            allDayEntries = finalAllDay,
            allDayLaneCount = if (finalAllDay.isEmpty()) 0 else allDayLaneCount,
            timedBlocks = assignColumnsPerDay(rawTimed),
        )
    }

    /**
     * NextTodo-style overlap compression when a day column is too narrow for all parallel blocks.
     * - Blocks in clusters with columnCount <= [maxVisibleCols] are kept verbatim.
     * - When columnCount > [maxVisibleCols]:
     *   - If [maxVisibleCols] <= 1: entire overlapping cluster merges into one [MergedBlockCluster].
     *   - Otherwise: columns 0..(maxVisibleCols - 2) stay individual draggable blocks, and columns >= maxVisibleCols - 1
     *     merge into one [MergedBlockCluster] in the last column.
     */
    fun clusterDayBlocksForWidth(
        dayBlocks: List<WeekChildBlock>,
        maxVisibleCols: Int,
    ): Pair<List<WeekChildBlock>, List<MergedBlockCluster>> {
        if (dayBlocks.isEmpty()) return emptyList<WeekChildBlock>() to emptyList()
        val cap = maxVisibleCols.coerceAtLeast(1)
        val sorted = dayBlocks.sortedWith(
            compareBy<WeekChildBlock> { it.startMinuteOfDay }
                .thenByDescending { it.endMinuteOfDay }
                .thenBy { it.childItem.id }
        )

        val visibleBlocks = mutableListOf<WeekChildBlock>()
        val mergedClusters = mutableListOf<MergedBlockCluster>()

        var idx = 0
        while (idx < sorted.size) {
            val cluster = mutableListOf<WeekChildBlock>()
            var clusterEnd = sorted[idx].endMinuteOfDay
            cluster.add(sorted[idx])
            idx++
            while (idx < sorted.size && sorted[idx].startMinuteOfDay < clusterEnd) {
                val next = sorted[idx]
                cluster.add(next)
                if (next.endMinuteOfDay > clusterEnd) clusterEnd = next.endMinuteOfDay
                idx++
            }

            val totalCols = cluster.maxOf { it.columnCount }.coerceAtLeast(1)
            if (totalCols <= cap) {
                visibleBlocks.addAll(cluster)
            } else if (cap == 1) {
                mergedClusters.add(
                    MergedBlockCluster(
                        date = cluster.first().date,
                        startMinuteOfDay = cluster.minOf { it.startMinuteOfDay },
                        endMinuteOfDay = cluster.maxOf { it.endMinuteOfDay },
                        columnIndex = 0,
                        columnCount = 1,
                        blocks = cluster,
                        primaryColorHex = cluster.first().colorHex,
                    )
                )
            } else {
                val keepLimit = cap - 1
                val kept = cluster.filter { it.columnIndex < keepLimit }
                val overflow = cluster.filter { it.columnIndex >= keepLimit }
                kept.forEach { b ->
                    visibleBlocks.add(b.copy(columnCount = cap))
                }
                if (overflow.size == 1) {
                    visibleBlocks.add(overflow.first().copy(columnIndex = keepLimit, columnCount = cap))
                } else if (overflow.size > 1) {
                    mergedClusters.add(
                        MergedBlockCluster(
                            date = overflow.first().date,
                            startMinuteOfDay = overflow.minOf { it.startMinuteOfDay },
                            endMinuteOfDay = overflow.maxOf { it.endMinuteOfDay },
                            columnIndex = keepLimit,
                            columnCount = cap,
                            blocks = overflow,
                            primaryColorHex = overflow.first().colorHex,
                        )
                    )
                }
            }
        }
        return visibleBlocks to mergedClusters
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

    internal data class ProjectedOccurrence(
        val startMillis: Long,
        val endMillis: Long,
        val startDate: LocalDate,
        val endDate: LocalDate,
        val isFutureRepeat: Boolean,
    )

    /**
     * Expands an item into its base occurrence plus future repeat occurrences intersecting [rangeStart..rangeEnd].
     */
    internal fun repeatOccurrencesInRange(
        item: TodoItem,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        includeFutureRepeats: Boolean,
        zone: ZoneId,
    ): List<ProjectedOccurrence> {
        val baseStartMillis = item.startAtMillis ?: return emptyList()
        val baseEndMillis = (item.endAtMillis ?: baseStartMillis).coerceAtLeast(baseStartMillis)
        val durationMs = baseEndMillis - baseStartMillis
        val baseStartZdt = Instant.ofEpochMilli(baseStartMillis).atZone(zone)
        val baseEndZdt = Instant.ofEpochMilli(baseEndMillis).atZone(zone)
        val baseStartDate = baseStartZdt.toLocalDate()
        val baseEndDate = effectiveEndDate(baseStartDate, baseEndZdt)

        val result = mutableListOf<ProjectedOccurrence>()
        if (!baseEndDate.isBefore(rangeStart) && !baseStartDate.isAfter(rangeEnd)) {
            result.add(
                ProjectedOccurrence(
                    startMillis = baseStartMillis,
                    endMillis = baseEndMillis,
                    startDate = baseStartDate,
                    endDate = baseEndDate,
                    isFutureRepeat = false,
                )
            )
        }

        if (!includeFutureRepeats || item.repeatRule == RepeatRule.NONE) {
            return result
        }

        val initialStep = if (baseEndDate.isBefore(rangeStart)) {
            val rawStep = when (item.repeatRule) {
                RepeatRule.DAILY -> ChronoUnit.DAYS.between(baseEndDate, rangeStart)
                RepeatRule.WEEKLY -> ChronoUnit.DAYS.between(baseEndDate, rangeStart) / 7L
                RepeatRule.MONTHLY -> ChronoUnit.MONTHS.between(YearMonth.from(baseEndDate), YearMonth.from(rangeStart))
                RepeatRule.YEARLY -> (rangeStart.year - baseEndDate.year).toLong()
                RepeatRule.NONE -> 1L
            }
            (rawStep - 1L).coerceAtLeast(1L)
        } else {
            1L
        }

        var step = initialStep
        var emitted = 0
        while (emitted < 400) {
            val occStartZdt = when (item.repeatRule) {
                RepeatRule.DAILY -> baseStartZdt.plusDays(step)
                RepeatRule.WEEKLY -> baseStartZdt.plusWeeks(step)
                RepeatRule.MONTHLY -> baseStartZdt.plusMonths(step)
                RepeatRule.YEARLY -> baseStartZdt.plusYears(step)
                RepeatRule.NONE -> break
            }
            val occStartDate = occStartZdt.toLocalDate()
            if (occStartDate.isAfter(rangeEnd)) break
            val occStartMillis = occStartZdt.toInstant().toEpochMilli()
            val occEndMillis = occStartMillis + durationMs
            val occEndZdt = Instant.ofEpochMilli(occEndMillis).atZone(zone)
            val occEndDate = effectiveEndDate(occStartDate, occEndZdt)
            if (!occEndDate.isBefore(rangeStart)) {
                result.add(
                    ProjectedOccurrence(
                        startMillis = occStartMillis,
                        endMillis = occEndMillis,
                        startDate = occStartDate,
                        endDate = occEndDate,
                        isFutureRepeat = true,
                    )
                )
                emitted++
            }
            step++
        }
        return result
    }

    private fun effectiveEndDate(startDate: LocalDate, endZdt: java.time.ZonedDateTime): LocalDate {
        val rawEnd = endZdt.toLocalDate().let { if (it.isBefore(startDate)) startDate else it }
        return if (rawEnd.isAfter(startDate) && endZdt.toLocalTime().toMinuteOfDay() == 0) {
            rawEnd.minusDays(1)
        } else {
            rawEnd
        }
    }

    private fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute
    private fun maxDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isAfter(b)) a else b
    private fun minDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isBefore(b)) a else b
}
