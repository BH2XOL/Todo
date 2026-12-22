package com.bh2xol.todo.feature.countdown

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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
            .padding(AppSpacing.lg),
    ) {
        AppPageHeader(
            title = tr("countdown.title", "纪念日"),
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
                    Text("新建纪念日")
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
                    subtitle = "记录重要日子，静待每一个值得期待的时刻",
                    action = {
                        FilledTonalButton(
                            onClick = ::openCreate,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("新建纪念日")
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
        AlertDialog(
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
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text("取消")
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
    var menuExpanded by remember { mutableStateOf(false) }

    val rawTarget = LocalDate.ofEpochDay(item.targetDateEpochDay)
    val effectiveTarget = if (item.repeatYearly) {
        var next = rawTarget.withYear(today.year)
        if (next.isBefore(today)) next = next.plusYears(1)
        next
    } else {
        rawTarget
    }
    val diff = ChronoUnit.DAYS.between(today, effectiveTarget)
    val accent = Color(item.colorHex)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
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
                            text = "置顶",
                            containerColor = accent.copy(alpha = 0.12f),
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
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (item.isPinned) "取消置顶" else "置顶") },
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

            Spacer(Modifier.height(AppSpacing.xs))

            Text(
                text = effectiveTarget.toString() + if (item.repeatYearly) " · 每年循环" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(AppSpacing.lg))

            when {
                diff == 0L -> {
                    Text(
                        text = "就是今天",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
                diff > 0L -> {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "还有",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Text(
                            text = diff.toString(),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            lineHeight = 36.sp,
                        )
                        Text(
                            text = "天",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
                else -> {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "已过去",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Text(
                            text = (-diff).toString(),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 36.sp,
                        )
                        Text(
                            text = "天",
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

@Composable
private fun CountdownEditorDialog(
    initial: CountdownItem?,
    existingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (CountdownItem) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var dateInput by remember(initial) {
        mutableStateOf(
            initial?.let { LocalDate.ofEpochDay(it.targetDateEpochDay).toString() }
                ?: LocalDate.now().plusDays(30).toString(),
        )
    }
    var repeatYearly by remember(initial) { mutableStateOf(initial?.repeatYearly ?: false) }
    var titleError by remember(initial) { mutableStateOf(false) }
    var dateError by remember(initial) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新建纪念日" else "编辑纪念日") },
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
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = {
                        dateInput = it
                        if (dateError) dateError = false
                    },
                    label = { Text("目标日期") },
                    placeholder = { Text("2026-10-01") },
                    singleLine = true,
                    isError = dateError,
                    supportingText = if (dateError) {
                        { Text("请输入正确日期，例如 2026-10-01") }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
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
                    val parsedDate = runCatching { LocalDate.parse(dateInput.trim()) }.getOrNull()
                    titleError = trimmedTitle.isBlank()
                    dateError = parsedDate == null
                    if (titleError || dateError || parsedDate == null) return@TextButton

                    val updated = initial?.copy(
                        title = trimmedTitle,
                        targetDateEpochDay = parsedDate.toEpochDay(),
                        repeatYearly = repeatYearly,
                    ) ?: CountdownItem(
                        id = UUID.randomUUID().toString(),
                        title = trimmedTitle,
                        targetDateEpochDay = parsedDate.toEpochDay(),
                        repeatYearly = repeatYearly,
                        colorHex = DefaultParentPalette.nextForCount(existingCount),
                    )
                    onConfirm(updated)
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
