package com.bh2xol.todo.feature.habit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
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
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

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
            .padding(AppSpacing.lg),
    ) {
        AppPageHeader(
            title = tr("habit.title", "习惯"),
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
                    Text("新建习惯")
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
                    subtitle = "从小习惯开始，每天轻松打卡积累节奏",
                    action = {
                        FilledTonalButton(
                            onClick = ::openCreate,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("新建习惯")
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
                        computeStreak(todayEpoch, doneDays)
                    }
                    val weekCount = remember(weekStartEpoch, weekEndEpoch, doneDays) {
                        doneDays.count { it in weekStartEpoch..weekEndEpoch }
                    }

                    HabitCard(
                        habit = habit,
                        recentDays = recentDays,
                        todayEpoch = todayEpoch,
                        doneDays = doneDays,
                        weekCount = weekCount,
                        streak = streak,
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
        AlertDialog(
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
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingHabit = null }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun HabitCard(
    habit: HabitItem,
    recentDays: List<LocalDate>,
    todayEpoch: Long,
    doneDays: Set<Long>,
    weekCount: Int,
    streak: Int,
    onToggleDay: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = Color(habit.colorHex)
    val reachedGoal = weekCount >= habit.targetPerWeek

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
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
                    )
                }
                if (reachedGoal) {
                    AppSoftBadge(
                        text = "已达标",
                        containerColor = accent.copy(alpha = 0.12f),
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
                    DropdownMenu(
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
                            text = { Text("删除", color = MaterialTheme.colorScheme.error) },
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
                            text = if (isToday) "今天" else shortWeekdayLabel(day.dayOfWeek),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (checked) accent
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                )
                                .then(
                                    if (!checked && isToday) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = accent.copy(alpha = 0.55f),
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
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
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
        }
    }
}

@Composable
private fun HabitEditorDialog(
    initial: HabitItem?,
    existingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (HabitItem) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var targetPerWeek by remember(initial) { mutableIntStateOf((initial?.targetPerWeek ?: 7).coerceIn(1, 7)) }
    var nameError by remember(initial) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新建习惯" else "编辑习惯") },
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
                                    .size(34.dp)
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
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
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

private fun computeStreak(todayEpochDay: Long, doneDays: Set<Long>): Int {
    var cursor = if (todayEpochDay in doneDays) todayEpochDay else todayEpochDay - 1
    var streak = 0
    while (cursor in doneDays) {
        streak++
        cursor--
    }
    return streak
}
