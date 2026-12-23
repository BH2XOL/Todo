package com.bh2xol.todo.feature.habit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.HabitItem
import com.bh2xol.todo.core.model.HabitLog
import com.bh2xol.todo.core.theme.LocalIsDarkTheme
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun HabitScreen(
    habits: List<HabitItem>,
    logs: List<HabitLog>,
    onUpsertHabit: (HabitItem) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onToggleDay: (habitId: String, epochDay: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitItem?>(null) }
    var deletingHabit by remember { mutableStateOf<HabitItem?>(null) }

    val isCompactPhone = LocalIsCompactPhone.current
    val pagePad = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    val today = LocalDate.now()
    val todayEpoch = today.toEpochDay()
    val recentDays = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val weekStartEpoch = remember(today) { today.with(DayOfWeek.MONDAY).toEpochDay() }
    val weekEndEpoch = weekStartEpoch + 6L

    fun openCreate() {
        editingHabit = null
        showEditor = true
    }

    fun openEdit(habit: HabitItem) {
        editingHabit = habit
        showEditor = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pagePad),
    ) {
        AppPageHeader(
            title = tr("habit.title", "习惯"),
            hideTitleOnCompactPhone = true,
            actions = {
                FilledTonalButton(
                    onClick = ::openCreate,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(tr("habit.add", "新建习惯"))
                }
            },
        )

        if (habits.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AppEmptyState(
                    icon = Icons.Outlined.CheckCircle,
                    title = "还没有习惯",
                    subtitle = tr("habit.empty", "培养一个好习惯，从今天开始"),
                    action = {
                        FilledTonalButton(
                            onClick = ::openCreate,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("habit.add", "新建习惯"))
                        }
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                contentPadding = PaddingValues(bottom = AppSpacing.lg),
            ) {
                items(habits, key = { it.id }) { habit ->
                    val doneDays = remember(logs, habit.id) {
                        logs.filter { it.habitId == habit.id }.map { it.dateEpochDay }.toSet()
                    }
                    val streak = remember(todayEpoch, doneDays) {
                        HabitStats.computeStreak(todayEpoch, doneDays)
                    }
                    val weekCount = remember(weekStartEpoch, weekEndEpoch, doneDays) {
                        doneDays.count { it in weekStartEpoch..weekEndEpoch }
                    }
                    val completionRate = remember(habit, doneDays, todayEpoch) {
                        HabitStats.computeCompletionRate(habit, doneDays, today)
                    }
                    val loopScore = remember(habit, doneDays, todayEpoch) {
                        HabitStats.computeLoopScore(habit, doneDays, today)
                    }

                    HabitCard(
                        habit = habit,
                        recentDays = recentDays,
                        today = today,
                        todayEpoch = todayEpoch,
                        doneDays = doneDays,
                        weekCount = weekCount,
                        streak = streak,
                        completionRate = completionRate,
                        loopScore = loopScore,
                        onToggleDay = { epochDay -> onToggleDay(habit.id, epochDay) },
                        onEdit = { openEdit(habit) },
                        onDelete = { deletingHabit = habit },
                    )
                }
            }
        }
    }

    if (showEditor) {
        HabitEditorDialog(
            initial = editingHabit,
            existingCount = habits.size,
            onDismiss = {
                showEditor = false
                editingHabit = null
            },
            onConfirm = { updated ->
                onUpsertHabit(updated)
                showEditor = false
                editingHabit = null
            },
        )
    }

    deletingHabit?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deletingHabit = null },
            title = { Text("删除习惯") },
            text = { Text("确定要删除「${target.name}」吗？该操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteHabit(target.id)
                        deletingHabit = null
                    },
                ) {
                    Text(tr("action.delete", "删除"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingHabit = null }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitCard(
    habit: HabitItem,
    recentDays: List<LocalDate>,
    today: LocalDate,
    todayEpoch: Long,
    doneDays: Set<Long>,
    weekCount: Int,
    streak: Int,
    completionRate: Float,
    loopScore: Float,
    onToggleDay: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isCompactPhone = LocalIsCompactPhone.current
    val isDark = LocalIsDarkTheme.current
    var menuExpanded by remember { mutableStateOf(false) }
    var historyExpanded by remember { mutableStateOf(false) }
    val currentMonth = remember(today) { YearMonth.from(today) }
    var selectedMonth by remember(currentMonth) { mutableStateOf(currentMonth) }

    val accent = accessibleAccentColor(habit.colorHex)
    val checkTint = if (isDark) MaterialTheme.colorScheme.surface else Color.White
    val reachedGoal = weekCount >= habit.targetPerWeek
    val ratePercent = (completionRate * 100f).roundToInt()
    val scoreValue = (loopScore * 100f).roundToInt()
    val cardPad = if (isCompactPhone) AppSpacing.md else AppSpacing.lg
    val circleSize = if (isCompactPhone) 32.dp else 36.dp

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = cardSurfaceColor(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardPad),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(AppSpacing.sm))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "本周 $weekCount/${habit.targetPerWeek} 次 · 连续 $streak 天",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (reachedGoal) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (reachedGoal) {
                    AppSoftBadge(
                        text = "已达标",
                        containerColor = accent.copy(alpha = 0.14f),
                        contentColor = accent,
                    )
                    Spacer(Modifier.width(AppSpacing.xs))
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "更多操作",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    AppDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("编辑") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(tr("action.delete", "删除"), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            // Loop-style Completion Rate, Habit Score & Monthly History Toggle
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                AppSoftBadge(
                    text = "${tr("habit.completion_rate", "完成率")} $ratePercent%",
                    containerColor = accent.copy(alpha = 0.12f),
                    contentColor = accent,
                )
                AppSoftBadge(
                    text = "${tr("habit.score", "习惯评分")} $scoreValue",
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (historyExpanded) accent.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                        )
                        .clickable { historyExpanded = !historyExpanded }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = if (historyExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = tr("habit.monthly_history", "月度打卡记录"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (historyExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = if (historyExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = if (historyExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            // 7-day quick check-in row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                recentDays.forEach { day ->
                    val epochDay = day.toEpochDay()
                    val checked = epochDay in doneDays
                    val isToday = epochDay == todayEpoch
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isToday) tr("date.today", "今天") else shortWeekdayLabel(day.dayOfWeek),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .size(circleSize)
                                .clip(CircleShape)
                                .background(
                                    if (checked) accent
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                )
                                .then(
                                    if (!checked && isToday) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = accent.copy(alpha = 0.65f),
                                            shape = CircleShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onToggleDay(epochDay) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已打卡",
                                    tint = checkTint,
                                    modifier = Modifier.size(if (isCompactPhone) 16.dp else 18.dp),
                                )
                            } else {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Expandable monthly check-in calendar & backfill
            AnimatedVisibility(visible = historyExpanded) {
                HabitMonthlyCalendar(
                    selectedMonth = selectedMonth,
                    currentMonth = currentMonth,
                    today = today,
                    doneDays = doneDays,
                    accent = accent,
                    checkTint = checkTint,
                    isCompactPhone = isCompactPhone,
                    onPreviousMonth = { selectedMonth = selectedMonth.minusMonths(1) },
                    onNextMonth = {
                        if (selectedMonth < currentMonth) {
                            selectedMonth = selectedMonth.plusMonths(1)
                        }
                    },
                    onToggleDay = onToggleDay,
                )
            }
        }
    }
}

@Composable
private fun HabitMonthlyCalendar(
    selectedMonth: YearMonth,
    currentMonth: YearMonth,
    today: LocalDate,
    doneDays: Set<Long>,
    accent: Color,
    checkTint: Color,
    isCompactPhone: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleDay: (Long) -> Unit,
) {
    val weekdays = remember { HabitStats.orderedWeekdays(DayOfWeek.MONDAY) }
    val monthCells = remember(selectedMonth) {
        HabitStats.buildMonthGrid(selectedMonth, DayOfWeek.MONDAY)
    }
    val monthStartEpoch = remember(selectedMonth) { selectedMonth.atDay(1).toEpochDay() }
    val monthEndEpoch = remember(selectedMonth) { selectedMonth.atEndOfMonth().toEpochDay() }
    val monthDoneCount = remember(doneDays, monthStartEpoch, monthEndEpoch) {
        doneDays.count { it in monthStartEpoch..monthEndEpoch }
    }
    val cellSize = if (isCompactPhone) 30.dp else 34.dp
    val canGoNext = selectedMonth < currentMonth

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "上个月",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = "${selectedMonth.year}年${selectedMonth.monthValue}月 · 已打卡 $monthDoneCount 天",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = onNextMonth,
                enabled = canGoNext,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "下个月",
                    tint = if (canGoNext) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEach { dayOfWeek ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortWeekdayLabel(dayOfWeek),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            monthCells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val date = week.getOrNull(col)
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (date != null) {
                                val epochDay = date.toEpochDay()
                                val isFuture = date.isAfter(today)
                                val isToday = date == today
                                val checked = epochDay in doneDays

                                Box(
                                    modifier = Modifier
                                        .size(cellSize)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                checked -> accent
                                                isFuture -> Color.Transparent
                                                else -> MaterialTheme.colorScheme.surfaceContainer
                                            },
                                        )
                                        .then(
                                            if (!checked && isToday) {
                                                Modifier.border(
                                                    width = 1.5.dp,
                                                    color = accent.copy(alpha = 0.7f),
                                                    shape = CircleShape,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(enabled = !isFuture) { onToggleDay(epochDay) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (checked || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                        color = when {
                                            checked -> checkTint
                                            isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            isToday -> accent
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "点击过去或当天日期即可补卡或取消记录",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun HabitEditorDialog(
    initial: HabitItem?,
    existingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (HabitItem) -> Unit,
) {
    val isCompactPhone = LocalIsCompactPhone.current
    val targetCircleSize = if (isCompactPhone) 30.dp else 34.dp
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var targetPerWeek by remember(initial) { mutableIntStateOf((initial?.targetPerWeek ?: 7).coerceIn(1, 7)) }
    var nameError by remember(initial) { mutableStateOf(false) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("habit.add", "新建习惯") else "编辑习惯") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError && it.isNotBlank()) nameError = false
                    },
                    label = { Text("习惯名称") },
                    placeholder = { Text("例如：早睡 / 阅读 30 分钟") },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("请输入习惯名称") }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = "每周目标：$targetPerWeek 次",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        (1..7).forEach { count ->
                            val selected = count == targetPerWeek
                            Box(
                                modifier = Modifier
                                    .size(targetCircleSize)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainer,
                                    )
                                    .clickable { targetPerWeek = count },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isBlank()) {
                        nameError = true
                        return@TextButton
                    }
                    val item = initial?.copy(
                        name = trimmed,
                        targetPerWeek = targetPerWeek,
                    ) ?: HabitItem(
                        id = UUID.randomUUID().toString(),
                        name = trimmed,
                        targetPerWeek = targetPerWeek,
                        colorHex = DefaultParentPalette.nextForCount(existingCount),
                    )
                    onConfirm(item)
                },
            ) {
                Text(tr("action.save", "保存"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("action.cancel", "取消"))
            }
        },
    )
}

private fun shortWeekdayLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "一"
    DayOfWeek.TUESDAY -> "二"
    DayOfWeek.WEDNESDAY -> "三"
    DayOfWeek.THURSDAY -> "四"
    DayOfWeek.FRIDAY -> "五"
    DayOfWeek.SATURDAY -> "六"
    DayOfWeek.SUNDAY -> "日"
}
