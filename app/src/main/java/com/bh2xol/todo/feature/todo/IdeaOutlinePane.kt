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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.OutlineNode
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Rightmost Idea / Outline detail panel:
 * - Top-right 3 buttons: Fullscreen toggle, Priority Flag (Red/Yellow/Green/Hollow), More (⋮)
 * - More (⋮) top 4 actions: Pin, Share (Text / Image), Abandon / Restart, Delete
 * - More (⋮) bottom list: Add Subtask, Start Pomodoro, Convert to Note, Attachments, Tags, Save Template, Duplicate
 * - Hierarchical numbered outline (1, 1.1, 1.2) enforcing parent time containment
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaOutlinePane(
    rootItem: TodoItem,
    allItems: List<TodoItem>,
    isFullscreen: Boolean,
    timeErrorBanner: String?,
    onToggleFullscreen: () -> Unit,
    onClosePane: () -> Unit,
    onUpdateItem: (TodoItem) -> Unit,
    onAddChild: (parentId: String, title: String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onShare: (item: TodoItem, asImage: Boolean) -> Unit,
    onStartPomodoro: (TodoItem) -> Unit,
    onSaveTemplate: (TodoItem) -> Unit,
    onDuplicate: (TodoItem) -> Unit,
    onPickDateFor: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outlineNodes = remember(rootItem.id, allItems) {
        TimeConstraintValidator.buildOutline(rootItem.id, allItems)
    }

    var titleDraft by remember(rootItem.id, rootItem.title) { mutableStateOf(rootItem.title) }
    var noteDraft by remember(rootItem.id, rootItem.note) { mutableStateOf(rootItem.note) }
    var showPriorityMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var newChildForParentId by remember { mutableStateOf<String?>(null) }
    var newChildTitle by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxHeight().padding(14.dp)) {
            // Top bar with 3 buttons on top-right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClosePane) {
                        Icon(Icons.Default.Close, contentDescription = "关闭")
                    }
                    Text(
                        text = if (rootItem.isNoteMode) "笔记模式" else "大纲详情",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                // Exact 3 top-right buttons: 1. Fullscreen, 2. Priority Flag, 3. More (⋮)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "全屏",
                        )
                    }

                    Box {
                        IconButton(onClick = { showPriorityMenu = true }) {
                            PriorityFlagIcon(priority = rootItem.priority, size = 21.dp)
                        }
                        DropdownMenu(expanded = showPriorityMenu, onDismissRequest = { showPriorityMenu = false }) {
                            listOf(
                                Priority.HIGH to "高优先级（红）",
                                Priority.MEDIUM to "中优先级（黄）",
                                Priority.LOW to "低优先级（绿）",
                                Priority.NONE to "无优先级",
                            ).forEach { (p, label) ->
                                DropdownMenuItem(
                                    leadingIcon = { PriorityFlagIcon(priority = p, size = 18.dp) },
                                    text = { Text(label) },
                                    onClick = {
                                        showPriorityMenu = false
                                        onUpdateItem(rootItem.copy(priority = p, updatedAtMillis = System.currentTimeMillis()))
                                    },
                                )
                            }
                        }
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            // Top 4 quick actions: Pin, Share, Abandon/Restart, Delete
                            DropdownMenuItem(
                                text = { Text(if (rootItem.isPinned) "取消顶置" else "顶置") },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateItem(rootItem.copy(isPinned = !rootItem.isPinned, updatedAtMillis = System.currentTimeMillis()))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("分享（文本 / 图片）") },
                                onClick = {
                                    showMoreMenu = false
                                    showShareDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (rootItem.status == TaskStatus.ABANDONED) "重新开始" else "放弃") },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateItem(rootItem.toggleAbandon())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMoreMenu = false
                                    onDeleteItem(rootItem.id)
                                },
                            )
                            HorizontalDivider()
                            // Bottom action list
                            DropdownMenuItem(
                                text = { Text("添加子任务") },
                                onClick = {
                                    showMoreMenu = false
                                    newChildForParentId = rootItem.id
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("开始番茄钟") },
                                onClick = {
                                    showMoreMenu = false
                                    onStartPomodoro(rootItem)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (rootItem.isNoteMode) "转换为待办" else "转换为笔记") },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateItem(rootItem.copy(isNoteMode = !rootItem.isNoteMode, updatedAtMillis = System.currentTimeMillis()))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("附件 (${rootItem.attachments.size})") },
                                onClick = {
                                    showMoreMenu = false
                                    val updated = rootItem.copy(
                                        attachments = rootItem.attachments + "attachment_${rootItem.attachments.size + 1}.txt",
                                        updatedAtMillis = System.currentTimeMillis(),
                                    )
                                    onUpdateItem(updated)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("标签 (${rootItem.tags.size})") },
                                onClick = {
                                    showMoreMenu = false
                                    showTagDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("保存模板") },
                                onClick = {
                                    showMoreMenu = false
                                    onSaveTemplate(rootItem)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("创建副本") },
                                onClick = {
                                    showMoreMenu = false
                                    onDuplicate(rootItem)
                                },
                            )
                        }
                    }
                }
            }

            if (timeErrorBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                ) {
                    Text(
                        text = timeErrorBanner,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            OutlinedTextField(
                value = titleDraft,
                onValueChange = {
                    titleDraft = it
                    onUpdateItem(rootItem.copy(title = it, updatedAtMillis = System.currentTimeMillis()))
                },
                label = { Text("主想法 / 任务标题") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onPickDateFor(rootItem) }) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(formatRangeSummary(rootItem), fontSize = 12.sp)
                }

                if (rootItem.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rootItem.tags.forEach { tag ->
                            InputChip(
                                selected = false,
                                onClick = { showTagDialog = true },
                                label = { Text("#$tag", fontSize = 11.sp) },
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = {
                    noteDraft = it
                    onUpdateItem(rootItem.copy(note = it, updatedAtMillis = System.currentTimeMillis()))
                },
                label = { Text(if (rootItem.isNoteMode) "笔记正文" else "备注") },
                modifier = Modifier.fillMaxWidth(),
                minLines = if (rootItem.isNoteMode) 5 else 2,
                maxLines = if (rootItem.isNoteMode) 12 else 4,
            )

            Spacer(Modifier.height(10.dp))

            if (!rootItem.isNoteMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("层级大纲待办（子时间不可超过父时间）", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { newChildForParentId = rootItem.id }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("添加大纲项")
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(outlineNodes, key = { it.item.id }) { node ->
                        OutlineNodeRow(
                            node = node,
                            onToggle = { onUpdateItem(node.item.toggleComplete()) },
                            onAddSubChild = { newChildForParentId = node.item.id },
                            onPickDate = { onPickDateFor(node.item) },
                            onCyclePriority = {
                                val next = when (node.item.priority) {
                                    Priority.NONE -> Priority.HIGH
                                    Priority.HIGH -> Priority.MEDIUM
                                    Priority.MEDIUM -> Priority.LOW
                                    Priority.LOW -> Priority.NONE
                                }
                                onUpdateItem(node.item.copy(priority = next, updatedAtMillis = System.currentTimeMillis()))
                            },
                        )
                    }
                }
            }
        }
    }

    if (newChildForParentId != null) {
        AlertDialog(
            onDismissRequest = { newChildForParentId = null; newChildTitle = "" },
            title = { Text("添加大纲子项") },
            text = {
                OutlinedTextField(
                    value = newChildTitle,
                    onValueChange = { newChildTitle = it },
                    placeholder = { Text("例如：1.1 MD3 风格") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parent = newChildForParentId
                        if (parent != null && newChildTitle.isNotBlank()) {
                            onAddChild(parent, newChildTitle.trim())
                        }
                        newChildForParentId = null
                        newChildTitle = ""
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { newChildForParentId = null; newChildTitle = "" }) { Text("取消") }
            },
        )
    }

    if (showShareDialog) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("分享") },
            text = { Text("选择要导出的分享格式：") },
            confirmButton = {
                TextButton(onClick = { showShareDialog = false; onShare(rootItem, true) }) { Text("分享排版图片") }
            },
            dismissButton = {
                TextButton(onClick = { showShareDialog = false; onShare(rootItem, false) }) { Text("分享纯文本") }
            },
        )
    }

    if (showTagDialog) {
        var tagInput by remember { mutableStateOf(rootItem.tags.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("编辑标签（逗号分隔）") },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    placeholder = { Text("例如：设计, UI, Pad") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val tags = tagInput.split(",", "，").map { it.trim() }.filter { it.isNotBlank() }.distinct()
                    onUpdateItem(rootItem.copy(tags = tags, updatedAtMillis = System.currentTimeMillis()))
                    showTagDialog = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun OutlineNodeRow(
    node: OutlineNode,
    onToggle: () -> Unit,
    onAddSubChild: () -> Unit,
    onPickDate: () -> Unit,
    onCyclePriority: () -> Unit,
) {
    val item = node.item
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (node.depth * 18).dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.status.isDoneOrAbandoned, onCheckedChange = { onToggle() })
        Text(
            text = node.numberLabel,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 6.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontSize = 13.sp,
                textDecoration = if (item.status.isDoneOrAbandoned) TextDecoration.LineThrough else null,
            )
            if (item.startAtMillis != null || item.endAtMillis != null) {
                Text(
                    text = formatRangeSummary(item),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onCyclePriority, modifier = Modifier.size(32.dp)) {
            PriorityFlagIcon(priority = item.priority, size = 16.dp)
        }
        IconButton(onClick = onPickDate, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.DateRange, contentDescription = "时间", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onAddSubChild, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Add, contentDescription = "添加孙项", modifier = Modifier.size(16.dp))
        }
    }
}

private fun formatRangeSummary(item: TodoItem): String {
    val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
    val s = item.startAtMillis?.let { fmt.format(Instant.ofEpochMilli(it)) }
    val e = item.endAtMillis?.let { fmt.format(Instant.ofEpochMilli(it)) }
    return when {
        s != null && e != null -> "$s ~ $e"
        s != null -> s
        e != null -> "~ $e"
        else -> "设置时间 / 时间段"
    }
}
