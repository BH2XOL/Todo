package com.bh2xol.todo.feature.countdown

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppDialogDefaults
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import java.time.LocalDate
import java.util.UUID

@Composable
fun CountdownScreen(
    countdowns: List<CountdownItem>,
    onUpsertCountdown: (CountdownItem) -> Unit,
    onDeleteCountdown: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CountdownItem?>(null) }
    var deletingItem by remember { mutableStateOf<CountdownItem?>(null) }

    val isCompactPhone = LocalIsCompactPhone.current
    val pagePad = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    val today = LocalDate.now()
    val sortedCountdowns = remember(countdowns) {
        countdowns.sortedByDescending { it.isPinned }
    }

    fun openCreate() {
        editingItem = null
        showEditor = true
    }

    fun openEdit(item: CountdownItem) {
        editingItem = item
        showEditor = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pagePad),
    ) {
        AppPageHeader(
            title = tr("countdown.title", "纪念日"),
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
                    Text(tr("countdown.add", "新建纪念日"))
                }
            },
        )

        if (sortedCountdowns.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AppEmptyState(
                    icon = Icons.Outlined.Event,
                    title = "暂无纪念日",
                    subtitle = tr("countdown.empty", "记录值得期待的日子"),
                    action = {
                        FilledTonalButton(
                            onClick = ::openCreate,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("countdown.add", "新建纪念日"))
                        }
                    },
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 240.dp),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                contentPadding = PaddingValues(bottom = AppSpacing.lg),
                modifier = Modifier.weight(1f),
            ) {
                items(sortedCountdowns, key = { it.id }) { cd ->
                    CountdownCard(
                        item = cd,
                        today = today,
                        onTogglePin = { onUpsertCountdown(cd.copy(isPinned = !cd.isPinned)) },
                        onEdit = { openEdit(cd) },
                        onDelete = { deletingItem = cd },
                    )
                }
            }
        }
    }

    if (showEditor) {
        CountdownEditorDialog(
            initial = editingItem,
            existingCount = countdowns.size,
            onDismiss = {
                showEditor = false
                editingItem = null
            },
            onConfirm = { updated ->
                onUpsertCountdown(updated)
                showEditor = false
                editingItem = null
            },
        )
    }

    deletingItem?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("删除纪念日") },
            text = { Text("确定要删除「${target.title}」吗？该操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCountdown(target.id)
                        deletingItem = null
                    },
                ) {
                    Text(tr("action.delete", "删除"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

@Composable
private fun CountdownCard(
    item: CountdownItem,
    today: LocalDate,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isCompactPhone = LocalIsCompactPhone.current
    var menuExpanded by remember { mutableStateOf(false) }

    val metrics = remember(item.targetDateEpochDay, item.repeatYearly, today) {
        CountdownUtils.computeMetrics(item, today)
    }
    val accent = accessibleAccentColor(item.colorHex)
    val cardPad = if (isCompactPhone) AppSpacing.md else AppSpacing.lg

    val kindIcon = when (metrics.kind) {
        CountdownKind.UPCOMING -> Icons.Rounded.Schedule
        CountdownKind.TODAY -> Icons.Rounded.Celebration
        CountdownKind.PAST -> Icons.Rounded.History
    }
    val kindBadgeText = when (metrics.kind) {
        CountdownKind.UPCOMING -> "倒数日"
        CountdownKind.TODAY -> tr("countdown.today_badge", "就是今天")
        CountdownKind.PAST -> "正数日"
    }
    val kindBadgeContainer = when (metrics.kind) {
        CountdownKind.UPCOMING -> accent.copy(alpha = 0.14f)
        CountdownKind.TODAY -> accent.copy(alpha = 0.18f)
        CountdownKind.PAST -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    }
    val kindBadgeContent = when (metrics.kind) {
        CountdownKind.UPCOMING, CountdownKind.TODAY -> accent
        CountdownKind.PAST -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val iconTint = when (metrics.kind) {
        CountdownKind.UPCOMING, CountdownKind.TODAY -> accent
        CountdownKind.PAST -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val surfaceColor = when (metrics.kind) {
        CountdownKind.UPCOMING -> cardSurfaceColor()
        CountdownKind.TODAY -> cardSurfaceColor(
            baseColor = lerp(MaterialTheme.colorScheme.surfaceContainerLow, accent, 0.08f),
        )
        CountdownKind.PAST -> cardSurfaceColor(
            baseColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
    val borderStroke = when (metrics.kind) {
        CountdownKind.UPCOMING -> BorderStroke(1.dp, accent.copy(alpha = 0.24f))
        CountdownKind.TODAY -> BorderStroke(1.5.dp, accent.copy(alpha = 0.65f))
        CountdownKind.PAST -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    val daysLeftTemplate = tr("countdown.days_left", "还有 %d 天")
    val daysAgoTemplate = tr("countdown.days_ago", "已过去 %d 天")
    val todayLabel = tr("countdown.today_badge", "就是今天")

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = surfaceColor,
        border = borderStroke,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardPad),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    Icon(
                        imageVector = kindIcon,
                        contentDescription = kindBadgeText,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.isPinned) {
                        AppSoftBadge(
                            text = tr("action.pin", "置顶"),
                            containerColor = accent.copy(alpha = 0.14f),
                            contentColor = accent,
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp),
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
                            text = {
                                Text(
                                    if (item.isPinned) tr("action.unpin", "取消置顶")
                                    else tr("action.pin", "置顶"),
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            },
                        )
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

            Spacer(Modifier.height(AppSpacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                AppSoftBadge(
                    text = kindBadgeText,
                    containerColor = kindBadgeContainer,
                    contentColor = kindBadgeContent,
                )
                Text(
                    text = CountdownUtils.formatDisplayDate(metrics.effectiveTargetDate) +
                        if (item.repeatYearly) " · 每年循环" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(AppSpacing.md))

            when (metrics.kind) {
                CountdownKind.TODAY -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Celebration,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = todayLabel,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                        )
                    }
                }
                CountdownKind.UPCOMING -> {
                    val (prefix, suffix) = CountdownUtils.splitDayTemplate(daysLeftTemplate)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (prefix.isNotEmpty()) {
                            Text(
                                text = prefix,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        Text(
                            text = metrics.absoluteDays.toString(),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            lineHeight = 36.sp,
                        )
                        if (suffix.isNotEmpty()) {
                            Text(
                                text = suffix,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
                CountdownKind.PAST -> {
                    val (prefix, suffix) = CountdownUtils.splitDayTemplate(daysAgoTemplate)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (prefix.isNotEmpty()) {
                            Text(
                                text = prefix,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        Text(
                            text = metrics.absoluteDays.toString(),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 36.sp,
                        )
                        if (suffix.isNotEmpty()) {
                            Text(
                                text = suffix,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CountdownEditorDialog(
    initial: CountdownItem?,
    existingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (CountdownItem) -> Unit,
) {
    val today = remember { LocalDate.now() }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var selectedDate by remember(initial) {
        mutableStateOf(
            initial?.let { LocalDate.ofEpochDay(it.targetDateEpochDay) }
                ?: today.plusDays(30),
        )
    }
    var repeatYearly by remember(initial) { mutableStateOf(initial?.repeatYearly ?: false) }
    var titleError by remember(initial) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("countdown.add", "新建纪念日") else "编辑纪念日") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (titleError && it.isNotBlank()) titleError = false
                    },
                    label = { Text("名称") },
                    placeholder = { Text("例如：生日 / 旅行出发") },
                    singleLine = true,
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("请输入纪念日名称") }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { showDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "目标日期",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CountdownUtils.formatDisplayDate(selectedDate),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "选择日期",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    val quickOptions = listOf(
                        tr("date.today", "今天") to today,
                        "+7天" to today.plusDays(7),
                        "+30天" to today.plusDays(30),
                        "+1年" to today.plusYears(1),
                    )
                    quickOptions.forEach { (label, date) ->
                        FilterChip(
                            selected = selectedDate == date,
                            onClick = { selectedDate = date },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = AppSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "每年重复",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(checked = repeatYearly, onCheckedChange = { repeatYearly = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmedTitle = title.trim()
                    titleError = trimmedTitle.isBlank()
                    if (titleError) return@TextButton

                    val updated = initial?.copy(
                        title = trimmedTitle,
                        targetDateEpochDay = selectedDate.toEpochDay(),
                        repeatYearly = repeatYearly,
                    ) ?: CountdownItem(
                        id = UUID.randomUUID().toString(),
                        title = trimmedTitle,
                        targetDateEpochDay = selectedDate.toEpochDay(),
                        repeatYearly = repeatYearly,
                        colorHex = DefaultParentPalette.nextForCount(existingCount),
                    )
                    onConfirm(updated)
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = CountdownUtils.localDateToPickerMillis(selectedDate),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            shape = AppDialogDefaults.shape,
            tonalElevation = AppDialogDefaults.tonalElevation,
            colors = DatePickerDefaults.colors(
                containerColor = AppDialogDefaults.containerColor,
            ),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = CountdownUtils.pickerMillisToLocalDate(millis)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(tr("action.confirm", "确定"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = AppDialogDefaults.containerColor,
                ),
            )
        }
    }
}
