package com.bh2xol.todo.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.RepeatRule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class DateSelectionResult(
    val startAtMillis: Long?,
    val endAtMillis: Long?,
    val isRangeMode: Boolean,
    val reminderAtMillis: Long?,
    val repeatRule: RepeatRule,
)

/**
 * Quick date menu shown from left-swipe "Set Date":
 * Today, Tomorrow, Next Monday, Select Date (opens full dialog), Skip Week, Clear Date.
 */
@Composable
fun QuickDateActionDialog(
    onDismiss: () -> Unit,
    onApplyQuick: (DateSelectionResult) -> Unit,
    onOpenDetailedPicker: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)

    fun dayRange(date: LocalDate): DateSelectionResult {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        return DateSelectionResult(start, end, isRangeMode = false, reminderAtMillis = null, repeatRule = RepeatRule.NONE)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置日期") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickDateRow("今天", today.toString()) {
                    onApplyQuick(dayRange(today))
                    onDismiss()
                }
                QuickDateRow("明天", today.plusDays(1).toString()) {
                    onApplyQuick(dayRange(today.plusDays(1)))
                    onDismiss()
                }
                val nextMon = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                QuickDateRow("下周一", nextMon.toString()) {
                    onApplyQuick(dayRange(nextMon))
                    onDismiss()
                }
                QuickDateRow("选择日期", "日期 / 时间段 / 提醒 / 重复") {
                    onDismiss()
                    onOpenDetailedPicker()
                }
                QuickDateRow("跳过此周", nextMon.plusWeeks(1).toString()) {
                    onApplyQuick(dayRange(nextMon.plusWeeks(1)))
                    onDismiss()
                }
                QuickDateRow("清除日期", "清空排期") {
                    onApplyQuick(DateSelectionResult(null, null, false, null, RepeatRule.NONE))
                    onDismiss()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
private fun QuickDateRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Full date / time-range picker dialog:
 * - Top tabs: Date Mode vs Time Range Mode
 * - Middle: calendar grid, start/end time, reminder toggle, repeat rule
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
    onDismiss: () -> Unit,
    onConfirm: (DateSelectionResult) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val initStartDate = initialStartMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: LocalDate.now(zone)
    val initEndDate = initialEndMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: initStartDate
    val initStartTime = initialStartMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() } ?: LocalTime.of(9, 0)
    val initEndTime = initialEndMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() } ?: LocalTime.of(18, 0)

    var isRangeMode by remember { mutableStateOf(initialRangeMode) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(initStartDate)) }
    var startDate by remember { mutableStateOf(initStartDate) }
    var endDate by remember { mutableStateOf(if (initEndDate.isBefore(initStartDate)) initStartDate else initEndDate) }
    var startHour by remember { mutableIntStateOf(initStartTime.hour) }
    var startMin by remember { mutableIntStateOf(initStartTime.minute) }
    var endHour by remember { mutableIntStateOf(initEndTime.hour) }
    var endMin by remember { mutableIntStateOf(initEndTime.minute) }
    var enableReminder by remember { mutableStateOf(initialReminderMillis != null) }
    var repeatRule by remember { mutableStateOf(initialRepeat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            TabRow(selectedTabIndex = if (isRangeMode) 1 else 0) {
                Tab(selected = !isRangeMode, onClick = { isRangeMode = false }, text = { Text("日期") })
                Tab(selected = isRangeMode, onClick = { isRangeMode = true }, text = { Text("时间段") })
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) { Text("‹ 上月") }
                    Text("${visibleMonth.year}年${visibleMonth.monthValue}月", fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) { Text("下月 ›") }
                }

                MonthMiniGrid(
                    month = visibleMonth,
                    startDate = startDate,
                    endDate = if (isRangeMode) endDate else startDate,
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

                // Time row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isRangeMode) "起止时间" else "时间", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) {
                            Text("%02d:%02d".format(startHour, startMin), fontSize = 12.sp)
                        }
                        if (isRangeMode) {
                            Text("~", modifier = Modifier.align(Alignment.CenterVertically))
                            OutlinedButton(onClick = { endHour = (endHour + 1) % 24 }) {
                                Text("%02d:%02d".format(endHour, endMin), fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Reminder row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("提醒（准点通知）", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = enableReminder, onCheckedChange = { enableReminder = it })
                }

                // Repeat row
                Text("重复", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        RepeatRule.NONE to "不重复",
                        RepeatRule.DAILY to "每天",
                        RepeatRule.WEEKLY to "每周",
                        RepeatRule.MONTHLY to "每月",
                        RepeatRule.YEARLY to "每年",
                    ).forEach { (rule, label) ->
                        FilterChip(
                            selected = repeatRule == rule,
                            onClick = { repeatRule = rule },
                            label = { Text(label, fontSize = 11.sp) },
                        )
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
                // Bottom-left Clear
                TextButton(
                    onClick = {
                        onConfirm(DateSelectionResult(null, null, false, null, RepeatRule.NONE))
                        onDismiss()
                    },
                ) {
                    Text("清除", color = MaterialTheme.colorScheme.error)
                }

                // Bottom-right Cancel + Confirm
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onDismiss) { Text("取消") }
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
                                )
                            )
                            onDismiss()
                        },
                    ) { Text("确定") }
                }
            }
        },
    )
}

@Composable
private fun MonthMiniGrid(
    month: YearMonth,
    startDate: LocalDate,
    endDate: LocalDate,
    onPickDate: (LocalDate) -> Unit,
) {
    val firstDay = month.atDay(1)
    val offset = (firstDay.dayOfWeek.value - 1) // Monday = 0
    val days = month.lengthOfMonth()
    val totalCells = ((offset + days + 6) / 7) * 7

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                Text(
                    text = d,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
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
                        val selected = !date.isBefore(startDate) && !date.isAfter(endDate)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                .clickable { onPickDate(date) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = idx.toString(),
                                fontSize = 12.sp,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(30.dp))
                    }
                }
            }
        }
    }
}
