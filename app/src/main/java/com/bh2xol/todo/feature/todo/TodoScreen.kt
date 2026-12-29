package com.bh2xol.todo.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TimeValidationResult
import com.bh2xol.todo.core.model.TodayTaskProjection
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.LocalTodoThemePack
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.core.ui.LocalAppSnackbarHostState
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.core.ui.showUndoSnackbar
import com.bh2xol.todo.feature.rail.CalendarGridIcon
import com.bh2xol.todo.feature.rail.CreateFolderCenteredIcon
import com.bh2xol.todo.feature.rail.InboxBoxIcon
import com.bh2xol.todo.feature.rail.TodayCalendarIcon
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Minimalist Todo directory pane grouping system folders at top and custom lists below,
 * with active task count badges and inline Rename / Delete actions for custom lists.
 */
@Composable
fun TodoDirectoryPane(
    folders: List<TodoFolder>,
    allItems: List<TodoItem>,
    selectedFolderId: String,
    dayOfMonth: Int,
    onSelectFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    trashedCount: Int = 0,
    onOpenTrash: (() -> Unit)? = null,
) {
    var showCreateFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<TodoFolder?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<TodoFolder?>(null) }

    val systemFolders = remember(folders) { folders.filter { it.kind != FolderKind.CUSTOM } }
    val customFolders = remember(folders) { folders.filter { it.kind == FolderKind.CUSTOM } }

    val activeCounts = remember(folders, allItems) {
        val todayEnd = LocalDate.now()
            .atTime(23, 59, 59)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val todayActiveCount = TodayTaskProjection.collectTodayItems(allItems, todayEnd)
            .count { !it.status.isDoneOrAbandoned }
        val activeTopLevel = allItems.filter { it.parentId == null && !it.status.isDoneOrAbandoned }
        folders.associate { folder ->
            val count = if (folder.id == TodoFolder.ID_TODAY) {
                todayActiveCount
            } else {
                activeTopLevel.count { it.folderId == folder.id }
            }
            folder.id to count
        }
    }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = AppSpacing.md, vertical = AppSpacing.lg),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("nav.todo", "待办"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = { showCreateFolder = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    CreateFolderCenteredIcon(
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(AppSpacing.sm))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = AppSpacing.lg),
            ) {
                items(systemFolders, key = { it.id }) { folder ->
                    val label = when (folder.kind) {
                        FolderKind.TODAY -> tr("todo.today", "今天")
                        FolderKind.INBOX -> tr("todo.inbox", "收集箱")
                        else -> folder.name
                    }
                    DirectoryFolderRow(
                        folder = folder,
                        displayName = label,
                        activeCount = activeCounts[folder.id] ?: 0,
                        selected = folder.id == selectedFolderId,
                        dayOfMonth = dayOfMonth,
                        onSelect = { onSelectFolder(folder.id) },
                        onRequestRename = null,
                        onRequestDelete = null,
                    )
                }

                if (customFolders.isNotEmpty()) {
                    item(key = "section_custom_lists") {
                        Spacer(Modifier.height(AppSpacing.md))
                        Text(
                            text = tr("todo.lists", "清单"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                        )
                    }

                    items(customFolders, key = { it.id }) { folder ->
                        DirectoryFolderRow(
                            folder = folder,
                            displayName = folder.name,
                            activeCount = activeCounts[folder.id] ?: 0,
                            selected = folder.id == selectedFolderId,
                            dayOfMonth = dayOfMonth,
                            onSelect = { onSelectFolder(folder.id) },
                            onRequestRename = {
                                renameTarget = folder
                                renameDraft = folder.name
                            },
                            onRequestDelete = { deleteTarget = folder },
                        )
                    }
                }

                if (onOpenTrash != null) {
                    item(key = "section_trash") {
                        val trashSelected = selectedFolderId == TodoFolder.ID_TRASH
                        Spacer(Modifier.height(AppSpacing.md))
                        Surface(
                            onClick = onOpenTrash,
                            shape = RoundedCornerShape(12.dp),
                            color = if (trashSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacing.md, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = tr("todo.trash", "垃圾桶"),
                                    tint = if (trashSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = tr("todo.trash", "垃圾桶"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (trashSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (trashSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (trashedCount > 0) {
                                    Text(
                                        text = trashedCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (trashSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolder) {
        AppAlertDialog(
            onDismissRequest = {
                showCreateFolder = false
                newFolderName = ""
            },
            title = { Text(tr("todo.new_folder", "新建清单")) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text(tr("todo.lists", "清单")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newFolderName.trim()
                        if (trimmed.isNotEmpty()) onCreateFolder(trimmed)
                        showCreateFolder = false
                        newFolderName = ""
                    },
                ) {
                    Text(tr("action.confirm", "确定"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateFolder = false
                        newFolderName = ""
                    },
                ) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    renameTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = {
                renameTarget = null
                renameDraft = ""
            },
            title = { Text(tr("todo.rename_folder", "重命名清单")) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameDraft.trim()
                        if (trimmed.isNotEmpty()) onRenameFolder(target.id, trimmed)
                        renameTarget = null
                        renameDraft = ""
                    },
                ) {
                    Text(tr("action.save", "保存"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        renameTarget = null
                        renameDraft = ""
                    },
                ) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(tr("todo.delete_folder", "删除清单")) },
            text = { Text("确定要删除清单「${target.name}」吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFolder(target.id)
                        deleteTarget = null
                    },
                ) {
                    Text(tr("action.delete", "删除"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

@Composable
private fun DirectoryFolderRow(
    folder: TodoFolder,
    displayName: String,
    activeCount: Int,
    selected: Boolean,
    dayOfMonth: Int,
    onSelect: () -> Unit,
    onRequestRename: (() -> Unit)?,
    onRequestDelete: (() -> Unit)?,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.11f) else Color.Transparent,
            )
            .clickable(onClick = onSelect)
            .padding(
                start = AppSpacing.md,
                end = if (onRequestRename != null) AppSpacing.xs else AppSpacing.md,
                top = 9.dp,
                bottom = 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (folder.kind) {
            FolderKind.TODAY -> TodayCalendarIcon(dayOfMonth = dayOfMonth, tint = tint, modifier = Modifier.size(18.dp))
            FolderKind.INBOX -> InboxBoxIcon(tint = tint, modifier = Modifier.size(18.dp))
            FolderKind.SUBSCRIBED_CALENDAR -> CalendarGridIcon(tint = tint, modifier = Modifier.size(18.dp))
            FolderKind.CUSTOM -> Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }

        Text(
            text = displayName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (activeCount > 0) {
            Text(
                text = activeCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (onRequestRename != null && onRequestDelete != null) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(16.dp),
                    )
                }
                AppDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(tr("action.rename", "重命名")) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onRequestRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("action.delete", "删除"), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Main task list + detail/outline pane workspace.
 * - On compact phones, opening a task displays IdeaOutlinePane full-screen.
 * - On tablets/pads, displays a resizable split view with a draggable divider.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodoWorkspaceContent(
    repository: TodoRepository,
    selectedFolderId: String,
    selectedRootId: String?,
    onSelectRootId: (String?) -> Unit,
    folders: List<TodoFolder>,
    allItems: List<TodoItem>,
    defaultDetailFraction: Float,
    isCompactPhone: Boolean,
    firstDayOfWeek: DayOfWeek,
    use24Hour: Boolean,
    onItemsChanged: () -> Unit,
    onStartPomodoro: (TodoItem) -> Unit,
    onShareText: (String) -> Unit,
    onShareImageFile: (File) -> Unit,
    onPickAttachment: (TodoItem) -> Unit,
    onOpenAttachment: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tokens = LocalTodoThemePack.current.tokens
    val cardSpacing = tokens.cardSpacingDp.coerceIn(4, 24).dp
    val compactPhone = LocalIsCompactPhone.current || isCompactPhone
    val snackbarHostState = LocalAppSnackbarHostState.current
    val coroutineScope = rememberCoroutineScope()

    val todoModuleTitle = tr("nav.todo", "待办")
    val undoLabel = tr("action.undo", "撤销")
    val completedSnackbarTpl = tr("todo.completed_snackbar", "已完成「%s」")
    val deletedSnackbarTpl = tr("todo.deleted_snackbar", "已删除「%s」")

    var isDetailFullscreen by remember { mutableStateOf(false) }
    var detailFraction by remember(defaultDetailFraction) {
        mutableFloatStateOf(defaultDetailFraction.coerceIn(0.32f, 0.72f))
    }
    var quickInput by remember { mutableStateOf("") }
    var quickDraftDate by remember { mutableStateOf<DateSelectionResult?>(null) }
    var quickDraftTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var quickDraftPriority by remember { mutableStateOf(com.bh2xol.todo.core.model.Priority.NONE) }
    var showQuickDatePicker by remember { mutableStateOf(false) }
    var showQuickTagDialog by remember { mutableStateOf(false) }
    var showQuickPriorityMenu by remember { mutableStateOf(false) }
    var showCompletedSection by remember { mutableStateOf(true) }
    var timeError by remember { mutableStateOf<String?>(null) }

    var moveTargetItem by remember { mutableStateOf<TodoItem?>(null) }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    var quickDateItem by remember { mutableStateOf<TodoItem?>(null) }
    var detailedDateItem by remember { mutableStateOf<TodoItem?>(null) }

    val activeFolder = remember(folders, selectedFolderId) {
        folders.firstOrNull { it.id == selectedFolderId }
    }
    val folderTitle = when (activeFolder?.kind) {
        FolderKind.TODAY -> tr("todo.today", "今天")
        FolderKind.INBOX -> tr("todo.inbox", "收集箱")
        else -> activeFolder?.name ?: tr("nav.todo", "待办")
    }

    val itemsById = remember(allItems) { allItems.associateBy { it.id } }

    val topLevel = remember(selectedFolderId, allItems) {
        if (selectedFolderId == TodoFolder.ID_TODAY) {
            val todayEnd = LocalDate.now()
                .atTime(23, 59, 59)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            TodayTaskProjection.collectTodayItems(allItems, todayEnd)
        } else {
            TimeConstraintValidator.sortByPriority(
                allItems.filter { it.folderId == selectedFolderId && it.parentId == null }
            )
        }
    }

    val childrenByParent = remember(allItems) {
        allItems.filter { it.parentId != null }.groupBy { it.parentId!! }
    }

    val activeItems = remember(topLevel) { topLevel.filter { !it.status.isDoneOrAbandoned } }
    val doneItems = remember(topLevel) { topLevel.filter { it.status.isDoneOrAbandoned } }
    val selectedRoot = remember(allItems, selectedRootId) {
        selectedRootId?.let { id -> allItems.firstOrNull { it.id == id } }
    }

    fun saveWithValidation(item: TodoItem): Boolean {
        return when (val res = repository.saveItem(item)) {
            is SaveItemResult.Success -> {
                timeError = null
                onItemsChanged()
                true
            }
            is SaveItemResult.InvalidTime -> {
                timeError = when (res.reason) {
                    is TimeValidationResult.InvalidOrder -> "开始时间不能晚于结束时间"
                    is TimeValidationResult.StartsBeforeParent -> "子任务开始时间不能早于父任务时间"
                    is TimeValidationResult.EndsAfterParent -> "子任务结束时间不能晚于父任务时间"
                    is TimeValidationResult.ParentShrinkConflict -> "缩短时间后与现有子任务时间冲突"
                    TimeValidationResult.Valid -> null
                }
                false
            }
        }
    }

    fun toggleCompleteWithUndo(beforeItem: TodoItem) {
        val updated = beforeItem.toggleComplete()
        val prevStatus = beforeItem.status
        val prevCompletedAt = beforeItem.completedAtMillis
        val itemId = beforeItem.id
        if (saveWithValidation(updated) && updated.status == TaskStatus.COMPLETED && snackbarHostState != null) {
            val msg = formatSnackbarMessage(completedSnackbarTpl, beforeItem.title)
            coroutineScope.launch {
                snackbarHostState.showUndoSnackbar(
                    message = msg,
                    actionLabel = undoLabel,
                    onUndo = {
                        val latest = repository.listAllItems().firstOrNull { it.id == itemId } ?: beforeItem
                        repository.saveItem(
                            latest.copy(
                                status = prevStatus,
                                completedAtMillis = prevCompletedAt,
                                updatedAtMillis = System.currentTimeMillis(),
                            ),
                        )
                        onItemsChanged()
                    },
                )
            }
        }
    }

    fun submitQuickInput() {
        val raw = quickInput.trim()
        if (raw.isEmpty()) return
        val parsed = TodoQuickAddParser.parse(raw)
        val parentCount = allItems.count { it.parentId == null }
        val mergedTags = (quickDraftTags + parsed.tags).distinct()
        val startAt = quickDraftDate?.startAtMillis ?: parsed.startAtMillis
        val endAt = quickDraftDate?.endAtMillis ?: parsed.endAtMillis
        val created = TodoItem(
            id = UUID.randomUUID().toString(),
            folderId = selectedFolderId,
            title = parsed.title,
            priority = quickDraftPriority,
            colorHex = DefaultParentPalette.nextForCount(parentCount),
            startAtMillis = startAt,
            endAtMillis = endAt,
            isRangeMode = quickDraftDate?.isRangeMode ?: false,
            reminderAtMillis = quickDraftDate?.reminderAtMillis,
            repeatRule = quickDraftDate?.repeatRule ?: com.bh2xol.todo.core.model.RepeatRule.NONE,
            tags = mergedTags,
        )
        saveWithValidation(created)
        quickInput = ""
        quickDraftDate = null
        quickDraftTags = emptyList()
        quickDraftPriority = com.bh2xol.todo.core.model.Priority.NONE
    }

    fun handleShare(item: TodoItem, asImage: Boolean) {
        val outline = TimeConstraintValidator.buildOutline(item.id, allItems)
        if (asImage) {
            val file = ShareCardRenderer.renderToCachePng(
                context = context,
                item = item,
                outline = outline,
                use24Hour = use24Hour,
            )
            onShareImageFile(file)
        } else {
            val body = buildString {
                appendLine(item.title)
                if (item.startAtMillis != null) {
                    val rangeStr = if (item.endAtMillis != null) {
                        "${AppTimeFormatter.formatDateTime(item.startAtMillis, use24Hour)} ~ " +
                            AppTimeFormatter.formatDateTime(item.endAtMillis, use24Hour)
                    } else {
                        AppTimeFormatter.formatDateTime(item.startAtMillis, use24Hour)
                    }
                    appendLine(rangeStr)
                }
                if (item.note.isNotBlank()) {
                    appendLine()
                    appendLine(item.note.trim())
                }
                if (outline.isNotEmpty()) {
                    appendLine()
                    outline.forEach { node ->
                        val mark = when (node.item.status) {
                            TaskStatus.COMPLETED -> "[x]"
                            TaskStatus.ABANDONED -> "[-]"
                            TaskStatus.ACTIVE -> "[ ]"
                        }
                        appendLine("${"  ".repeat(node.depth)}$mark ${node.numberLabel}. ${node.item.title}")
                    }
                }
                if (item.tags.isNotEmpty()) {
                    appendLine()
                    appendLine(item.tags.joinToString(" ") { "#$it" })
                }
            }.trimEnd()
            onShareText(body)
        }
    }

    val showOnlyDetail = selectedRoot != null && (compactPhone || isDetailFullscreen)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val pagePadding = if (compactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

        Row(modifier = Modifier.fillMaxSize()) {
            if (!showOnlyDetail) {
                Column(
                    modifier = Modifier
                        .weight(if (selectedRoot != null && !compactPhone) (1f - detailFraction) else 1f)
                        .fillMaxHeight()
                        .padding(
                            horizontal = pagePadding,
                            vertical = if (compactPhone) AppSpacing.sm else AppSpacing.lg,
                        ),
                ) {
                    val subtitleText = if (activeItems.isNotEmpty()) {
                        "${activeItems.size}"
                    } else {
                        null
                    }
                    val compactHeaderSubtitle = when {
                        !compactPhone -> subtitleText
                        folderTitle == todoModuleTitle -> subtitleText
                        activeItems.isNotEmpty() -> "$folderTitle · ${activeItems.size}"
                        else -> folderTitle
                    }
                    AppPageHeader(
                        title = folderTitle,
                        subtitle = compactHeaderSubtitle,
                        hideTitleOnCompactPhone = true,
                    )

                    // Airy quick-add input card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = cardSurfaceColor(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = AppSpacing.xs, end = AppSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = quickInput,
                                onValueChange = { quickInput = it },
                                placeholder = {
                                    Text(
                                        text = tr("todo.new_task_placeholder", "记下新任务或想法..."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyLarge,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitQuickInput() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            val canAdd = quickInput.isNotBlank()
                            Surface(
                                onClick = { submitQuickInput() },
                                enabled = canAdd,
                                shape = RoundedCornerShape(11.dp),
                                color = if (canAdd) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.size(width = 40.dp, height = 34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = tr("action.add", "添加"),
                                        tint = if (canAdd) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(AppSpacing.xs))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        val hasDraftDate = quickDraftDate?.startAtMillis != null
                        val draftDateText = quickDraftDate?.startAtMillis?.let { s ->
                            val e = quickDraftDate?.endAtMillis
                            if (e != null && e > s) {
                                "${AppTimeFormatter.formatDateTime(s, use24Hour)} ~ ${AppTimeFormatter.formatDateTime(e, use24Hour)}"
                            } else {
                                AppTimeFormatter.formatDateTime(s, use24Hour)
                            }
                        } ?: tr("action.set_date", "日期")
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (hasDraftDate) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                )
                                .clickable { showQuickDatePicker = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = if (hasDraftDate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = draftDateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasDraftDate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (quickDraftTags.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                )
                                .clickable { showQuickTagDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (quickDraftTags.isNotEmpty()) quickDraftTags.joinToString(" ") { "#$it" } else "# ${tr("todo.tags", "标签")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (quickDraftTags.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (quickDraftPriority != com.bh2xol.todo.core.model.Priority.NONE) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    )
                                    .clickable { showQuickPriorityMenu = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                com.bh2xol.todo.feature.rail.PriorityFlagIcon(priority = quickDraftPriority, size = 13.dp)
                                Text(
                                    text = when (quickDraftPriority) {
                                        com.bh2xol.todo.core.model.Priority.HIGH -> tr("quadrant.q1", "重要且紧急")
                                        com.bh2xol.todo.core.model.Priority.MEDIUM -> tr("quadrant.q2", "重要不紧急")
                                        com.bh2xol.todo.core.model.Priority.LOW -> tr("quadrant.q3", "紧急不重要")
                                        com.bh2xol.todo.core.model.Priority.NONE -> tr("todo.priority", "优先级")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            AppDropdownMenu(
                                expanded = showQuickPriorityMenu,
                                onDismissRequest = { showQuickPriorityMenu = false },
                            ) {
                                listOf(
                                    com.bh2xol.todo.core.model.Priority.HIGH to tr("quadrant.q1", "重要且紧急"),
                                    com.bh2xol.todo.core.model.Priority.MEDIUM to tr("quadrant.q2", "重要不紧急"),
                                    com.bh2xol.todo.core.model.Priority.LOW to tr("quadrant.q3", "紧急不重要"),
                                    com.bh2xol.todo.core.model.Priority.NONE to tr("quadrant.q4", "不紧急不重要"),
                                ).forEach { (p, label) ->
                                    DropdownMenuItem(
                                        leadingIcon = { com.bh2xol.todo.feature.rail.PriorityFlagIcon(priority = p, size = 16.dp) },
                                        text = { Text(label) },
                                        onClick = {
                                            quickDraftPriority = p
                                            showQuickPriorityMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    val quickPreview = remember(quickInput) {
                        if (quickInput.isBlank()) null else TodoQuickAddParser.parse(quickInput)
                    }
                    if (quickPreview != null && (quickPreview.startAtMillis != null || quickPreview.tags.isNotEmpty())) {
                        Spacer(Modifier.height(AppSpacing.xs))
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        ) {
                            quickPreview.startAtMillis?.let { startMs ->
                                val dateLabel = formatQuickPreviewDate(
                                    startAtMillis = startMs,
                                    hasTime = quickPreview.hasTime,
                                    use24Hour = use24Hour,
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = dateLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }
                            quickPreview.tags.forEach { tag ->
                                AppSoftBadge(text = "#$tag")
                            }
                        }
                    }

                    Spacer(Modifier.height(AppSpacing.lg))

                    if (activeItems.isEmpty() && doneItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppEmptyState(
                                icon = Icons.Default.CheckCircleOutline,
                                title = tr("todo.empty_title", "这里很安静"),
                                subtitle = tr("todo.empty_subtitle", "在上方写下第一条任务，或按回车快速记录"),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(cardSpacing),
                            contentPadding = PaddingValues(bottom = AppSpacing.xl),
                        ) {
                            items(activeItems, key = { it.id }) { item ->
                                val children = childrenByParent[item.id].orEmpty()
                                val rootItem = if (item.parentId != null) {
                                    TodayTaskProjection.resolveRoot(item, itemsById)
                                } else {
                                    item
                                }
                                SwipeableIdeaCard(
                                    item = item,
                                    childCount = children.size,
                                    completedChildCount = children.count { it.status.isDoneOrAbandoned },
                                    selected = rootItem.id == selectedRootId,
                                    dimCompleted = selectedFolderId == TodoFolder.ID_TODAY,
                                    use24Hour = use24Hour,
                                    parentBadgeLabel = if (item.parentId != null) rootItem.title else null,
                                    accentColorHexOverride = if (item.parentId != null) rootItem.colorHex else null,
                                    onClick = {
                                        onSelectRootId(rootItem.id)
                                        timeError = null
                                    },
                                    onCompleteGreen = { toggleCompleteWithUndo(item) },
                                    onRequestMove = { moveTargetItem = rootItem },
                                    onRequestDelete = { deleteTargetId = item.id },
                                    onRequestDate = { quickDateItem = item },
                                )
                            }

                            if (doneItems.isNotEmpty()) {
                                item(key = "completed_header") {
                                    Spacer(Modifier.height(AppSpacing.xs))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showCompletedSection = !showCompletedSection }
                                            .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                                    ) {
                                        Icon(
                                            imageVector = if (showCompletedSection) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "${tr("todo.completed_section", "已完成")} (${doneItems.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (showCompletedSection) {
                                    items(doneItems, key = { it.id }) { item ->
                                        val children = childrenByParent[item.id].orEmpty()
                                        val rootItem = if (item.parentId != null) {
                                            TodayTaskProjection.resolveRoot(item, itemsById)
                                        } else {
                                            item
                                        }
                                        SwipeableIdeaCard(
                                            item = item,
                                            childCount = children.size,
                                            completedChildCount = children.count { it.status.isDoneOrAbandoned },
                                            selected = rootItem.id == selectedRootId,
                                            dimCompleted = true,
                                            use24Hour = use24Hour,
                                            parentBadgeLabel = if (item.parentId != null) rootItem.title else null,
                                            accentColorHexOverride = if (item.parentId != null) rootItem.colorHex else null,
                                            onClick = {
                                                onSelectRootId(rootItem.id)
                                                timeError = null
                                            },
                                            onCompleteGreen = { toggleCompleteWithUndo(item) },
                                            onRequestMove = { moveTargetItem = rootItem },
                                            onRequestDelete = { deleteTargetId = item.id },
                                            onRequestDate = { quickDateItem = item },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedRoot != null) {
                if (!showOnlyDetail) {
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .fillMaxHeight()
                            .pointerInput(totalWidthPx) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    detailFraction = (detailFraction - dragAmount / totalWidthPx).coerceIn(0.32f, 0.72f)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        )
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                }

                IdeaOutlinePane(
                    rootItem = selectedRoot,
                    allItems = allItems,
                    isFullscreen = isDetailFullscreen,
                    isCompactPhone = compactPhone,
                    use24Hour = use24Hour,
                    timeErrorBanner = timeError,
                    onToggleFullscreen = { isDetailFullscreen = !isDetailFullscreen },
                    onClosePane = {
                        onSelectRootId(null)
                        isDetailFullscreen = false
                        timeError = null
                    },
                    onUpdateItem = { updated -> saveWithValidation(updated) },
                    onAddChild = { parentId, title ->
                        val parent = allItems.firstOrNull { it.id == parentId }
                        val child = TodoItem(
                            id = UUID.randomUUID().toString(),
                            folderId = selectedRoot.folderId,
                            parentId = parentId,
                            title = title,
                            colorHex = selectedRoot.colorHex,
                            startAtMillis = parent?.startAtMillis,
                            endAtMillis = parent?.endAtMillis,
                        )
                        saveWithValidation(child)
                    },
                    onDeleteItem = { id -> deleteTargetId = id },
                    onShare = { item, asImage -> handleShare(item, asImage) },
                    onStartPomodoro = onStartPomodoro,
                    onSaveTemplate = { item ->
                        repository.duplicateSubtree(
                            rootId = item.id,
                            titleTransform = { "[常用] $it" },
                        )
                        onItemsChanged()
                    },
                    onDuplicate = { item ->
                        repository.duplicateSubtree(
                            rootId = item.id,
                            titleTransform = { "$it (副本)" },
                        )
                        onItemsChanged()
                    },
                    onPickDateFor = { target -> detailedDateItem = target },
                    onPickAttachment = onPickAttachment,
                    onOpenAttachment = onOpenAttachment,
                    onRemoveAttachment = { item, path ->
                        saveWithValidation(
                            item.copy(
                                attachments = item.attachments.filterNot { it == path },
                                updatedAtMillis = System.currentTimeMillis(),
                            ),
                        )
                    },
                    onToggleCompleteSubtask = { subItem -> toggleCompleteWithUndo(subItem) },
                    onMoveSubtask = { firstId, secondId ->
                        repository.swapSubtaskSortOrder(firstId, secondId)
                        onItemsChanged()
                    },
                    onReorderSubtasks = { orderedIds ->
                        repository.reorderSubtasks(orderedIds)
                        onItemsChanged()
                    },
                    onAddChildWithMeta = { parentId, title, priority, tags, startMs, endMs, isRange, reminderMs, repeat ->
                        val parent = allItems.firstOrNull { it.id == parentId }
                        val child = TodoItem(
                            id = UUID.randomUUID().toString(),
                            folderId = selectedRoot.folderId,
                            parentId = parentId,
                            title = title,
                            priority = priority,
                            tags = tags,
                            colorHex = selectedRoot.colorHex,
                            startAtMillis = startMs ?: parent?.startAtMillis,
                            endAtMillis = endMs ?: parent?.endAtMillis,
                            isRangeMode = isRange,
                            reminderAtMillis = reminderMs,
                            repeatRule = repeat,
                        )
                        saveWithValidation(child)
                    },
                    firstDayOfWeek = firstDayOfWeek,
                    modifier = Modifier.weight(if (showOnlyDetail) 1f else detailFraction),
                )
            }
        }
    }

    // Move task dialog
    moveTargetItem?.let { target ->
        AppAlertDialog(
            onDismissRequest = { moveTargetItem = null },
            title = { Text(tr("action.move", "移动")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    folders.forEach { folder ->
                        val label = when (folder.kind) {
                            FolderKind.TODAY -> tr("todo.today", "今天")
                            FolderKind.INBOX -> tr("todo.inbox", "收集箱")
                            else -> folder.name
                        }
                        TextButton(
                            onClick = {
                                repository.moveIdeaToFolder(target.id, folder.id)
                                moveTargetItem = null
                                onItemsChanged()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTargetItem = null }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    // Delete confirmation dialog
    deleteTargetId?.let { targetId ->
        AppAlertDialog(
            onDismissRequest = { deleteTargetId = null },
            title = { Text(tr("action.delete", "删除")) },
            text = { Text("删除后将一并移除所有子任务，确定继续吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = allItems.firstOrNull { it.id == targetId }
                        val snapshot = if (target != null) {
                            listOf(target) + TimeConstraintValidator.collectDescendants(target.id, allItems)
                        } else {
                            emptyList()
                        }
                        repository.deleteItemCascade(targetId)
                        if (selectedRootId == targetId) {
                            onSelectRootId(null)
                            isDetailFullscreen = false
                        }
                        deleteTargetId = null
                        onItemsChanged()
                        if (target != null && snackbarHostState != null) {
                            val msg = formatSnackbarMessage(deletedSnackbarTpl, target.title)
                            coroutineScope.launch {
                                snackbarHostState.showUndoSnackbar(
                                    message = msg,
                                    actionLabel = undoLabel,
                                    onUndo = {
                                        repository.restoreItemSubtree(snapshot)
                                        onItemsChanged()
                                    },
                                )
                            }
                        }
                    },
                ) {
                    Text(tr("action.delete", "删除"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetId = null }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    // Quick Date Dialog
    quickDateItem?.let { item ->
        QuickDateActionDialog(
            initialReminderMillis = item.reminderAtMillis,
            initialRepeat = item.repeatRule,
            onDismiss = { quickDateItem = null },
            onApplyQuick = { res ->
                saveWithValidation(
                    item.copy(
                        startAtMillis = res.startAtMillis,
                        endAtMillis = res.endAtMillis,
                        isRangeMode = res.isRangeMode,
                        reminderAtMillis = res.reminderAtMillis,
                        repeatRule = res.repeatRule,
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                )
            },
            onOpenDetailedPicker = {
                detailedDateItem = item
            },
        )
    }

    // Detailed Date / Range Dialog
    detailedDateItem?.let { item ->
        DetailedDatePickerDialog(
            initialStartMillis = item.startAtMillis,
            initialEndMillis = item.endAtMillis,
            initialRangeMode = item.isRangeMode,
            initialReminderMillis = item.reminderAtMillis,
            initialRepeat = item.repeatRule,
            firstDayOfWeek = firstDayOfWeek,
            use24Hour = use24Hour,
            onDismiss = { detailedDateItem = null },
            onConfirm = { res ->
                saveWithValidation(
                    item.copy(
                        startAtMillis = res.startAtMillis,
                        endAtMillis = res.endAtMillis,
                        isRangeMode = res.isRangeMode,
                        reminderAtMillis = res.reminderAtMillis,
                        repeatRule = res.repeatRule,
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                )
            },
        )
    }
    if (showQuickDatePicker) {
        DetailedDatePickerDialog(
            initialStartMillis = quickDraftDate?.startAtMillis,
            initialEndMillis = quickDraftDate?.endAtMillis,
            initialRangeMode = quickDraftDate?.isRangeMode ?: false,
            initialReminderMillis = quickDraftDate?.reminderAtMillis,
            initialRepeat = quickDraftDate?.repeatRule ?: com.bh2xol.todo.core.model.RepeatRule.NONE,
            firstDayOfWeek = firstDayOfWeek,
            use24Hour = use24Hour,
            onDismiss = { showQuickDatePicker = false },
            onConfirm = { res ->
                quickDraftDate = res
                showQuickDatePicker = false
            },
        )
    }

    if (showQuickTagDialog) {
        var tagInput by remember { mutableStateOf(quickDraftTags.joinToString(", ")) }
        AppAlertDialog(
            onDismissRequest = { showQuickTagDialog = false },
            title = { Text("设置标签（可选）") },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    placeholder = { Text("例如：工作, 设计, 紧急") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        quickDraftTags = tagInput
                            .split(",", "，", " ")
                            .map { it.trim().removePrefix("#") }
                            .filter { it.isNotBlank() }
                            .distinct()
                        showQuickTagDialog = false
                    },
                ) {
                    Text(tr("action.confirm", "确定"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickTagDialog = false }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

private fun formatSnackbarMessage(template: String, title: String): String {
    val cleanTitle = title.trim()
    return runCatching { template.format(cleanTitle) }
        .getOrElse { template.replace("%s", cleanTitle) }
}

private fun formatQuickPreviewDate(
    startAtMillis: Long,
    hasTime: Boolean,
    use24Hour: Boolean,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    return if (hasTime) {
        AppTimeFormatter.formatDateTime(startAtMillis, use24Hour, zone)
    } else {
        DateTimeFormatter.ofPattern("MM-dd", Locale.getDefault())
            .withZone(zone)
            .format(Instant.ofEpochMilli(startAtMillis))
    }
}
