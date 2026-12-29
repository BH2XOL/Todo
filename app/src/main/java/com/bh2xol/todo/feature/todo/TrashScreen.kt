package com.bh2xol.todo.feature.todo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.TrashedTaskEntry
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.core.ui.cardSurfaceColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Full-page Recycle Bin (Windows Recycle Bin style, adapted to soft-mist Material 3):
 * - Top command toolbar: Restore Selected / Delete Selected / Restore All / Empty Recycle Bin
 * - Search bar + Select All toggle
 * - Details table layout on Pad (Name | Original Folder | Deleted Time | Actions) and compact cards on Phone
 * - Grouped by Today / Yesterday / Earlier, with inline note expansion on tap.
 */
@Composable
fun TrashScreen(
    entries: List<TrashedTaskEntry>,
    use24Hour: Boolean,
    isCompactPhone: Boolean,
    onRestore: (TrashedTaskEntry) -> Unit,
    onRestoreMany: (List<TrashedTaskEntry>) -> Unit,
    onPermanentDelete: (TrashedTaskEntry) -> Unit,
    onPermanentDeleteMany: (List<TrashedTaskEntry>) -> Unit,
    onEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val yesterday = remember(today) { today.minusDays(1) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    val filteredEntries = remember(entries, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            entries
        } else {
            entries.filter { e ->
                e.item.title.lowercase().contains(q) ||
                    e.originalFolderName.lowercase().contains(q) ||
                    e.item.note.lowercase().contains(q)
            }
        }
    }

    // Keep selectedIds pruned to currently visible entries
    val visibleIdSet = remember(filteredEntries) { filteredEntries.map { it.rootDeletedId }.toSet() }
    val activeSelectedIds = remember(selectedIds, visibleIdSet) { selectedIds.intersect(visibleIdSet) }
    val allSelected = filteredEntries.isNotEmpty() && activeSelectedIds.size == filteredEntries.size

    val groupedSections = remember(filteredEntries, today, yesterday, zone) {
        val todayList = mutableListOf<TrashedTaskEntry>()
        val yesterdayList = mutableListOf<TrashedTaskEntry>()
        val earlierList = mutableListOf<TrashedTaskEntry>()
        filteredEntries.forEach { entry ->
            val d = Instant.ofEpochMilli(entry.deletedAtMillis).atZone(zone).toLocalDate()
            when (d) {
                today -> todayList.add(entry)
                yesterday -> yesterdayList.add(entry)
                else -> earlierList.add(entry)
            }
        }
        buildList {
            if (todayList.isNotEmpty()) add("今天" to todayList)
            if (yesterdayList.isNotEmpty()) add("昨天" to yesterdayList)
            if (earlierList.isNotEmpty()) add("更早" to earlierList)
        }
    }

    val pagePadding = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val surfaceColor = cardSurfaceColor()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pagePadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        // 1. Windows Recycle Bin-style top command bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tr("todo.trash", "最近删除"),
                            style = if (isCompactPhone) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = "共 ${entries.size} 项",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // Command actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                if (activeSelectedIds.isNotEmpty()) {
                    Surface(
                        onClick = {
                            val targets = filteredEntries.filter { it.rootDeletedId in activeSelectedIds }
                            selectedIds = emptySet()
                            onRestoreMany(targets)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "恢复所选 (${activeSelectedIds.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Surface(
                        onClick = { confirmDeleteSelected = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            if (!isCompactPhone) {
                                Text(
                                    text = "彻底删除",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                } else if (entries.isNotEmpty()) {
                    if (!isCompactPhone) {
                        TextButton(
                            onClick = {
                                selectedIds = emptySet()
                                onRestoreMany(entries)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(tr("todo.restore_all", "全部恢复"))
                        }
                    }
                    Surface(
                        onClick = { confirmEmpty = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = tr("todo.empty_trash", "清空最近删除"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        // 2. Search & Select All bar (when non-empty)
        if (entries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = surfaceColor,
                    border = BorderStroke(0.5.dp, dividerColor),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = tr("todo.trash_search_hint", "搜索已删除的任务、原清单或备注…"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            },
                        )
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(22.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = tr("action.clear", "清除"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                if (filteredEntries.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedIds = if (allSelected) emptySet() else visibleIdSet
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Checkbox(
                            checked = allSelected,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) visibleIdSet else emptySet()
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (allSelected) "取消全选" else "全选",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 3. Main Recycle Bin surface (Windows details table on Pad, clean cards on Phone)
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(0.5.dp, dividerColor, MaterialTheme.shapes.medium),
            shape = MaterialTheme.shapes.medium,
            color = surfaceColor,
        ) {
            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(AppSpacing.xl),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(52.dp),
                        )
                        Text(
                            text = tr("todo.trash_empty_title", "最近删除为空"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = tr("todo.trash_empty_desc", "删除的任务和清单内容会暂存在这里，随时可以还原"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                }
            } else if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("todo.trash_no_match", "没有匹配的已删除任务"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Pad details column header (Windows Recycle Bin details view)
                    if (!isCompactPhone) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.width(34.dp))
                            Text(
                                text = "名称",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "原位置",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(120.dp),
                            )
                            Text(
                                text = "删除日期",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(120.dp),
                            )
                            Text(
                                text = "操作",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(76.dp),
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = AppSpacing.xs),
                    ) {
                        groupedSections.forEach { (sectionTitle, sectionItems) ->
                            item(key = "header_$sectionTitle") {
                                Text(
                                    text = "$sectionTitle · ${sectionItems.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }

                            items(sectionItems, key = { it.rootDeletedId }) { entry ->
                                val isChecked = entry.rootDeletedId in activeSelectedIds
                                val isExpanded = expandedId == entry.rootDeletedId
                                TrashEntryRow(
                                    entry = entry,
                                    use24Hour = use24Hour,
                                    isCompactPhone = isCompactPhone,
                                    checked = isChecked,
                                    expanded = isExpanded,
                                    onToggleCheck = {
                                        selectedIds = if (isChecked) {
                                            selectedIds - entry.rootDeletedId
                                        } else {
                                            selectedIds + entry.rootDeletedId
                                        }
                                    },
                                    onToggleExpand = {
                                        expandedId = if (isExpanded) null else entry.rootDeletedId
                                    },
                                    onRestore = {
                                        selectedIds = selectedIds - entry.rootDeletedId
                                        onRestore(entry)
                                    },
                                    onPermanentDelete = {
                                        selectedIds = selectedIds - entry.rootDeletedId
                                        onPermanentDelete(entry)
                                    },
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = dividerColor.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AppAlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(tr("todo.empty_trash_title", "清空最近删除？")) },
            text = {
                Text(
                    text = tr("todo.empty_trash_confirm", "将彻底删除最近删除里的全部 ${entries.size} 项记录，无法再恢复。"),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmpty = false
                        selectedIds = emptySet()
                        onEmptyTrash()
                    },
                ) {
                    Text(
                        text = tr("todo.empty_trash", "清空"),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    if (confirmDeleteSelected) {
        val count = activeSelectedIds.size
        AppAlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text("彻底删除所选 $count 项？") },
            text = {
                Text(
                    text = "这些任务将从最近删除中永久移除，无法再恢复。",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targets = filteredEntries.filter { it.rootDeletedId in activeSelectedIds }
                        confirmDeleteSelected = false
                        selectedIds = emptySet()
                        onPermanentDeleteMany(targets)
                    },
                ) {
                    Text(
                        text = "彻底删除",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelected = false }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

@Composable
private fun TrashEntryRow(
    entry: TrashedTaskEntry,
    use24Hour: Boolean,
    isCompactPhone: Boolean,
    checked: Boolean,
    expanded: Boolean,
    onToggleCheck: () -> Unit,
    onToggleExpand: () -> Unit,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit,
) {
    val deletedTimeStr = remember(entry.deletedAtMillis, use24Hour) {
        AppTimeFormatter.formatDateTime(entry.deletedAtMillis, use24Hour)
    }
    val rowBg = if (checked) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    } else {
        Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onToggleExpand)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (isCompactPhone) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleCheck() },
                    modifier = Modifier.size(22.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = entry.item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        if (entry.originalFolderName.isNotBlank()) add(entry.originalFolderName)
                        if (entry.subtaskCount > 0) add("含 ${entry.subtaskCount} 子任务")
                        add(deletedTimeStr)
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRestore, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = tr("todo.restore_task", "恢复"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onPermanentDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = tr("todo.delete_forever", "彻底删除"),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            // Pad details table row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleCheck() },
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (entry.subtaskCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "+${entry.subtaskCount} 子任务",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    if (!expanded && entry.item.note.isNotBlank()) {
                        Text(
                            text = entry.item.note.lineSequence().firstOrNull().orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(modifier = Modifier.width(120.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = entry.originalFolderName.ifBlank { "收集箱" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = deletedTimeStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(120.dp),
                    maxLines = 1,
                )
                Row(
                    modifier = Modifier.width(76.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onRestore, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = tr("todo.restore_task", "恢复"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onPermanentDelete, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = tr("todo.delete_forever", "彻底删除"),
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded && entry.item.note.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 34.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = entry.item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}
