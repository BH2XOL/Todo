package com.bh2xol.todo.feature.todo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NextWeek
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.RepeatRule
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class DateSelectionResult(
    val startAtMillis: Long?,
    val endAtMillis: Long?,
    val isRangeMode: Boolean,
    val reminderAtMillis: Long?,
    val repeatRule: RepeatRule,
)

/**
 * Quick date menu shown from swipe / quick-date actions:
 * Today, Tomorrow, Next Monday, Skip Week, Custom Detailed Picker, Clear Date.
 * Preserves existing repeat rule and shifts any existing reminder time onto the newly picked date.
 */
@Composable
fun QuickDateActionDialog(
    initialReminderMillis: Long? = null,
    initialRepeat: RepeatRule = RepeatRule.NONE,
    onDismiss: () -> Unit,
    onApplyQuick: (DateSelectionResult) -> Unit,
    onOpenDetailedPicker: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val tomorrow = today.plusDays(1)
    val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
    val nextWeek = today.plusWeeks(1)
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MM-dd EEE", Locale.getDefault()) }

    fun quickResultFor(date: LocalDate): DateSelectionResult {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        val shiftedReminder = initialReminderMillis?.let { reminderMs ->
            val localTime = Instant.ofEpochMilli(reminderMs).atZone(zone).toLocalTime()
            date.atTime(localTime).atZone(zone).toInstant().toEpochMilli()
        }
        return DateSelectionResult(
            startAtMillis = start,
            endAtMillis = end,
            isRangeMode = false,
            reminderAtMillis = shiftedReminder,
            repeatRule = initialRepeat,
        )
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("action.set_date", "日期"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        QuickDateActionRow(
                            icon = Icons.Rounded.Today,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = tr("date.today", "今天"),
                            subtitle = today.format(shortDateFmt),
                            showDivider = true,
                        ) {
                            onApplyQuick(quickResultFor(today))
                            onDismiss()
                        }
                        QuickDateActionRow(
                            icon = Icons.Rounded.WbSunny,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            title = tr("date.tomorrow", "明天"),
                            subtitle = tomorrow.format(shortDateFmt),
                            showDivider = true,
                        ) {
                            onApplyQuick(quickResultFor(tomorrow))
                            onDismiss()
                        }
                        QuickDateActionRow(
                            icon = Icons.Rounded.DateRange,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            title = tr("date.next_monday", "下周一"),
                            subtitle = nextMonday.format(shortDateFmt),
                            showDivider = true,
                        ) {
                            onApplyQuick(quickResultFor(nextMonday))
                            onDismiss()
                        }
                        QuickDateActionRow(
                            icon = Icons.Rounded.NextWeek,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = tr("date.skip_week", "推迟一周"),
                            subtitle = nextWeek.format(shortDateFmt),
                            showDivider = false,
                        ) {
                            onApplyQuick(quickResultFor(nextWeek))
                            onDismiss()
                        }
                    }
                }

                Spacer(Modifier.height(AppSpacing.xs))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        QuickDateActionRow(
                            icon = Icons.Rounded.CalendarMonth,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = tr("date.pick_date", "自定义时间"),
                            subtitle = null,
                            trailingIcon = Icons.Rounded.ChevronRight,
                            showDivider = true,
                        ) {
                            onDismiss()
                            onOpenDetailedPicker()
                        }
                        QuickDateActionRow(
                            icon = Icons.Rounded.Clear,
                            iconTint = MaterialTheme.colorScheme.error,
                            title = tr("date.clear", "清除日期"),
                            titleColor = MaterialTheme.colorScheme.error,
                            subtitle = null,
                            showDivider = false,
                        ) {
                            onApplyQuick(DateSelectionResult(null, null, false, null, RepeatRule.NONE))
                            onDismiss()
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

@Composable
private fun QuickDateActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingIcon: ImageVector? = null,
    showDivider: Boolean = false,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = AppSpacing.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.md),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
        }
    }
}

private enum class EditingTimeTarget {
    NONE,
    START,
    END,
}

/**
 * Full date / time-range picker dialog:
 * - Top segmented mode switch: Date vs Time Range
 * - Scrollable content: month calendar grid (respecting firstDayOfWeek),
 *   interactive hour + minute time pickers (start & end), reminder toggle, repeat rule
 * - Bottom: bottom-left Clear, bottom-right Cancel + Confirm
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailedDatePickerDialog(
    initialStartMillis: Long?,
    initialEndMillis: Long?,
    initialRangeMode: Boolean,
    initialReminderMillis: Long?,
    initialRepeat: RepeatRule,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    use24Hour: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (DateSelectionResult) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val today = remember { LocalDate.now(zone) }
    val initStartDate = initialStartMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: today
    val initEndDate = initialEndMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: initStartDate
    val initStartTime = initialStartMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
        ?: initialReminderMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
        ?: LocalTime.of(9, 0)
    val initEndTime = initialEndMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
        ?: LocalTime.of(18, 0)

    var isRangeMode by remember { mutableStateOf(initialRangeMode) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(initStartDate)) }
    var startDate by remember { mutableStateOf(initStartDate) }
    var endDate by remember { mutableStateOf(if (initEndDate.isBefore(initStartDate)) initStartDate else initEndDate) }
    var startHour by remember { mutableIntStateOf(initStartTime.hour) }
    var startMin by remember { mutableIntStateOf(initStartTime.minute) }
    var endHour by remember { mutableIntStateOf(initEndTime.hour) }
    var endMin by remember { mutableIntStateOf(initEndTime.minute) }
    var editingTime by remember { mutableStateOf(EditingTimeTarget.NONE) }
    var enableReminder by remember { mutableStateOf(initialReminderMillis != null) }
    var repeatRule by remember { mutableStateOf(initialRepeat) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            ModeSegmentedPill(
                isRangeMode = isRangeMode,
                dateLabel = tr("date.mode_date", "日期"),
                rangeLabel = tr("date.mode_range", "时间段"),
                onSelectRange = { range ->
                    isRangeMode = range
                    if (!range && editingTime == EditingTimeTarget.END) {
                        editingTime = EditingTimeTarget.NONE
                    }
                },
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                // Month navigation + Calendar grid card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${visibleMonth.year}年${visibleMonth.monthValue}月",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (visibleMonth != YearMonth.from(today)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { visibleMonth = YearMonth.from(today) },
                                    ) {
                                        Text(
                                            text = tr("date.today", "今天"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        MonthMiniGrid(
                            month = visibleMonth,
                            today = today,
                            startDate = startDate,
                            endDate = if (isRangeMode) endDate else startDate,
                            firstDayOfWeek = firstDayOfWeek,
                            onPickDate = { picked ->
                                if (!isRangeMode) {
                                    startDate = picked
                                    endDate = picked
                                } else {
                                    if (picked.isBefore(startDate) || endDate != startDate) {
                                        startDate = picked
                                        endDate = picked
                                    } else {
                                        endDate = picked
                                    }
                                }
                            },
                        )
                    }
                }

                // Time selection card (supports real Hour + Minute editing for Start & End)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (isRangeMode) {
                                        "${tr("date.start_time", "开始时间")} / ${tr("date.end_time", "结束时间")}"
                                    } else {
                                        tr("date.time", "时间")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (!isRangeMode) {
                                TimePillButton(
                                    label = AppTimeFormatter.formatHourMinute(startHour, startMin, use24Hour),
                                    active = editingTime == EditingTimeTarget.START,
                                    onClick = {
                                        editingTime = if (editingTime == EditingTimeTarget.START) {
                                            EditingTimeTarget.NONE
                                        } else {
                                            EditingTimeTarget.START
                                        }
                                    },
                                )
                            }
                        }

                        if (isRangeMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TimePillButton(
                                    label = AppTimeFormatter.formatHourMinute(startHour, startMin, use24Hour),
                                    prefix = tr("date.start_time", "开始时间"),
                                    active = editingTime == EditingTimeTarget.START,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        editingTime = if (editingTime == EditingTimeTarget.START) {
                                            EditingTimeTarget.NONE
                                        } else {
                                            EditingTimeTarget.START
                                        }
                                    },
                                )
                                Text(
                                    text = "→",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TimePillButton(
                                    label = AppTimeFormatter.formatHourMinute(endHour, endMin, use24Hour),
                                    prefix = tr("date.end_time", "结束时间"),
                                    active = editingTime == EditingTimeTarget.END,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        editingTime = if (editingTime == EditingTimeTarget.END) {
                                            EditingTimeTarget.NONE
                                        } else {
                                            EditingTimeTarget.END
                                        }
                                    },
                                )
                            }
                        }

                        AnimatedVisibility(visible = editingTime != EditingTimeTarget.NONE) {
                            val isStart = editingTime == EditingTimeTarget.START
                            val currentHour = if (isStart) startHour else endHour
                            val currentMin = if (isStart) startMin else endMin
                            CompactTimeAdjuster(
                                title = if (isRangeMode) {
                                    if (isStart) tr("date.start_time", "开始时间") else tr("date.end_time", "结束时间")
                                } else {
                                    null
                                },
                                hour = currentHour,
                                minute = currentMin,
                                use24Hour = use24Hour,
                                onChangeHour = { newHour ->
                                    val wrapped = (newHour + 24) % 24
                                    if (isStart) startHour = wrapped else endHour = wrapped
                                },
                                onChangeMinute = { newMin ->
                                    val wrapped = (newMin + 60) % 60
                                    if (isStart) startMin = wrapped else endMin = wrapped
                                },
                            )
                        }
                    }
                }

                // Reminder + Repeat card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (enableReminder) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = tr("date.reminder", "到点提醒"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Switch(
                                checked = enableReminder,
                                onCheckedChange = { enableReminder = it },
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = AppSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventRepeat,
                                contentDescription = null,
                                tint = if (repeatRule != RepeatRule.NONE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = tr("date.repeat", "重复"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            listOf(
                                RepeatRule.NONE to tr("date.repeat_none", "不重复"),
                                RepeatRule.DAILY to tr("date.repeat_daily", "每天"),
                                RepeatRule.WEEKLY to tr("date.repeat_weekly", "每周"),
                                RepeatRule.MONTHLY to tr("date.repeat_monthly", "每月"),
                                RepeatRule.YEARLY to tr("date.repeat_yearly", "每年"),
                            ).forEach { (rule, label) ->
                                FilterChip(
                                    selected = repeatRule == rule,
                                    onClick = { repeatRule = rule },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        onConfirm(DateSelectionResult(null, null, false, null, RepeatRule.NONE))
                        onDismiss()
                    },
                ) {
                    Text(
                        text = tr("action.clear", "清除"),
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    TextButton(onClick = onDismiss) {
                        Text(tr("action.cancel", "取消"))
                    }
                    TextButton(
                        onClick = {
                            val sMillis = startDate.atTime(startHour, startMin).atZone(zone).toInstant().toEpochMilli()
                            val rawEnd = if (isRangeMode) {
                                endDate.atTime(endHour, endMin).atZone(zone).toInstant().toEpochMilli()
                            } else {
                                startDate.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
                            }
                            val eMillis = maxOf(sMillis, rawEnd)
                            onConfirm(
                                DateSelectionResult(
                                    startAtMillis = sMillis,
                                    endAtMillis = eMillis,
                                    isRangeMode = isRangeMode,
                                    reminderAtMillis = if (enableReminder) sMillis else null,
                                    repeatRule = repeatRule,
                                ),
                            )
                            onDismiss()
                        },
                    ) {
                        Text(
                            text = tr("action.confirm", "确定"),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ModeSegmentedPill(
    isRangeMode: Boolean,
    dateLabel: String,
    rangeLabel: String,
    onSelectRange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(false to dateLabel, true to rangeLabel).forEach { (rangeOption, label) ->
                val selected = isRangeMode == rangeOption
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { onSelectRange(rangeOption) },
                    shape = RoundedCornerShape(11.dp),
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    tonalElevation = if (selected) 1.dp else 0.dp,
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(vertical = 8.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TimePillButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
) {
    val bgColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!prefix.isNullOrBlank()) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompactTimeAdjuster(
    title: String?,
    hour: Int,
    minute: Int,
    use24Hour: Boolean,
    onChangeHour: (Int) -> Unit,
    onChangeMinute: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = AppTimeFormatter.formatHourMinute(hour, minute, use24Hour),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Hour & Minute steppers side by side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Hour stepper
                StepperBox(
                    valueText = "%02d".format(hour),
                    onDecrement = { onChangeHour(hour - 1) },
                    onIncrement = { onChangeHour(hour + 1) },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = ":",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Minute stepper (+/- 1m)
                StepperBox(
                    valueText = "%02d".format(minute),
                    onDecrement = { onChangeMinute(minute - 1) },
                    onIncrement = { onChangeMinute(minute + 1) },
                    modifier = Modifier.weight(1f),
                )
            }

            // Quick minute presets + +/-5m nudge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuickMinuteChip(
                    label = "-5m",
                    selected = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onChangeMinute(minute - 5) },
                )
                listOf(0, 15, 30, 45).forEach { preset ->
                    QuickMinuteChip(
                        label = ":%02d".format(preset),
                        selected = minute == preset,
                        modifier = Modifier.weight(1f),
                        onClick = { onChangeMinute(preset) },
                    )
                }
                QuickMinuteChip(
                    label = "+5m",
                    selected = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onChangeMinute(minute + 5) },
                )
            }
        }
    }
}

@Composable
private fun StepperBox(
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RepeatStepperIconButton(
                icon = Icons.Rounded.Remove,
                onStep = onDecrement,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            RepeatStepperIconButton(
                icon = Icons.Rounded.Add,
                onStep = onIncrement,
            )
        }
    }
}

@Composable
private fun RepeatStepperIconButton(
    icon: ImageVector,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val latestOnStep by rememberUpdatedState(onStep)
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(
                if (pressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestOnStep()
                    val repeatJob = scope.launch {
                        delay(350L)
                        var ticks = 0
                        while (true) {
                            latestOnStep()
                            ticks++
                            delay(if (ticks < 8) 140L else 55L)
                        }
                    }
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        repeatJob.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (pressed) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun QuickMinuteChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(vertical = 5.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun MonthMiniGrid(
    month: YearMonth,
    today: LocalDate,
    startDate: LocalDate,
    endDate: LocalDate,
    firstDayOfWeek: DayOfWeek,
    onPickDate: (LocalDate) -> Unit,
) {
    val locale = Locale.getDefault()
    val orderedDays = remember(firstDayOfWeek) {
        List(7) { offset -> firstDayOfWeek.plus(offset.toLong()) }
    }
    val firstDay = month.atDay(1)
    val offset = (firstDay.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = month.lengthOfMonth()
    val totalCells = ((offset + days + 6) / 7) * 7
    val isMultiDayRange = startDate != endDate

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            orderedDays.forEach { dayOfWeek ->
                Text(
                    text = dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        for (row in 0 until totalCells / 7) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val idx = row * 7 + col - offset + 1
                    if (idx in 1..days) {
                        val date = month.atDay(idx)
                        val isStart = date == startDate
                        val isEnd = date == endDate
                        val isEndpoint = isStart || isEnd
                        val isInBetween = isMultiDayRange && date.isAfter(startDate) && date.isBefore(endDate)
                        val isToday = date == today

                        val rangeBgColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        val cellModifier = when {
                            isInBetween -> Modifier.background(rangeBgColor)
                            isMultiDayRange && isStart -> Modifier.background(
                                color = rangeBgColor,
                                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                            )
                            isMultiDayRange && isEnd -> Modifier.background(
                                color = rangeBgColor,
                                shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                            )
                            else -> Modifier
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .then(cellModifier)
                                .clickable { onPickDate(date) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            isEndpoint -> Modifier.background(MaterialTheme.colorScheme.primary)
                                            isToday -> Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                shape = CircleShape,
                                            )
                                            else -> Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = idx.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = when {
                                        isEndpoint -> FontWeight.SemiBold
                                        isToday -> FontWeight.SemiBold
                                        else -> FontWeight.Normal
                                    },
                                    color = when {
                                        isEndpoint -> MaterialTheme.colorScheme.onPrimary
                                        isInBetween -> MaterialTheme.colorScheme.primary
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                        )
                    }
                }
            }
        }
    }
}
