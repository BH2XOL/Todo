package com.bh2xol.todo.feature.quadrant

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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.LocalTodoThemePack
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
    val palette = themePack.light
    val active = remember(allItems) {
        TimeConstraintValidator.sortByPriority(allItems.filter { !it.status.isDoneOrAbandoned && it.parentId == null })
    }

    val q1 = active.filter { it.priority == Priority.HIGH }
    val q2 = active.filter { it.priority == Priority.MEDIUM }
    val q3 = active.filter { it.priority == Priority.LOW }
    val q4 = active.filter { it.priority == Priority.NONE }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("四象限", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        if (isCompactPhone) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuadrantBox("I · 重要且紧急", Priority.HIGH, Color(palette.quadrantHigh), q1, onToggleComplete, onChangePriority, onOpenItem, Modifier.height(220.dp))
                }
                item {
                    QuadrantBox("II · 重要不紧急", Priority.MEDIUM, Color(palette.quadrantMedium), q2, onToggleComplete, onChangePriority, onOpenItem, Modifier.height(220.dp))
                }
                item {
                    QuadrantBox("III · 不重要但紧急", Priority.LOW, Color(palette.quadrantLow), q3, onToggleComplete, onChangePriority, onOpenItem, Modifier.height(220.dp))
                }
                item {
                    QuadrantBox("IV · 不重要不紧急", Priority.NONE, Color(palette.quadrantNone), q4, onToggleComplete, onChangePriority, onOpenItem, Modifier.height(220.dp))
                }
            }
        } else {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuadrantBox("I · 重要且紧急", Priority.HIGH, Color(palette.quadrantHigh), q1, onToggleComplete, onChangePriority, onOpenItem, Modifier.weight(1f).fillMaxHeight())
                QuadrantBox("II · 重要不紧急", Priority.MEDIUM, Color(palette.quadrantMedium), q2, onToggleComplete, onChangePriority, onOpenItem, Modifier.weight(1f).fillMaxHeight())
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuadrantBox("III · 不重要但紧急", Priority.LOW, Color(palette.quadrantLow), q3, onToggleComplete, onChangePriority, onOpenItem, Modifier.weight(1f).fillMaxHeight())
                QuadrantBox("IV · 不重要不紧急", Priority.NONE, Color(palette.quadrantNone), q4, onToggleComplete, onChangePriority, onOpenItem, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun QuadrantBox(
    title: String,
    priority: Priority,
    accent: Color,
    items: List<TodoItem>,
    onToggleComplete: (TodoItem) -> Unit,
    onChangePriority: (TodoItem, Priority) -> Unit,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PriorityFlagIcon(priority = priority, size = 18.dp, noneColor = accent)
                Text(title, fontWeight = FontWeight.SemiBold, color = accent, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text("${items.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无任务", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.id }) { item ->
                        QuadrantItemRow(
                            item = item,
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
    onToggleComplete: () -> Unit,
    onChangePriority: (Priority) -> Unit,
    onOpenItem: () -> Unit,
) {
    var showMoveMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onOpenItem)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.status.isDoneOrAbandoned, onCheckedChange = { onToggleComplete() })
        Text(
            text = item.title,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp,
        )
        Box {
            TextButton(onClick = { showMoveMenu = true }) {
                Text("移象限", fontSize = 11.sp)
            }
            DropdownMenu(expanded = showMoveMenu, onDismissRequest = { showMoveMenu = false }) {
                listOf(
                    Priority.HIGH to "I · 高（红）",
                    Priority.MEDIUM to "II · 中（黄）",
                    Priority.LOW to "III · 低（绿）",
                    Priority.NONE to "IV · 无优先级",
                ).forEach { (p, label) ->
                    DropdownMenuItem(
                        leadingIcon = { PriorityFlagIcon(priority = p, size = 16.dp) },
                        text = { Text(label) },
                        onClick = {
                            showMoveMenu = false
                            onChangePriority(p)
                        },
                    )
                }
            }
        }
    }
}
