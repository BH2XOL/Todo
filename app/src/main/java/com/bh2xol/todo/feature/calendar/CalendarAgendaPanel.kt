package com.bh2xol.todo.feature.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val AGENDA_HOLIDAY_REST = Color(0xFFDC2626)
private val AGENDA_HOLIDAY_WORK = Color(0xFFD97706)

/**
 * NextTodo-style 4-tier heatmap background color:
 * - Month cell: primaryContainer at 25% / 45% / 65% / 90%
 * - Year mini cell: primary at 30% / 50% / 70% / 100%
 */
internal fun heatmapCellColor(
    level: Int,
    primary: Color,
    primaryContainer: Color,
    isMiniYear: Boolean,
): Color {
    if (level <= 0) return Color.Transparent
    return if (isMiniYear) {
        when (level) {
            1 -> primary.copy(alpha = 0.30f)
            2 -> primary.copy(alpha = 0.50f)
            3 -> primary.copy(alpha = 0.72f)
            else -> primary
        }
    } else {
        when (level) {
            1 -> primaryContainer.copy(alpha = 0.30f)
            2 -> primaryContainer.copy(alpha = 0.52f)
            3 -> primaryContainer.copy(alpha = 0.72f)
            else -> primaryContainer.copy(alpha = 0.92f)
        }
    }
}

/**
 * NextTodo-style selected-day agenda panel:
 * Header: "M月D日 星期X · 农历… · 节气/节日 · 放假/补班" + quick-add button
 * Groups: Overdue (collapsible, only on today) / Scheduled / Completed
 */
@Composable
internal fun SelectedDayAgendaPanel(
    date: LocalDate,
    today: LocalDate,
    agenda: NextTodoDayAgenda,
    folders: List<TodoFolder>,
    use24Hour: Boolean,
    showLunarCalendar: Boolean,
    showHolidayBadges: Boolean,
    holidayBadge: HolidayBadge,
    onToggleComplete: (TodoItem) -> Unit,
    onInspectItem: (TodoItem) -> Unit,
    onQuickAddForDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folderNames = remember(folders) { folders.associate { it.id to it.name } }
    val chineseInfo = remember(date, showLunarCalendar) {
        if (showLunarCalendar) ChineseCalendarHelper.getDayInfo(date) else null
    }
    var overdueExpanded by remember { mutableStateOf(true) }
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        // Date title header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.sm, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${date.monthValue}月${date.dayOfMonth}日 ${fullWeekdayLabel(date.dayOfWeek)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                if (chineseInfo != null) {
                    Text(
                        text = chineseInfo.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chineseInfo.isSpecialLabel) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showHolidayBadges && holidayBadge != HolidayBadge.NONE) {
                    val isRest = holidayBadge == HolidayBadge.REST
                    Text(
                        text = if (isRest) "放假" else "补班",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isRest) AGENDA_HOLIDAY_REST else AGENDA_HOLIDAY_WORK,
                    )
                }
            }

            Surface(
                onClick = { onQuickAddForDate(date) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = tr("action.add", "添加"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

        if (agenda.isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tr("calendar.no_tasks_for_day", "这天无事项"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.xs, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (agenda.overdue.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { overdueExpanded = !overdueExpanded }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${tr("calendar.overdue", "已逾期")} · ${agenda.overdue.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Icon(
                            imageVector = if (overdueExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (overdueExpanded) {
                        agenda.overdue.forEach { entry ->
                            DayAgendaItemRow(
                                entry = entry,
                                folderName = folderNames[entry.item.folderId],
                                use24Hour = use24Hour,
                                onToggleComplete = onToggleComplete,
                                onInspectItem = onInspectItem,
                            )
                        }
                    }
                }

                if (agenda.scheduled.isNotEmpty()) {
                    Text(
                        text = "${tr("calendar.day_schedule", "日程")} · ${agenda.scheduled.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    agenda.scheduled.forEach { entry ->
                        DayAgendaItemRow(
                            entry = entry,
                            folderName = folderNames[entry.item.folderId],
                            use24Hour = use24Hour,
                            onToggleComplete = onToggleComplete,
                            onInspectItem = onInspectItem,
                        )
                    }
                }

                if (agenda.completed.isNotEmpty()) {
                    Text(
                        text = "${tr("calendar.day_completed", "已完成")} · ${agenda.completed.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    agenda.completed.forEach { entry ->
                        DayAgendaItemRow(
                            entry = entry,
                            folderName = folderNames[entry.item.folderId],
                            use24Hour = use24Hour,
                            onToggleComplete = onToggleComplete,
                            onInspectItem = onInspectItem,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayAgendaItemRow(
    entry: DayAgendaEntry,
    folderName: String?,
    use24Hour: Boolean,
    onToggleComplete: (TodoItem) -> Unit,
    onInspectItem: (TodoItem) -> Unit,
) {
    val item = entry.item
    val isDone = !entry.isFutureRepeat && item.status == TaskStatus.COMPLETED
    val accent = if (entry.isOverdue && !isDone) {
        MaterialTheme.colorScheme.error
    } else {
        accessibleAccentColor(entry.colorHex)
    }

    val timeLabel = remember(item.startAtMillis, item.endAtMillis, entry.isMultiDay, use24Hour) {
        val s = item.startAtMillis
        val e = item.endAtMillis
        val zone = ZoneId.systemDefault()
        when {
            s == null -> null
            entry.isMultiDay && entry.startDate != null && entry.endDate != null ->
                "${entry.startDate.monthValue}/${entry.startDate.dayOfMonth}–${entry.endDate.monthValue}/${entry.endDate.dayOfMonth}"
            e != null && e > s -> {
                val sz = Instant.ofEpochMilli(s).atZone(zone)
                val ez = Instant.ofEpochMilli(e).atZone(zone)
                "${AppTimeFormatter.formatHourMinute(sz.hour, sz.minute, use24Hour)}–${AppTimeFormatter.formatHourMinute(ez.hour, ez.minute, use24Hour)}"
            }
            else -> {
                val sz = Instant.ofEpochMilli(s).atZone(zone)
                AppTimeFormatter.formatHourMinute(sz.hour, sz.minute, use24Hour)
            }
        }
    }

    val subtitleParts = buildList {
        if (entry.isFutureRepeat) add(tr("calendar.future_repeat", "之后的一次"))
        if (!entry.parentTitle.isNullOrBlank()) add(entry.parentTitle)
        else if (!folderName.isNullOrBlank()) add(folderName)
        if (!timeLabel.isNullOrBlank()) add(timeLabel)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp)),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDone || entry.isFutureRepeat) 0.48f else 0.75f),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onInspectItem(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (isDone) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = accent.copy(alpha = when {
                                entry.isFutureRepeat -> 0.42f
                                isDone -> 0.55f
                                else -> 0.85f
                            }),
                            shape = CircleShape,
                        )
                        .then(
                            if (!entry.isFutureRepeat) Modifier.clickable { onToggleComplete(item) }
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isDone) FontWeight.Normal else FontWeight.Medium,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        } else if (entry.isOverdue) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Indented subtasks nested strictly underneath their parent main task
            if (entry.subtasks.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp, end = 10.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    entry.subtasks.forEach { sub ->
                        val subDone = !sub.isFutureRepeat && sub.item.status == TaskStatus.COMPLETED
                        val indentDp = (sub.depth.coerceIn(0, 3) * 14).dp
                        val subTime = remember(sub.item.startAtMillis, sub.item.endAtMillis, use24Hour) {
                            val s = sub.item.startAtMillis ?: return@remember null
                            val e = sub.item.endAtMillis
                            val zone = ZoneId.systemDefault()
                            val sz = Instant.ofEpochMilli(s).atZone(zone)
                            if (e != null && e > s) {
                                val ez = Instant.ofEpochMilli(e).atZone(zone)
                                "${AppTimeFormatter.formatHourMinute(sz.hour, sz.minute, use24Hour)}–${AppTimeFormatter.formatHourMinute(ez.hour, ez.minute, use24Hour)}"
                            } else {
                                AppTimeFormatter.formatHourMinute(sz.hour, sz.minute, use24Hour)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = indentDp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onInspectItem(sub.item) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(if (subDone) accent.copy(alpha = 0.2f) else Color.Transparent)
                                    .border(
                                        width = 1.2.dp,
                                        color = accent.copy(alpha = if (sub.isFutureRepeat) 0.35f else 0.7f),
                                        shape = CircleShape,
                                    )
                                    .then(
                                        if (!sub.isFutureRepeat) Modifier.clickable { onToggleComplete(sub.item) }
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (subDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                            Text(
                                text = sub.outlineNumber,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            )
                            Text(
                                text = sub.item.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (subDone) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textDecoration = if (subDone) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (!subTime.isNullOrBlank()) {
                                Text(
                                    text = subTime,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DayAgendaDialog(
    date: LocalDate,
    today: LocalDate,
    agenda: NextTodoDayAgenda,
    folders: List<TodoFolder>,
    use24Hour: Boolean,
    showLunarCalendar: Boolean,
    showHolidayBadges: Boolean,
    holidayBadge: HolidayBadge,
    onToggleComplete: (TodoItem) -> Unit,
    onInspectItem: (TodoItem) -> Unit,
    onQuickAddForDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        text = {
            SelectedDayAgendaPanel(
                date = date,
                today = today,
                agenda = agenda,
                folders = folders,
                use24Hour = use24Hour,
                showLunarCalendar = showLunarCalendar,
                showHolidayBadges = showHolidayBadges,
                holidayBadge = holidayBadge,
                onToggleComplete = onToggleComplete,
                onInspectItem = { item ->
                    onDismiss()
                    onInspectItem(item)
                },
                onQuickAddForDate = { d ->
                    onDismiss()
                    onQuickAddForDate(d)
                },
                modifier = Modifier.heightIn(max = 420.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("action.close", "关闭"))
            }
        },
    )
}

@Composable
internal fun MergedOverlapBlocksDialog(
    cluster: MergedBlockCluster,
    use24Hour: Boolean,
    onToggleComplete: (TodoItem) -> Unit,
    onInspectItem: (TodoItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val startH = cluster.startMinuteOfDay / 60
    val startM = cluster.startMinuteOfDay % 60
    val endH = (cluster.endMinuteOfDay / 60).coerceAtMost(24)
    val endM = cluster.endMinuteOfDay % 60
    val rangeText = "%02d:%02d–%02d:%02d".format(startH, startM, endH, endM)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "${cluster.date.monthValue}月${cluster.date.dayOfMonth}日 ${fullWeekdayLabel(cluster.date.dayOfWeek)} $rangeText",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                cluster.blocks.forEach { block ->
                    val item = block.childItem
                    val isDone = item.status == TaskStatus.COMPLETED
                    val accent = accessibleAccentColor(block.colorHex)
                    val bStart = "%02d:%02d".format(block.startMinuteOfDay / 60, block.startMinuteOfDay % 60)
                    val bEnd = "%02d:%02d".format((block.endMinuteOfDay / 60).coerceAtMost(24), block.endMinuteOfDay % 60)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onDismiss()
                                onInspectItem(item)
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (isDone) accent.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(1.5.dp, accent, CircleShape)
                                    .clickable { onToggleComplete(item) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        if (!block.parentTitle.isNullOrBlank()) {
                                            append(block.parentTitle)
                                            append(" · ")
                                        }
                                        append("$bStart–$bEnd")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("action.close", "关闭"))
            }
        },
    )
}

private fun fullWeekdayLabel(dow: DayOfWeek): String = when (dow) {
    DayOfWeek.MONDAY -> "星期一"
    DayOfWeek.TUESDAY -> "星期二"
    DayOfWeek.WEDNESDAY -> "星期三"
    DayOfWeek.THURSDAY -> "星期四"
    DayOfWeek.FRIDAY -> "星期五"
    DayOfWeek.SATURDAY -> "星期六"
    DayOfWeek.SUNDAY -> "星期日"
}
