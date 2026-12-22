package com.bh2xol.todo.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TimeValidationResult
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.feature.rail.CalendarGridIcon
import com.bh2xol.todo.feature.rail.InboxBoxIcon
import com.bh2xol.todo.feature.rail.TodayCalendarIcon
import java.time.LocalDate
import java.util.UUID

/**
 * Todo directory + main card list + resizable rightmost outline/detail pane.
 * On Pad wide layout, [rail + directory] occupy 1/4 width and [main + rightmost] occupy 3/4.
 */
@Composable
fun TodoDirectoryPane(
    folders: List<TodoFolder>,
    selectedFolderId: String,
    dayOfMonth: Int,
    onSelectFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Todo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = { showCreateFolder = true }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "新建文件夹", modifier = Modifier.size(18.dp))
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(folders, key = { it.id }) { folder ->
                    val active = folder.id == selectedFolderId
                    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { onSelectFolder(folder.id) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (folder.kind) {
                            FolderKind.TODAY -> TodayCalendarIcon(dayOfMonth = dayOfMonth, tint = tint, modifier = Modifier.size(18.dp))
                            FolderKind.INBOX -> InboxBoxIcon(tint = tint, modifier = Modifier.size(18.dp))
                            FolderKind.SUBSCRIBED_CALENDAR -> CalendarGridIcon(tint = tint, modifier = Modifier.size(18.dp))
                            FolderKind.CUSTOM -> Icon(Icons.Default.Folder, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = folder.name,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    if (showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFolder = false; newFolderName = "" },
            title = { Text("新建同级文件夹") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text("输入文件夹名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newFolderName.isNotBlank()) onCreateFolder(newFolderName.trim())
                    showCreateFolder = false
                    newFolderName = ""
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolder = false; newFolderName = "" }) { Text("取消") }
            },
        )
    }
}

@Composable
fun TodoWorkspaceContent(
    repository: TodoRepository,
    selectedFolderId: String,
    folders: List<TodoFolder>,
    allItems: List<TodoItem>,
    defaultDetailFraction: Float,
    onItemsChanged: () -> Unit,
    onStartPomodoro: (TodoItem) -> Unit,
    onShareText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedRootId by remember { mutableStateOf<String?>(null) }
    var isDetailFullscreen by remember { mutableStateOf(false) }
    var detailFraction by remember(defaultDetailFraction) { mutableFloatStateOf(defaultDetailFraction.coerceIn(0.32f, 0.72f)) }
    var quickInput by remember { mutableStateOf("") }
    var timeError by remember { mutableStateOf<String?>(null) }

    var moveTargetItem by remember { mutableStateOf<TodoItem?>(null) }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    var quickDateItem by remember { mutableStateOf<TodoItem?>(null) }
    var detailedDateItem by remember { mutableStateOf<TodoItem?>(null) }

    val activeFolder = folders.firstOrNull { it.id == selectedFolderId }
    val topLevel = remember(selectedFolderId, allItems) {
        val list = if (selectedFolderId == TodoFolder.ID_TODAY) {
            val todayEnd = LocalDate.now().atTime(23, 59, 59).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            allItems.filter { it.parentId == null && (it.folderId == TodoFolder.ID_TODAY || (it.startAtMillis != null && it.startAtMillis <= todayEnd)) }
        } else {
            allItems.filter { it.folderId == selectedFolderId && it.parentId == null }
        }
        TimeConstraintValidator.sortByPriority(list)
    }

    val activeItems = topLevel.filter { !it.status.isDoneOrAbandoned }
    val doneItems = topLevel.filter { it.status.isDoneOrAbandoned }
    val selectedRoot = allItems.firstOrNull { it.id == selectedRootId }

    fun saveWithValidation(item: TodoItem) {
        when (val res = repository.saveItem(item)) {
            is SaveItemResult.Success -> {
                timeError = null
                onItemsChanged()
            }
            is SaveItemResult.InvalidTime -> {
                timeError = when (res.reason) {
                    is TimeValidationResult.InvalidOrder -> "开始时间不能晚于结束时间"
                    is TimeValidationResult.StartsBeforeParent -> "子项开始时间不能早于父任务主时间"
                    is TimeValidationResult.EndsAfterParent -> "子项结束时间不能超过父任务主时间"
                    is TimeValidationResult.ParentShrinkConflict -> "父时间缩短后与子项时间冲突"
                    TimeValidationResult.Valid -> null
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        Row(modifier = Modifier.fillMaxSize()) {
            if (!(selectedRoot != null && isDetailFullscreen)) {
                // Main list pane
                Column(
                    modifier = Modifier
                        .weight(if (selectedRoot != null) (1f - detailFraction) else 1f)
                        .fillMaxHeight()
                        .padding(14.dp),
                ) {
                    Text(
                        text = activeFolder?.name ?: "Todo",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))

                    // Quick input for Main Idea / Task
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = quickInput,
                            onValueChange = { quickInput = it },
                            placeholder = {
                                Text(if (selectedFolderId == TodoFolder.ID_INBOX) "记录灵机一动的想法（主想法卡片）..." else "添加待办任务...")
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        IconButton(
                            onClick = {
                                val title = quickInput.trim()
                                if (title.isNotEmpty()) {
                                    val parentCount = allItems.count { it.parentId == null }
                                    val created = TodoItem(
                                        id = UUID.randomUUID().toString(),
                                        folderId = selectedFolderId,
                                        title = title,
                                        colorHex = DefaultParentPalette.nextForCount(parentCount),
                                    )
                                    saveWithValidation(created)
                                    quickInput = ""
                                }
                            },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "添加")
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(activeItems, key = { it.id }) { item ->
                            val childCount = allItems.count { it.parentId == item.id }
                            SwipeableIdeaCard(
                                item = item,
                                childCount = childCount,
                                selected = item.id == selectedRootId,
                                dimCompleted = selectedFolderId == TodoFolder.ID_TODAY,
                                onClick = { selectedRootId = item.id; timeError = null },
                                onCompleteGreen = { saveWithValidation(item.toggleComplete()) },
                                onRequestMove = { moveTargetItem = item },
                                onRequestDelete = { deleteTargetId = item.id },
                                onRequestDate = { quickDateItem = item },
                            )
                        }

                        if (doneItems.isNotEmpty()) {
                            item(key = "completed_header") {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                Text(
                                    text = "已完成 / 已放弃 (${doneItems.size})",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(doneItems, key = { it.id }) { item ->
                                val childCount = allItems.count { it.parentId == item.id }
                                SwipeableIdeaCard(
                                    item = item,
                                    childCount = childCount,
                                    selected = item.id == selectedRootId,
                                    dimCompleted = true,
                                    onClick = { selectedRootId = item.id; timeError = null },
                                    onCompleteGreen = { saveWithValidation(item.toggleComplete()) },
                                    onRequestMove = { moveTargetItem = item },
                                    onRequestDelete = { deleteTargetId = item.id },
                                    onRequestDate = { quickDateItem = item },
                                )
                            }
                        }
                    }
                }
            }

            // Draggable divider + Rightmost Idea Outline Pane
            if (selectedRoot != null) {
                if (!isDetailFullscreen) {
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    detailFraction = (detailFraction - dragAmount / totalWidthPx).coerceIn(0.32f, 0.72f)
                                }
                            },
                    )
                }

                IdeaOutlinePane(
                    rootItem = selectedRoot,
                    allItems = allItems,
                    isFullscreen = isDetailFullscreen,
                    timeErrorBanner = timeError,
                    onToggleFullscreen = { isDetailFullscreen = !isDetailFullscreen },
                    onClosePane = { selectedRootId = null; isDetailFullscreen = false; timeError = null },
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
                    onShare = { item, asImage ->
                        val outline = TimeConstraintValidator.buildOutline(item.id, allItems)
                        val body = buildString {
                            appendLine(item.title)
                            outline.forEach { appendLine("  ".repeat(it.depth) + "${it.numberLabel}. ${it.item.title}") }
                            if (asImage) appendLine("\n[已生成排版卡片预览]")
                        }
                        onShareText(body)
                    },
                    onStartPomodoro = onStartPomodoro,
                    onSaveTemplate = { item ->
                        val templateCopy = item.copy(
                            id = UUID.randomUUID().toString(),
                            title = "[模板] ${item.title}",
                            isNoteMode = false,
                        )
                        saveWithValidation(templateCopy)
                    },
                    onDuplicate = { item ->
                        val dupId = UUID.randomUUID().toString()
                        saveWithValidation(item.copy(id = dupId, title = "${item.title} (副本)", createdAtMillis = System.currentTimeMillis()))
                    },
                    onPickDateFor = { target -> detailedDateItem = target },
                    modifier = Modifier.weight(if (isDetailFullscreen) 1f else detailFraction),
                )
            }
        }
    }

    // Move Dialog
    moveTargetItem?.let { target ->
        AlertDialog(
            onDismissRequest = { moveTargetItem = null },
            title = { Text("移动想法 / 任务到") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    folders.forEach { folder ->
                        TextButton(
                            onClick = {
                                repository.moveIdeaToFolder(target.id, folder.id)
                                moveTargetItem = null
                                onItemsChanged()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(folder.name, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTargetItem = null }) { Text("取消") }
            },
        )
    }

    // Delete Confirmation Dialog
    deleteTargetId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            title = { Text("确认删除") },
            text = { Text("删除后将同时删除其下所有大纲子项，确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    repository.deleteItemCascade(targetId)
                    if (selectedRootId == targetId) selectedRootId = null
                    deleteTargetId = null
                    onItemsChanged()
                }) { Text("确定", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetId = null }) { Text("取消") }
            },
        )
    }

    // Quick Date Sheet
    quickDateItem?.let { item ->
        QuickDateActionDialog(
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
                    )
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
                    )
                )
            },
        )
    }
}
