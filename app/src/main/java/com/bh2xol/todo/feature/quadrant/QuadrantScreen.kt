package com.bh2xol.todo.feature.quadrant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.LocalIsDarkTheme
import com.bh2xol.todo.core.theme.LocalTodoThemePack
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.feature.rail.PriorityFlagIcon

/**
 * 2x2 Eisenhower Quadrant Grid strictly synchronized with Priority flags:
 * Q1 HIGH (Red), Q2 MEDIUM (Yellow), Q3 LOW (Green), Q4 NONE (Hollow).
 */
@Composable
fun QuadrantScreen(
    allItems: List<TodoItem>,
    isCompactPhone: Boolean,
    onToggleComplete: (TodoItem) -> Unit,
    onChangePriority: (TodoItem, Priority) -> Unit,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val themePack = LocalTodoThemePack.current
    val isDark = LocalIsDarkTheme.current
    val palette = if (isDark) themePack.dark else themePack.light

    val active = remember(allItems) {
        TimeConstraintValidator.sortByPriority(
            allItems.filter { !it.status.isDoneOrAbandoned && it.parentId == null },
        )
    }

    val q1 = remember(active) { active.filter { it.priority == Priority.HIGH } }
    val q2 = remember(active) { active.filter { it.priority == Priority.MEDIUM } }
    val q3 = remember(active) { active.filter { it.priority == Priority.LOW } }
    val q4 = remember(active) { active.filter { it.priority == Priority.NONE } }

    val q1Title = tr("quadrant.q1", "重要且紧急")
    val q2Title = tr("quadrant.q2", "重要不紧急")
    val q3Title = tr("quadrant.q3", "紧急不重要")
    val q4Title = tr("quadrant.q4", "不紧急不重要")
    val emptyText = tr("quadrant.empty", "暂无待办")

    val pagePad = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pagePad),
    ) {
        if (!isCompactPhone) {
            AppPageHeader(
                title = tr("quadrant.title", "四象限"),
                hideTitleOnCompactPhone = true,
            )
        }

        if (isCompactPhone) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                item {
                    QuadrantBox(
                        title = q1Title,
                        priority = Priority.HIGH,
                        accent = Color(palette.quadrantHigh),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q1,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    )
                }
                item {
                    QuadrantBox(
                        title = q2Title,
                        priority = Priority.MEDIUM,
                        accent = Color(palette.quadrantMedium),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q2,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    )
                }
                item {
                    QuadrantBox(
                        title = q3Title,
                        priority = Priority.LOW,
                        accent = Color(palette.quadrantLow),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q3,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    )
                }
                item {
                    QuadrantBox(
                        title = q4Title,
                        priority = Priority.NONE,
                        accent = Color(palette.quadrantNone),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q4,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    QuadrantBox(
                        title = q1Title,
                        priority = Priority.HIGH,
                        accent = Color(palette.quadrantHigh),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q1,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    QuadrantBox(
                        title = q2Title,
                        priority = Priority.MEDIUM,
                        accent = Color(palette.quadrantMedium),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q2,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    QuadrantBox(
                        title = q3Title,
                        priority = Priority.LOW,
                        accent = Color(palette.quadrantLow),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q3,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    QuadrantBox(
                        title = q4Title,
                        priority = Priority.NONE,
                        accent = Color(palette.quadrantNone),
                        isDark = isDark,
                        emptyText = emptyText,
                        items = q4,
                        onToggleComplete = onToggleComplete,
                        onChangePriority = onChangePriority,
                        onOpenItem = onOpenItem,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuadrantBox(
    title: String,
    priority: Priority,
    accent: Color,
    isDark: Boolean,
    emptyText: String,
    items: List<TodoItem>,
    onToggleComplete: (TodoItem) -> Unit,
    onChangePriority: (TodoItem, Priority) -> Unit,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tintAlpha = if (isDark) 0.16f else 0.10f
    val borderAlpha = if (isDark) 0.22f else 0.14f

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = cardSurfaceColor(),
        border = BorderStroke(1.dp, accent.copy(alpha = borderAlpha)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = tintAlpha))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PriorityFlagIcon(priority = priority, size = 15.dp, noneColor = accent)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppSoftBadge(
                    text = "${items.size}",
                    containerColor = accent.copy(alpha = tintAlpha),
                    contentColor = accent,
                )
            }

            Spacer(Modifier.height(AppSpacing.sm))

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.id }) { item ->
                        QuadrantItemRow(
                            item = item,
                            accent = accent,
                            onToggleComplete = { onToggleComplete(item) },
                            onChangePriority = { p -> onChangePriority(item, p) },
                            onOpenItem = { onOpenItem(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuadrantItemRow(
    item: TodoItem,
    accent: Color,
    onToggleComplete: () -> Unit,
    onChangePriority: (Priority) -> Unit,
    onOpenItem: () -> Unit,
) {
    var showMoveMenu by remember { mutableStateOf(false) }

    val q1Label = tr("quadrant.q1", "重要且紧急")
    val q2Label = tr("quadrant.q2", "重要不紧急")
    val q3Label = tr("quadrant.q3", "紧急不重要")
    val q4Label = tr("quadrant.q4", "不紧急不重要")

    val rowAlpha = 0.72f * LocalTodoThemePack.current.tokens.cardOpacity.coerceIn(0.4f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = rowAlpha))
            .clickable(onClick = onOpenItem)
            .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = item.status.isDoneOrAbandoned,
            onCheckedChange = { onToggleComplete() },
            colors = CheckboxDefaults.colors(
                uncheckedColor = accent.copy(alpha = 0.65f),
                checkedColor = accent,
            ),
            modifier = Modifier.size(36.dp),
        )
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box {
            IconButton(
                onClick = { showMoveMenu = true },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapVert,
                    contentDescription = tr("action.move", "移动"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                )
            }
            AppDropdownMenu(
                expanded = showMoveMenu,
                onDismissRequest = { showMoveMenu = false },
            ) {
                listOf(
                    Priority.HIGH to q1Label,
                    Priority.MEDIUM to q2Label,
                    Priority.LOW to q3Label,
                    Priority.NONE to q4Label,
                ).forEach { (p, label) ->
                    val isCurrent = p == item.priority
                    DropdownMenuItem(
                        leadingIcon = { PriorityFlagIcon(priority = p, size = 16.dp) },
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        },
                        onClick = {
                            showMoveMenu = false
                            if (!isCurrent) {
                                onChangePriority(p)
                            }
                        },
                    )
                }
            }
        }
    }
}
