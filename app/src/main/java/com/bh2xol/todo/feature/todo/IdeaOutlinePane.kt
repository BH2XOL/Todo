package com.bh2xol.todo.feature.todo

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bh2xol.todo.core.i18n.LocalI18n
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.OutlineNode
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.LocalIsDarkTheme
import com.bh2xol.todo.core.theme.LocalTodoThemePack
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.feature.assistant.MarkdownText
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import kotlinx.coroutines.delay

private class DraftHolder(
    var latestItem: TodoItem,
    var title: String,
    var note: String,
)

/**
 * Minimalist document-style detail & outline pane inspired by Things 3 and Craft.
 * Features borderless title/note editing with 400ms debounced auto-save, real attachments,
 * and full hierarchical subtask CRUD.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaOutlinePane(
    rootItem: TodoItem,
    allItems: List<TodoItem>,
    isFullscreen: Boolean,
    isCompactPhone: Boolean,
    use24Hour: Boolean,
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
    onPickAttachment: (TodoItem) -> Unit,
    onOpenAttachment: (String) -> Unit,
    onRemoveAttachment: (TodoItem, String) -> Unit,
    onToggleCompleteSubtask: (TodoItem) -> Unit = { onUpdateItem(it.toggleComplete()) },
    onMoveSubtask: (firstId: String, secondId: String) -> Unit = { _, _ -> },
    onReorderSubtasks: (orderedIds: List<String>) -> Unit = { _ -> },
    onAddChildWithMeta: ((parentId: String, title: String, priority: Priority, tags: List<String>, startAtMillis: Long?, endAtMillis: Long?, isRangeMode: Boolean, reminderAtMillis: Long?, repeatRule: com.bh2xol.todo.core.model.RepeatRule) -> Unit)? = null,
    firstDayOfWeek: java.time.DayOfWeek = java.time.DayOfWeek.MONDAY,
    modifier: Modifier = Modifier,
) {
    val outlineNodes = remember(rootItem.id, allItems) {
        TimeConstraintValidator.buildOutline(rootItem.id, allItems)
    }
    val siblingsByParent = remember(outlineNodes) {
        outlineNodes.groupBy { it.item.parentId }
    }

    var titleDraft by remember(rootItem.id) { mutableStateOf(rootItem.title) }
    var noteDraft by remember(rootItem.id) { mutableStateOf(rootItem.note) }

    val draftHolder = remember(rootItem.id) {
        DraftHolder(
            latestItem = rootItem,
            title = rootItem.title,
            note = rootItem.note,
        )
    }
    draftHolder.latestItem = rootItem
    draftHolder.title = titleDraft
    draftHolder.note = noteDraft

    val latestOnUpdateItem by rememberUpdatedState(onUpdateItem)

    // 400ms debounced auto-save for title and note edits
    LaunchedEffect(rootItem.id, titleDraft, noteDraft) {
        if (titleDraft != draftHolder.latestItem.title || noteDraft != draftHolder.latestItem.note) {
            delay(400)
            val current = draftHolder.latestItem
            if (titleDraft != current.title || noteDraft != current.note) {
                latestOnUpdateItem(
                    current.copy(
                        title = titleDraft,
                        note = noteDraft,
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    // Flush unsaved edits when switching tasks or closing the pane
    DisposableEffect(rootItem.id) {
        onDispose {
            val current = draftHolder.latestItem
            if (draftHolder.title != current.title || draftHolder.note != current.note) {
                latestOnUpdateItem(
                    current.copy(
                        title = draftHolder.title,
                        note = draftHolder.note,
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun currentDraftItem(): TodoItem = rootItem.copy(
        title = titleDraft,
        note = noteDraft,
    )

    var showPriorityMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var newChildForParentId by remember { mutableStateOf<String?>(null) }
    var newChildTitle by remember { mutableStateOf("") }
    var newChildTags by remember { mutableStateOf("") }
    var newChildPriority by remember { mutableStateOf(Priority.NONE) }
    var newChildDate by remember { mutableStateOf<DateSelectionResult?>(null) }
    var showNewChildDatePicker by remember { mutableStateOf(false) }
    var editingSubtask by remember { mutableStateOf<TodoItem?>(null) }
    var editingSubtaskTitle by remember { mutableStateOf("") }
    var editingSubtaskNote by remember { mutableStateOf("") }
    var editingSubtaskNotePreview by remember { mutableStateOf(false) }
    var notePreviewMode by remember(rootItem.id) { mutableStateOf(false) }
    var draggingSubtaskId by remember { mutableStateOf<String?>(null) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    val rowCentersById = remember { mutableStateMapOf<String, Float>() }
    val haptics = LocalHapticFeedback.current

    val compactPhone = LocalIsCompactPhone.current || isCompactPhone
    val horizontalPad = if (compactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad
    val rootAccent = accessibleAccentColor(rootItem.colorHex)
    val cardBg = cardSurfaceColor()

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Minimalist top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    IconButton(onClick = onClosePane) {
                        Icon(
                            imageVector = if (compactPhone) {
                                Icons.AutoMirrored.Filled.ArrowBack
                            } else {
                                Icons.Default.Close
                            },
                            contentDescription = if (compactPhone) {
                                tr("action.back", "返回")
                            } else {
                                tr("action.close", "关闭")
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(rootAccent),
                    )
                    Text(
                        text = if (rootItem.isNoteMode) {
                            tr("todo.note_mode", "笔记")
                        } else {
                            tr("todo.detail", "详情")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (rootItem.isPinned) {
                        AppSoftBadge(text = tr("action.pin", "置顶"))
                    }
                    if (rootItem.status == TaskStatus.ABANDONED) {
                        AppSoftBadge(
                            text = tr("todo.abandoned", "已放弃"),
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!compactPhone) {
                        IconButton(onClick = onToggleFullscreen) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Default.FullscreenExit
                                } else {
                                    Icons.Default.Fullscreen
                                },
                                contentDescription = tr("action.fullscreen", "全屏"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { showPriorityMenu = true }) {
                            PriorityFlagIcon(priority = rootItem.priority, size = 20.dp)
                        }
                        AppDropdownMenu(
                            expanded = showPriorityMenu,
                            onDismissRequest = { showPriorityMenu = false },
                        ) {
                            listOf(
                                Priority.HIGH to tr("quadrant.q1", "重要且紧急"),
                                Priority.MEDIUM to tr("quadrant.q2", "重要不紧急"),
                                Priority.LOW to tr("quadrant.q3", "紧急不重要"),
                                Priority.NONE to tr("quadrant.q4", "不紧急不重要"),
                            ).forEach { (priority, label) ->
                                DropdownMenuItem(
                                    leadingIcon = { PriorityFlagIcon(priority = priority, size = 18.dp) },
                                    text = { Text(label) },
                                    onClick = {
                                        showPriorityMenu = false
                                        onUpdateItem(
                                            currentDraftItem().copy(
                                                priority = priority,
                                                updatedAtMillis = System.currentTimeMillis(),
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = tr("action.more", "更多"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppDropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                        ) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.PushPin,
                                        contentDescription = null,
                                        tint = if (rootItem.isPinned) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        if (rootItem.isPinned) {
                                            tr("action.unpin", "取消置顶")
                                        } else {
                                            tr("action.pin", "置顶")
                                        },
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateItem(
                                        currentDraftItem().copy(
                                            isPinned = !rootItem.isPinned,
                                            updatedAtMillis = System.currentTimeMillis(),
                                        ),
                                    )
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("action.share", "分享")) },
                                onClick = {
                                    showMoreMenu = false
                                    showShareDialog = true
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (rootItem.status == TaskStatus.ABANDONED) {
                                            Icons.AutoMirrored.Outlined.Undo
                                        } else {
                                            Icons.Outlined.Flag
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        if (rootItem.status == TaskStatus.ABANDONED) {
                                            tr("action.restart", "恢复待办")
                                        } else {
                                            tr("action.abandon", "放弃")
                                        },
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateItem(currentDraftItem().toggleAbandon())
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        text = tr("action.delete", "删除"),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onDeleteItem(rootItem.id)
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = AppSpacing.xs),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountTree,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("todo.add_subtask", "添加子任务")) },
                                onClick = {
                                    showMoreMenu = false
                                    newChildForParentId = rootItem.id
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Timer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("todo.start_pomodoro", "开始专注")) },
                                onClick = {
                                    showMoreMenu = false
                                    onStartPomodoro(currentDraftItem())
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (rootItem.isNoteMode) {
                                            Icons.Outlined.CheckBox
                                        } else {
                                            Icons.Outlined.Description
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        if (rootItem.isNoteMode) {
                                            tr("todo.convert_task", "转为待办")
                                        } else {
                                            tr("todo.convert_note", "转为笔记")
                                        },
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateItem(
                                        currentDraftItem().copy(
                                            isNoteMode = !rootItem.isNoteMode,
                                            updatedAtMillis = System.currentTimeMillis(),
                                        ),
                                    )
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.AttachFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("todo.add_attachment", "添加附件")) },
                                onClick = {
                                    showMoreMenu = false
                                    onPickAttachment(currentDraftItem())
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Tag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("todo.edit_tags", "编辑标签")) },
                                onClick = {
                                    showMoreMenu = false
                                    showTagDialog = true
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkBorder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("todo.save_template", "存为常用")) },
                                onClick = {
                                    showMoreMenu = false
                                    onSaveTemplate(currentDraftItem())
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(tr("todo.create_copy", "创建副本")) },
                                onClick = {
                                    showMoreMenu = false
                                    onDuplicate(currentDraftItem())
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            if (!timeErrorBanner.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = AppSpacing.sm),
                ) {
                    Text(
                        text = timeErrorBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                    )
                }
            }

            // Document-style scrollable body
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    horizontal = horizontalPad,
                    vertical = AppSpacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                // Borderless document title
                item(key = "doc_title") {
                    val isStruck = !rootItem.isNoteMode && rootItem.status.isDoneOrAbandoned
                    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = if (isStruck) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isStruck) TextDecoration.LineThrough else null,
                    )
                    BasicTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        textStyle = titleStyle,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { innerTextField ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (titleDraft.isEmpty()) {
                                    Text(
                                        text = tr("todo.title_placeholder", "无标题"),
                                        style = titleStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }

                // Subtle metadata bar: date/time pill + tag pills
                item(key = "doc_meta") {
                    val hasDate = rootItem.startAtMillis != null || rootItem.endAtMillis != null
                    val dateLabel = formatRangeSummary(
                        item = rootItem,
                        use24Hour = use24Hour,
                        emptyLabel = tr("action.set_date", "日期"),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (hasDate) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                    } else {
                                        cardBg
                                    },
                                )
                                .clickable { onPickDateFor(currentDraftItem()) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = if (hasDate) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasDate) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }

                        rootItem.tags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cardBg)
                                    .clickable { showTagDialog = true }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Borderless calm note editor with Markdown preview toggle (supports tables & checklists)
                item(key = "doc_note") {
                    val noteStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        if (noteDraft.isNotBlank() || rootItem.isNoteMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (rootItem.isNoteMode) {
                                        tr("todo.note_label", "正文")
                                    } else {
                                        tr("todo.remark_label", "备注")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                                NoteModeTogglePill(
                                    isPreview = notePreviewMode,
                                    onToggle = { notePreviewMode = it },
                                )
                            }
                        }
                        if (notePreviewMode && noteDraft.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = if (rootItem.isNoteMode) 160.dp else 56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { notePreviewMode = false },
                                shape = RoundedCornerShape(10.dp),
                                color = cardBg.copy(alpha = 0.65f),
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    MarkdownText(
                                        markdown = noteDraft,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        } else {
                            BasicTextField(
                                value = noteDraft,
                                onValueChange = { noteDraft = it },
                                textStyle = noteStyle,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = if (rootItem.isNoteMode) 220.dp else 72.dp),
                                decorationBox = { innerTextField ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (noteDraft.isEmpty()) {
                                            Text(
                                                text = if (rootItem.isNoteMode) {
                                                    tr("todo.note_placeholder", "写下正文内容...")
                                                } else {
                                                    tr("todo.remark_placeholder", "添加备注（支持 Markdown 表格）...")
                                                },
                                                style = noteStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                            )
                        }
                    }
                }

                // Real attachments section
                if (rootItem.attachments.isNotEmpty()) {
                    item(key = "doc_attachments") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                            Text(
                                text = tr("todo.attachments", "附件"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                rootItem.attachments.forEach { attachment ->
                                    AttachmentChip(
                                        name = extractAttachmentName(attachment),
                                        onOpen = { onOpenAttachment(attachment) },
                                        onRemove = { onRemoveAttachment(currentDraftItem(), attachment) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtasks section (hidden in pure note mode)
                if (!rootItem.isNoteMode) {
                    item(key = "subtasks_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                            Spacer(Modifier.height(AppSpacing.sm))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                ) {
                                    Text(
                                        text = tr("todo.subtasks", "子任务"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (outlineNodes.isNotEmpty()) {
                                        val doneCount = outlineNodes.count { it.item.status.isDoneOrAbandoned }
                                        AppSoftBadge(text = "$doneCount/${outlineNodes.size}")
                                    }
                                }
                                TextButton(
                                    onClick = { newChildForParentId = rootItem.id },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = tr("todo.add_subtask", "添加子任务"),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    items(outlineNodes, key = { it.item.id }) { node ->
                        val siblings = siblingsByParent[node.item.parentId].orEmpty()
                        val siblingIdx = siblings.indexOfFirst { it.item.id == node.item.id }
                        val prevSibling = if (siblingIdx > 0 && canSwapVisualOrder(siblings[siblingIdx - 1].item, node.item)) {
                            siblings[siblingIdx - 1].item
                        } else {
                            null
                        }
                        val nextSibling = if (siblingIdx in 0 until siblings.lastIndex && canSwapVisualOrder(siblings[siblingIdx + 1].item, node.item)) {
                            siblings[siblingIdx + 1].item
                        } else {
                            null
                        }

                        val isDraggingThis = draggingSubtaskId == node.item.id
                        val canDrag = siblings.count { canSwapVisualOrder(it.item, node.item) } > 1

                        OutlineNodeRow(
                            node = node,
                            isCompactPhone = compactPhone,
                            use24Hour = use24Hour,
                            accentColor = rootAccent,
                            isDragging = isDraggingThis,
                            dragOffsetY = if (isDraggingThis) dragAccumulatedY else 0f,
                            canDragReorder = canDrag,
                            onRowCenterY = { centerY -> rowCentersById[node.item.id] = centerY },
                            onDragStart = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                draggingSubtaskId = node.item.id
                                dragAccumulatedY = 0f
                            },
                            onDragDeltaY = { dy ->
                                if (draggingSubtaskId == node.item.id) {
                                    dragAccumulatedY += dy
                                }
                            },
                            onDragEnd = {
                                val activeId = draggingSubtaskId
                                val totalDelta = dragAccumulatedY
                                draggingSubtaskId = null
                                dragAccumulatedY = 0f
                                if (activeId != node.item.id) return@OutlineNodeRow
                                val draggedCenter = rowCentersById[node.item.id] ?: return@OutlineNodeRow
                                val dropCenter = draggedCenter + totalDelta
                                val eligibleSiblings = siblings.filter { canSwapVisualOrder(it.item, node.item) }
                                if (eligibleSiblings.size <= 1) return@OutlineNodeRow

                                val orderedIds = siblings.map { it.item.id }.toMutableList()
                                val fromFullIdx = orderedIds.indexOf(node.item.id)
                                if (fromFullIdx < 0) return@OutlineNodeRow

                                val eligiblePositions = eligibleSiblings.map { s ->
                                    val center = rowCentersById[s.item.id] ?: Float.MAX_VALUE
                                    s.item.id to center
                                }.sortedBy { it.second }
                                val withoutSelf = eligiblePositions.filter { it.first != node.item.id }
                                val targetEligibleSlot = withoutSelf.count { dropCenter > it.second }
                                val targetSiblingId = if (targetEligibleSlot < withoutSelf.size) {
                                    withoutSelf[targetEligibleSlot].first
                                } else {
                                    withoutSelf.lastOrNull()?.first
                                }
                                if (targetSiblingId == null) return@OutlineNodeRow

                                orderedIds.removeAt(fromFullIdx)
                                val anchorIdx = orderedIds.indexOf(targetSiblingId)
                                val insertIdx = if (targetEligibleSlot >= withoutSelf.size) {
                                    (anchorIdx + 1).coerceAtMost(orderedIds.size)
                                } else {
                                    anchorIdx.coerceAtLeast(0)
                                }
                                orderedIds.add(insertIdx, node.item.id)
                                if (orderedIds != siblings.map { it.item.id }) {
                                    onReorderSubtasks(orderedIds)
                                }
                            },
                            onDragCancel = {
                                draggingSubtaskId = null
                                dragAccumulatedY = 0f
                            },
                            onToggle = { onToggleCompleteSubtask(node.item) },
                            onEditTitle = {
                                editingSubtask = node.item
                                editingSubtaskTitle = node.item.title
                                editingSubtaskNote = node.item.note
                                editingSubtaskNotePreview = false
                            },
                            onAddSubChild = { newChildForParentId = node.item.id },
                            onPickDate = { onPickDateFor(node.item) },
                            onCyclePriority = {
                                val next = when (node.item.priority) {
                                    Priority.NONE -> Priority.HIGH
                                    Priority.HIGH -> Priority.MEDIUM
                                    Priority.MEDIUM -> Priority.LOW
                                    Priority.LOW -> Priority.NONE
                                }
                                onUpdateItem(
                                    node.item.copy(
                                        priority = next,
                                        updatedAtMillis = System.currentTimeMillis(),
                                    ),
                                )
                            },
                            onMoveUp = prevSibling?.let { prev -> { onMoveSubtask(prev.id, node.item.id) } },
                            onMoveDown = nextSibling?.let { next -> { onMoveSubtask(node.item.id, next.id) } },
                            onDelete = { onDeleteItem(node.item.id) },
                        )
                    }
                }

                item(key = "doc_bottom_spacer") {
                    Spacer(Modifier.height(AppSpacing.xl))
                }
            }
        }
    }

    // Add subtask / nested child dialog (with optional skippable time, tags & priority)
    if (newChildForParentId != null) {
        val isRootChild = newChildForParentId == rootItem.id
        fun resetNewChild() {
            newChildForParentId = null
            newChildTitle = ""
            newChildTags = ""
            newChildPriority = Priority.NONE
            newChildDate = null
        }
        AppAlertDialog(
            onDismissRequest = { resetNewChild() },
            title = {
                Text(
                    if (isRootChild) {
                        tr("todo.add_subtask", "添加子任务")
                    } else {
                        tr("todo.add_child_task", "添加下级任务")
                    },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    OutlinedTextField(
                        value = newChildTitle,
                        onValueChange = { newChildTitle = it },
                        placeholder = { Text(tr("todo.subtask_placeholder", "输入子任务内容")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newChildTags,
                        onValueChange = { newChildTags = it },
                        placeholder = { Text("标签（可选，逗号分隔）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        val dateSummary = newChildDate?.startAtMillis?.let { s ->
                            val e = newChildDate?.endAtMillis
                            if (e != null && e > s) {
                                "${AppTimeFormatter.formatDateTime(s, use24Hour)} ~ ${AppTimeFormatter.formatDateTime(e, use24Hour)}"
                            } else {
                                AppTimeFormatter.formatDateTime(s, use24Hour)
                            }
                        } ?: "时间（可选）"
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (newChildDate?.startAtMillis != null) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                )
                                .clickable { showNewChildDatePicker = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = if (newChildDate?.startAtMillis != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = dateSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (newChildDate?.startAtMillis != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (newChildPriority != Priority.NONE) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                )
                                .clickable {
                                    newChildPriority = when (newChildPriority) {
                                        Priority.NONE -> Priority.HIGH
                                        Priority.HIGH -> Priority.MEDIUM
                                        Priority.MEDIUM -> Priority.LOW
                                        Priority.LOW -> Priority.NONE
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PriorityFlagIcon(priority = newChildPriority, size = 14.dp)
                            Text(
                                text = when (newChildPriority) {
                                    Priority.HIGH -> tr("quadrant.q1", "重要且紧急")
                                    Priority.MEDIUM -> tr("quadrant.q2", "重要不紧急")
                                    Priority.LOW -> tr("quadrant.q3", "紧急不重要")
                                    Priority.NONE -> "优先级（可选）"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parent = newChildForParentId
                        val trimmed = newChildTitle.trim()
                        if (parent != null && trimmed.isNotEmpty()) {
                            val parsedTags = newChildTags
                                .split(",", "，", " ")
                                .map { it.trim().removePrefix("#") }
                                .filter { it.isNotBlank() }
                                .distinct()
                            val metaCallback = onAddChildWithMeta
                            if (metaCallback != null) {
                                metaCallback(
                                    parent,
                                    trimmed,
                                    newChildPriority,
                                    parsedTags,
                                    newChildDate?.startAtMillis,
                                    newChildDate?.endAtMillis,
                                    newChildDate?.isRangeMode ?: false,
                                    newChildDate?.reminderAtMillis,
                                    newChildDate?.repeatRule ?: com.bh2xol.todo.core.model.RepeatRule.NONE,
                                )
                            } else {
                                onAddChild(parent, trimmed)
                            }
                        }
                        resetNewChild()
                    },
                ) {
                    Text(tr("action.confirm", "确定"))
                }
            },
            dismissButton = {
                TextButton(onClick = { resetNewChild() }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    if (showNewChildDatePicker) {
        DetailedDatePickerDialog(
            initialStartMillis = newChildDate?.startAtMillis,
            initialEndMillis = newChildDate?.endAtMillis,
            initialRangeMode = newChildDate?.isRangeMode ?: false,
            initialReminderMillis = newChildDate?.reminderAtMillis,
            initialRepeat = newChildDate?.repeatRule ?: com.bh2xol.todo.core.model.RepeatRule.NONE,
            firstDayOfWeek = firstDayOfWeek,
            use24Hour = use24Hour,
            onDismiss = { showNewChildDatePicker = false },
            onConfirm = { res ->
                newChildDate = res
                showNewChildDatePicker = false
            },
        )
    }

    // Edit subtask title & note dialog (with Markdown preview)
    editingSubtask?.let { target ->
        AppAlertDialog(
            onDismissRequest = {
                editingSubtask = null
                editingSubtaskTitle = ""
                editingSubtaskNote = ""
                editingSubtaskNotePreview = false
            },
            title = { Text(tr("todo.edit_subtask", "编辑子任务")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    OutlinedTextField(
                        value = editingSubtaskTitle,
                        onValueChange = { editingSubtaskTitle = it },
                        label = { Text(tr("todo.title", "标题")) },
                        placeholder = { Text(tr("todo.subtask_placeholder", "输入子任务内容")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr("todo.remark_label", "备注"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NoteModeTogglePill(
                            isPreview = editingSubtaskNotePreview,
                            onToggle = { editingSubtaskNotePreview = it },
                        )
                    }
                    if (editingSubtaskNotePreview) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp, max = 260.dp)
                                .clickable { editingSubtaskNotePreview = false },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                if (editingSubtaskNote.isBlank()) {
                                    Text(
                                        text = "暂无备注内容",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    )
                                } else {
                                    MarkdownText(
                                        markdown = editingSubtaskNote,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = editingSubtaskNote,
                            onValueChange = { editingSubtaskNote = it },
                            placeholder = { Text("添加备注（支持 Markdown 表格与待办）...") },
                            minLines = 3,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmedTitle = editingSubtaskTitle.trim().ifEmpty { target.title }
                        val updatedNote = editingSubtaskNote
                        if (trimmedTitle != target.title || updatedNote != target.note) {
                            onUpdateItem(
                                target.copy(
                                    title = trimmedTitle,
                                    note = updatedNote,
                                    updatedAtMillis = System.currentTimeMillis(),
                                ),
                            )
                        }
                        editingSubtask = null
                        editingSubtaskTitle = ""
                        editingSubtaskNote = ""
                        editingSubtaskNotePreview = false
                    },
                ) {
                    Text(tr("action.save", "保存"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingSubtask = null
                        editingSubtaskTitle = ""
                        editingSubtaskNote = ""
                        editingSubtaskNotePreview = false
                    },
                ) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    // Share format dialog
    if (showShareDialog) {
        AppAlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text(tr("action.share", "分享")) },
            text = { Text(tr("todo.share_prompt", "选择分享方式")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showShareDialog = false
                        onShare(currentDraftItem(), true)
                    },
                ) {
                    Text(tr("action.share_image", "分享卡片图片"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showShareDialog = false
                        onShare(currentDraftItem(), false)
                    },
                ) {
                    Text(tr("action.share_text", "分享文本"))
                }
            },
        )
    }

    // Edit tags dialog
    if (showTagDialog) {
        var tagInput by remember(rootItem.id, showTagDialog) {
            mutableStateOf(rootItem.tags.joinToString(", "))
        }
        AppAlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(tr("todo.edit_tags", "编辑标签")) },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    placeholder = { Text(tr("todo.tags_placeholder", "用逗号分隔多个标签")) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val tags = tagInput
                            .split(",", "，")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                        onUpdateItem(
                            currentDraftItem().copy(
                                tags = tags,
                                updatedAtMillis = System.currentTimeMillis(),
                            ),
                        )
                        showTagDialog = false
                    },
                ) {
                    Text(tr("action.confirm", "确定"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

@Composable
private fun AttachmentChip(
    name: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cardSurfaceColor())
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Default.AttachFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = tr("action.delete", "删除"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun NoteModeTogglePill(
    isPreview: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(false to "编辑", true to "预览").forEach { (preview, label) ->
            val selected = isPreview == preview
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    )
                    .clickable { onToggle(preview) }
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun OutlineNodeRow(
    node: OutlineNode,
    isCompactPhone: Boolean,
    use24Hour: Boolean,
    accentColor: Color,
    isDragging: Boolean,
    dragOffsetY: Float,
    canDragReorder: Boolean,
    onRowCenterY: (Float) -> Unit,
    onDragStart: () -> Unit,
    onDragDeltaY: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onToggle: () -> Unit,
    onEditTitle: () -> Unit,
    onAddSubChild: () -> Unit,
    onPickDate: () -> Unit,
    onCyclePriority: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val item = node.item
    val isDone = item.status.isDoneOrAbandoned
    var showRowMenu by remember { mutableStateOf(false) }
    val isEnglish = LocalI18n.current.pack?.locale?.startsWith("en", ignoreCase = true) == true
    val moveUpLabel = tr("todo.move_up", if (isEnglish) "Move up" else "上移")
    val moveDownLabel = tr("todo.move_down", if (isEnglish) "Move down" else "下移")
    val indentDp = (minOf(node.depth, 3) * (if (isCompactPhone) 12 else 18)).dp

    val pack = LocalTodoThemePack.current
    val isDark = LocalIsDarkTheme.current
    val palette = if (isDark) pack.dark else pack.light
    val priorityColor: Color? = when (item.priority) {
        Priority.HIGH -> Color(palette.quadrantHigh)
        Priority.MEDIUM -> Color(palette.quadrantMedium)
        Priority.LOW -> Color(palette.quadrantLow)
        Priority.NONE -> null
    }
    val baseCard = cardSurfaceColor()
    val rowBg = if (!isDone && priorityColor != null) {
        val washAlpha = if (isDark) 0.11f else 0.055f
        Color(
            red = baseCard.red * (1f - washAlpha) + priorityColor.red * washAlpha,
            green = baseCard.green * (1f - washAlpha) + priorityColor.green * washAlpha,
            blue = baseCard.blue * (1f - washAlpha) + priorityColor.blue * washAlpha,
            alpha = baseCard.alpha,
        )
    } else {
        baseCard
    }
    val labelTint = if (!isDone && priorityColor != null) priorityColor else accentColor

    val dragModifier = if (canDragReorder) {
        Modifier.pointerInput(item.id) {
            detectDragGesturesAfterLongPress(
                onDragStart = { onDragStart() },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragCancel() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onDragDeltaY(dragAmount.y)
                },
            )
        }
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp)
            .zIndex(if (isDragging) 1f else 0f)
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                onRowCenterY(bounds.top + bounds.height * 0.5f)
            }
            .graphicsLayer {
                translationY = dragOffsetY
                scaleX = if (isDragging) 1.015f else 1f
                scaleY = if (isDragging) 1.015f else 1f
                shadowElevation = if (isDragging) 12f else 0f
            }
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .then(
                if (isDragging) {
                    Modifier.border(
                        width = 1.2.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                    )
                } else {
                    Modifier
                }
            )
            .then(dragModifier)
            .padding(start = if (!isDone && priorityColor != null) 0.dp else 2.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isDone && priorityColor != null) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(priorityColor),
            )
        }
        val checkAccent = priorityColor ?: MaterialTheme.colorScheme.primary
        CircularTaskCheck(
            checked = isDone,
            accentColor = checkAccent,
            onClick = onToggle,
            circleSize = if (node.depth >= 1) 18.dp else 20.dp,
            touchTargetSize = if (isCompactPhone) 34.dp else 38.dp,
        )
        Text(
            text = node.numberLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (!isDone && priorityColor != null) FontWeight.SemiBold else FontWeight.Normal,
            color = labelTint,
            modifier = Modifier.padding(end = 6.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onEditTitle)
                .padding(vertical = 6.dp, horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isDone) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val hasDate = item.startAtMillis != null || item.endAtMillis != null
            val hasNote = item.note.isNotBlank()
            if (hasDate || hasNote) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasDate) {
                        Text(
                            text = formatRangeSummary(item = item, use24Hour = use24Hour, emptyLabel = ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (hasNote) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = "含备注",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
        // Single priority flag indicator (click to cycle priority)
        IconButton(onClick = onCyclePriority, modifier = Modifier.size(if (isCompactPhone) 28.dp else 30.dp)) {
            PriorityFlagIcon(priority = item.priority, size = if (isCompactPhone) 14.dp else 15.dp)
        }
        if (!isCompactPhone) {
            IconButton(onClick = onPickDate, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = tr("date.time", "时间"),
                    tint = if (item.startAtMillis != null || item.endAtMillis != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    },
                    modifier = Modifier.size(15.dp),
                )
            }
            if (canDragReorder) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = "长按拖动排序",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Box {
            IconButton(
                onClick = { showRowMenu = true },
                modifier = Modifier.size(if (isCompactPhone) 32.dp else 30.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = tr("action.more", "更多"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp),
                )
            }
            AppDropdownMenu(
                expanded = showRowMenu,
                onDismissRequest = { showRowMenu = false },
            ) {
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    text = { Text(tr("todo.edit_subtask", "编辑标题与备注")) },
                    onClick = {
                        showRowMenu = false
                        onEditTitle()
                    },
                )
                if (isCompactPhone) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        text = { Text(tr("action.set_date", "日期")) },
                        onClick = {
                            showRowMenu = false
                            onPickDate()
                        },
                    )
                }
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    text = { Text(tr("todo.add_child_task", "添加下级任务")) },
                    onClick = {
                        showRowMenu = false
                        onAddSubChild()
                    },
                )
                if (onMoveUp != null || onMoveDown != null) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        text = { Text(moveUpLabel) },
                        enabled = onMoveUp != null,
                        onClick = {
                            showRowMenu = false
                            onMoveUp?.invoke()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        text = { Text(moveDownLabel) },
                        enabled = onMoveDown != null,
                        onClick = {
                            showRowMenu = false
                            onMoveDown?.invoke()
                        },
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = AppSpacing.xs),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    text = {
                        Text(
                            text = tr("action.delete", "删除"),
                            color = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        showRowMenu = false
                        onDelete()
                    },
                )
            }
        }
    }
}

private fun canSwapVisualOrder(a: TodoItem, b: TodoItem): Boolean =
    a.status.isDoneOrAbandoned == b.status.isDoneOrAbandoned &&
        a.isPinned == b.isPinned

private fun formatRangeSummary(
    item: TodoItem,
    use24Hour: Boolean,
    emptyLabel: String,
): String {
    val start = item.startAtMillis?.let { AppTimeFormatter.formatDateTime(it, use24Hour) }
    val end = item.endAtMillis?.let { AppTimeFormatter.formatDateTime(it, use24Hour) }
    return when {
        start != null && end != null -> "$start ~ $end"
        start != null -> start
        end != null -> "~ $end"
        else -> emptyLabel
    }
}

private fun extractAttachmentName(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val pipeIdx = trimmed.indexOf('|')
    if (pipeIdx > 0) {
        val displayName = trimmed.substring(0, pipeIdx).trim()
        if (displayName.isNotEmpty()) return displayName
    }
    val uriPart = if (pipeIdx >= 0) trimmed.substring(pipeIdx + 1) else trimmed
    val decoded = runCatching { Uri.decode(uriPart) }.getOrDefault(uriPart)
    val lastSegment = decoded
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('/')
        .substringAfterLast(':')
        .trim()
    return lastSegment.ifEmpty { uriPart }
}
