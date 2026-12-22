package com.bh2xol.todo.feature.pomodoro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.TodoItem
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.UUID

/**
 * Pomodoro Focus Mode screen:
 * - Default Focus countdown with center remaining time and outer circular ring shrinking with remaining ratio
 * - Selectable linked Todo task
 * - Top-right Statistics button opening Focus Time, Task Breakdown, Y/M/D summary, Annual Heatmap, and Y/M/W Trend Bar Chart
 */
@Composable
fun PomodoroScreen(
    allItems: List<TodoItem>,
    sessions: List<PomodoroSession>,
    preselectedTaskId: String?,
    onRecordSession: (PomodoroSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focusMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember(focusMinutes) { mutableIntStateOf(focusMinutes * 60) }
    var isRunning by remember { mutableStateOf(false) }
    var startedAtMillis by remember { mutableStateOf<Long?>(null) }
    var linkedTaskId by remember(preselectedTaskId) { mutableStateOf(preselectedTaskId) }
    var showTaskPicker by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }

    val activeTasks = remember(allItems) { allItems.filter { !it.status.isDoneOrAbandoned } }
    val linkedTask = activeTasks.firstOrNull { it.id == linkedTaskId } ?: allItems.firstOrNull { it.id == linkedTaskId }

    LaunchedEffect(isRunning) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                isRunning = false
                val now = System.currentTimeMillis()
                onRecordSession(
                    PomodoroSession(
                        id = UUID.randomUUID().toString(),
                        taskId = linkedTaskId,
                        durationMinutes = focusMinutes,
                        startedAtMillis = startedAtMillis ?: (now - focusMinutes * 60_000L),
                        completedAtMillis = now,
                    )
                )
            }
        }
    }

    val totalSeconds = (focusMinutes * 60).coerceAtLeast(1)
    val sweepFraction = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("番茄钟 · 专注模式", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = { showStats = true }) {
                Icon(Icons.Default.BarChart, contentDescription = "专注统计")
            }
        }

        Spacer(Modifier.height(10.dp))

        // Task selector
        Box {
            OutlinedButton(onClick = { showTaskPicker = true }) {
                Text(linkedTask?.title ?: "选择关联任务（可选）")
            }
            DropdownMenu(expanded = showTaskPicker, onDismissRequest = { showTaskPicker = false }) {
                DropdownMenuItem(
                    text = { Text("不关联任务（自由专注）") },
                    onClick = {
                        linkedTaskId = null
                        showTaskPicker = false
                    },
                )
                activeTasks.take(20).forEach { task ->
                    DropdownMenuItem(
                        text = { Text(task.title) },
                        onClick = {
                            linkedTaskId = task.id
                            showTaskPicker = false
                        },
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Center countdown inside outer shrinking circle circumference
        Box(modifier = Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            val ringColor = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * sweepFraction,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val mins = remainingSeconds / 60
                val secs = remainingSeconds % 60
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isRunning) "专注中..." else "准备专注",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // Duration presets
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45, 60).forEach { mins ->
                FilterChip(
                    selected = focusMinutes == mins,
                    onClick = {
                        if (!isRunning) {
                            focusMinutes = mins
                            remainingSeconds = mins * 60
                        }
                    },
                    label = { Text("${mins}m") },
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    if (!isRunning && remainingSeconds == 0) {
                        remainingSeconds = focusMinutes * 60
                    }
                    if (!isRunning && startedAtMillis == null) {
                        startedAtMillis = System.currentTimeMillis()
                    }
                    isRunning = !isRunning
                },
            ) {
                Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isRunning) "暂停" else "开始专注")
            }

            OutlinedButton(
                onClick = {
                    isRunning = false
                    startedAtMillis = null
                    remainingSeconds = focusMinutes * 60
                },
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("重置")
            }
        }

        Spacer(Modifier.weight(1f))
    }

    if (showStats) {
        PomodoroStatsDialog(
            sessions = sessions,
            allItems = allItems,
            onDismiss = { showStats = false },
        )
    }
}

@Composable
private fun PomodoroStatsDialog(
    sessions: List<PomodoroSession>,
    allItems: List<TodoItem>,
    onDismiss: () -> Unit,
) {
    val today = LocalDate.now()
    var granularity by remember { mutableStateOf(TrendGranularity.WEEK) }
    val heatmap = remember(sessions, today.year) { PomodoroStats.yearlyHeatmap(today.year, sessions) }
    val bars = remember(granularity, sessions) { PomodoroStats.trendBars(granularity, sessions, today) }
    val taskSummaries = remember(sessions, allItems) { PomodoroStats.summarizeByTask(sessions, allItems) }

    val todayMinutes = heatmap[today] ?: 0
    val monthMinutes = heatmap.entries.filter { it.key.year == today.year && it.key.month == today.month }.sumOf { it.value }
    val yearMinutes = heatmap.values.sum()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("专注统计（年/月/日 · 热力图 · 趋势）") },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniCard("今日", "${todayMinutes}m", Modifier.weight(1f))
                        StatMiniCard("本月", "${monthMinutes}m", Modifier.weight(1f))
                        StatMiniCard("今年", "${yearMinutes}m", Modifier.weight(1f))
                    }
                }

                item {
                    Text("${today.year} 年度热力图（年记）", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    AnnualHeatmapGrid(year = today.year, dayMinutes = heatmap)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("趋势柱状图", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        SingleChoiceSegmentedButtonRow {
                            listOf(
                                TrendGranularity.WEEK to "周",
                                TrendGranularity.MONTH to "月",
                                TrendGranularity.YEAR to "年",
                            ).forEachIndexed { i, (g, label) ->
                                SegmentedButton(
                                    selected = granularity == g,
                                    onClick = { granularity = g },
                                    shape = SegmentedButtonDefaults.itemShape(i, 3),
                                ) { Text(label, fontSize = 11.sp) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TrendBarChart(bars = bars)
                }

                item {
                    Text("任务专注明细（共 ${sessions.size} 次）", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                items(taskSummaries) { summary ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(summary.title, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("${summary.totalMinutes} 分钟 (${summary.sessionCount}次)", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AnnualHeatmapGrid(year: Int, dayMinutes: Map<LocalDate, Int>) {
    val start = LocalDate.of(year, 1, 1)
    val totalDays = start.lengthOfYear()
    val weeks = (totalDays + 6) / 7
    val primary = MaterialTheme.colorScheme.primary
    val emptyBg = MaterialTheme.colorScheme.surfaceContainerHighest

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (w in 0 until weeks) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (d in 0 until 7) {
                    val dayIdx = w * 7 + d
                    if (dayIdx < totalDays) {
                        val date = start.plusDays(dayIdx.toLong())
                        val mins = dayMinutes[date] ?: 0
                        val color = when {
                            mins == 0 -> emptyBg
                            mins < 30 -> primary.copy(alpha = 0.35f)
                            mins < 90 -> primary.copy(alpha = 0.65f)
                            else -> primary
                        }
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(color),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendBarChart(bars: List<TrendBarPoint>) {
    val maxVal = (bars.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar ->
            val ratio = (bar.minutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.width(24.dp),
            ) {
                if (bar.minutes > 0) {
                    Text("${bar.minutes}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height((70f * ratio).coerceAtLeast(4f).dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (bar.minutes > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                )
                Spacer(Modifier.height(3.dp))
                Text(bar.label, fontSize = 9.sp, maxLines = 1)
            }
        }
    }
}
