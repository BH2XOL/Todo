package com.bh2xol.todo.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TimeValidationResult
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.core.ui.LocalAppSnackbarHostState
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.core.ui.showUndoSnackbar
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import com.bh2xol.todo.feature.todo.DateSelectionResult
import com.bh2xol.todo.feature.todo.DetailedDatePickerDialog
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.util.UUID

/**
 * Draft state held while a time edit violates parent/child constraints.
 */
private data class TimeConflictDraft(
    val proposedStartMillis: Long?,
    val proposedEndMillis: Long?,
    val isRangeMode: Boolean,
    val reminderAtMillis: Long?,
    val repeatRule: com.bh2xol.todo.core.model.RepeatRule,
    val reason: TimeValidationResult,
)

/**
 * Right-side floating inspector popover for Pad / wide screens (>= 600dp),
 * gracefully falling back to a ModalBottomSheet on compact phones (< 600dp).
 *
 * Works identically for both root parent tasks and nested subtasks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarInspectorPopover(
    item: TodoItem?,
    allItems: List<TodoItem>,
    folders: List<TodoFolder>,
    repository: TodoRepository,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    use24Hour: Boolean = true,
    onSelectItem: (String) -> Unit,
    onOpenFullDetail: (TodoItem) -> Unit,
    onItemsChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isCompact = LocalIsCompactPhone.current
    var retainedItem by remember { mutableStateOf(item) }
    if (item != null) {
        retainedItem = item
    }

    if (isCompact) {
        val current = item ?: return
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f),
            tonalElevation = 0.dp,
        ) {
            InspectorBody(
                item = current,
                allItems = allItems,
                folders = folders,
                repository = repository,
                firstDayOfWeek = firstDayOfWeek,
                use24Hour = use24Hour,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .imePadding(),
                onSelectItem = onSelectItem,
                onOpenFullDetail = onOpenFullDetail,
                onItemsChanged = onItemsChanged,
                onDismiss = onDismiss,
            )
        }
        return
    }

    // Pad / wide screen: right-side floating card with soft-mist scrim and swipe-right dismiss.
    val visible = item != null
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(visible) {
        if (!visible) {
            dragOffsetX = 0f
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxH = maxHeight
        val panelWidth = if (maxWidth < 720.dp) 320.dp else 360.dp

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.12f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp, top = 12.dp, bottom = 16.dp),
            enter = slideInHorizontally(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                initialOffsetX = { it / 3 },
            ) + fadeIn(tween(220)),
            exit = slideOutHorizontally(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                targetOffsetX = { it / 3 },
            ) + fadeOut(tween(180)),
        ) {
            val activeItem = item ?: retainedItem ?: return@AnimatedVisibility
            Surface(
                modifier = Modifier
                    .width(panelWidth)
                    .heightIn(max = (maxH - 48.dp).coerceAtLeast(320.dp))
                    .imePadding()
                    .graphicsLayer { translationX = dragOffsetX }
                    .pointerInput(activeItem.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffsetX > dismissThresholdPx) {
                                    onDismiss()
                                }
                                dragOffsetX = 0f
                            },
                            onDragCancel = { dragOffsetX = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragOffsetX = (dragOffsetX + dragAmount).coerceAtLeast(0f)
                            },
                        )
                    }
                    // Consume taps inside the card so they don't fall through to the scrim.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(20.dp),
                color = cardSurfaceColor(MaterialTheme.colorScheme.surfaceContainerLow),
                tonalElevation = 0.dp,
                shadowElevation = 8.dp,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                ),
            ) {
                InspectorBody(
                    item = activeItem,
                    allItems = allItems,
                    folders = folders,
                    repository = repository,
                    firstDayOfWeek = firstDayOfWeek,
                    use24Hour = use24Hour,
                    modifier = Modifier.fillMaxWidth(),
                    onSelectItem = onSelectItem,
                    onOpenFullDetail = onOpenFullDetail,
                    onItemsChanged = onItemsChanged,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectorBody(
    item: TodoItem,
    allItems: List<TodoItem>,
    folders: List<TodoFolder>,
    repository: TodoRepository,
    firstDayOfWeek: DayOfWeek,
    use24Hour: Boolean,
    modifier: Modifier = Modifier,
    onSelectItem: (String) -> Unit,
    onOpenFullDetail: (TodoItem) -> Unit,
    onItemsChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val snackbarHostState = LocalAppSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val itemsById = remember(allItems) { allItems.associateBy { it.id } }

    var showDatePicker by remember(item.id) { mutableStateOf(false) }
    var showAddTagDialog by remember(item.id) { mutableStateOf(false) }
    var timeConflict by remember(item.id) { mutableStateOf<TimeConflictDraft?>(null) }

    AnimatedContent(
        targetState = item,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
        contentKey = { it.id },
        label = "inspector_content",
    ) { current ->
        val parent = current.parentId?.let { itemsById[it] }
        val rootId = remember(current.id, itemsById) { TimeConstraintValidator.findRootId(current.id, itemsById) }
        val rootColorHex = itemsById[rootId]?.colorHex ?: current.colorHex
        val directChildren = remember(current.id, allItems) {
            TimeConstraintValidator.sortByPriority(allItems.filter { it.parentId == current.id })
        }
        val completedChildCount = directChildren.count { it.status.isDoneOrAbandoned }
        val folderName = remember(current.folderId, folders) {
            folders.firstOrNull { it.id == current.folderId }?.name
        }

        var draftTitle by remember(current.id, current.title) { mutableStateOf(current.title) }
        var newSubtaskTitle by remember(current.id) { mutableStateOf("") }

        fun saveTitleIfChanged() {
            val trimmed = draftTitle.trim()
            if (trimmed.isEmpty()) {
                draftTitle = current.title
                return
            }
            if (trimmed != current.title) {
                val res = repository.saveItem(
                    current.copy(title = trimmed, updatedAtMillis = System.currentTimeMillis())
                )
                if (res is SaveItemResult.Success) {
                    onItemsChanged()
                }
            }
        }

        fun applyDateResult(selection: DateSelectionResult) {
            val candidate = current.copy(
                startAtMillis = selection.startAtMillis,
                endAtMillis = selection.endAtMillis,
                isRangeMode = selection.isRangeMode,
                reminderAtMillis = selection.reminderAtMillis,
                repeatRule = selection.repeatRule,
                updatedAtMillis = System.currentTimeMillis(),
            )
            when (val res = repository.saveItem(candidate)) {
                is SaveItemResult.Success -> {
                    timeConflict = null
                    onItemsChanged()
                }
                is SaveItemResult.InvalidTime -> {
                    timeConflict = TimeConflictDraft(
                        proposedStartMillis = selection.startAtMillis,
                        proposedEndMillis = selection.endAtMillis,
                        isRangeMode = selection.isRangeMode,
                        reminderAtMillis = selection.reminderAtMillis,
                        repeatRule = selection.repeatRule,
                        reason = res.reason,
                    )
                }
            }
        }

        val undoActionLabel = tr("action.undo", "撤销")
        val completedPrefix = tr("toast.task_completed_prefix", "已完成")
        val reopenedPrefix = tr("toast.task_reopened_prefix", "已恢复")
        val deletedPrefix = tr("toast.task_deleted_prefix", "已删除")

        fun toggleCompleteWithUndo(target: TodoItem) {
            val previous = target
            val toggled = target.toggleComplete()
            when (repository.saveItem(toggled)) {
                is SaveItemResult.Success -> {
                    onItemsChanged()
                    if (snackbarHostState != null) {
                        scope.launch {
                            val msg = if (toggled.status == TaskStatus.COMPLETED) {
                                "$completedPrefix「${target.title}」"
                            } else {
                                "$reopenedPrefix「${target.title}」"
                            }
                            snackbarHostState.showUndoSnackbar(
                                message = msg,
                                actionLabel = undoActionLabel,
                                onUndo = {
                                    repository.saveItem(previous)
                                    onItemsChanged()
                                },
                            )
                        }
                    }
                }
                is SaveItemResult.InvalidTime -> Unit
            }
        }

        fun deleteWithUndo(target: TodoItem, closeInspector: Boolean) {
            val subtree = listOf(target) + TimeConstraintValidator.collectDescendants(target.id, allItems)
            repository.deleteItemCascade(target.id)
            onItemsChanged()
            if (closeInspector) {
                onDismiss()
            }
            if (snackbarHostState != null) {
                scope.launch {
                    snackbarHostState.showUndoSnackbar(
                        message = "$deletedPrefix「${target.title}」",
                        actionLabel = undoActionLabel,
                        onUndo = {
                            repository.restoreItemSubtree(subtree)
                            onItemsChanged()
                        },
                    )
                }
            }
        }

        fun quickAddSubtask() {
            val trimmed = newSubtaskTitle.trim()
            if (trimmed.isEmpty()) return
            val child = TodoItem(
                id = UUID.randomUUID().toString(),
                folderId = current.folderId,
                parentId = current.id,
                title = trimmed,
                colorHex = rootColorHex,
                sortOrder = directChildren.size,
            )
            if (repository.saveItem(child) is SaveItemResult.Success) {
                newSubtaskTitle = ""
                onItemsChanged()
            }
        }

        Column(modifier = modifier) {
            // 1. Fixed Header: breadcrumb / root badge + open full detail + close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = AppSpacing.lg, end = AppSpacing.sm, top = AppSpacing.md, bottom = AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (parent != null) {
                    Surface(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectItem(parent.id) },
                        shape = RoundedCornerShape(8.dp),
                        color = Color(rootColorHex).copy(alpha = 0.12f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(rootColorHex)),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "父任务：${parent.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppSoftBadge(
                            text = tr("calendar.root_task", "根任务"),
                            containerColor = Color(rootColorHex).copy(alpha = 0.14f),
                            contentColor = Color(rootColorHex),
                        )
                        if (!folderName.isNullOrBlank()) {
                            Text(
                                text = folderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onOpenFullDetail(current) },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = tr("calendar.open_detail", "打开完整详情"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("action.close", "关闭"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Scrollable middle section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                // 2. Title & Completion row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    InspectorCheckCircle(
                        checked = current.status.isDoneOrAbandoned,
                        accentColor = Color(rootColorHex),
                        onClick = { toggleCompleteWithUndo(current) },
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    BasicTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { state ->
                                if (!state.isFocused) {
                                    saveTitleIfChanged()
                                }
                            },
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = if (current.status.isDoneOrAbandoned) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textDecoration = if (current.status.isDoneOrAbandoned) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                        ),
                        maxLines = 3,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                saveTitleIfChanged()
                                focusManager.clearFocus()
                            },
                        ),
                    )
                }

                // 3. Time / Date range editor + inline conflict feedback
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    val timeLabel = formatInspectorTimeRange(
                        startAtMillis = current.startAtMillis,
                        endAtMillis = current.endAtMillis,
                        use24Hour = use24Hour,
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.md, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (current.startAtMillis != null || current.endAtMillis != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (current.startAtMillis != null || current.endAtMillis != null) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (current.startAtMillis != null || current.endAtMillis != null) {
                                IconButton(
                                    onClick = {
                                        applyDateResult(
                                            DateSelectionResult(
                                                startAtMillis = null,
                                                endAtMillis = null,
                                                isRangeMode = false,
                                                reminderAtMillis = null,
                                                repeatRule = com.bh2xol.todo.core.model.RepeatRule.NONE,
                                            )
                                        )
                                    },
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = tr("date.clear", "清除日期"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (parent != null && (parent.startAtMillis != null || parent.endAtMillis != null)) {
                        Text(
                            text = "父任务范围：${
                                formatInspectorTimeRange(
                                    startAtMillis = parent.startAtMillis,
                                    endAtMillis = parent.endAtMillis,
                                    use24Hour = use24Hour,
                                )
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    // Inline TimeValidationResult conflict warning + quick-fix actions
                    AnimatedVisibility(visible = timeConflict != null) {
                        val conflict = timeConflict ?: return@AnimatedVisibility
                        TimeConflictInlineCard(
                            conflict = conflict,
                            itemsById = itemsById,
                            use24Hour = use24Hour,
                            onJumpToChild = { childId -> onSelectItem(childId) },
                            onDismissConflict = { timeConflict = null },
                            onFixOrderPlusHour = {
                                val start = conflict.proposedStartMillis ?: return@TimeConflictInlineCard
                                applyDateResult(
                                    DateSelectionResult(
                                        startAtMillis = start,
                                        endAtMillis = start + 3_600_000L,
                                        isRangeMode = true,
                                        reminderAtMillis = conflict.reminderAtMillis,
                                        repeatRule = conflict.repeatRule,
                                    )
                                )
                            },
                            onClampToParentStart = { parentStart ->
                                val end = conflict.proposedEndMillis?.coerceAtLeast(parentStart)
                                applyDateResult(
                                    DateSelectionResult(
                                        startAtMillis = parentStart,
                                        endAtMillis = end,
                                        isRangeMode = conflict.isRangeMode,
                                        reminderAtMillis = conflict.reminderAtMillis,
                                        repeatRule = conflict.repeatRule,
                                    )
                                )
                            },
                            onClampToParentEnd = { parentEnd ->
                                val start = conflict.proposedStartMillis?.coerceAtMost(parentEnd)
                                applyDateResult(
                                    DateSelectionResult(
                                        startAtMillis = start,
                                        endAtMillis = parentEnd,
                                        isRangeMode = conflict.isRangeMode,
                                        reminderAtMillis = conflict.reminderAtMillis,
                                        repeatRule = conflict.repeatRule,
                                    )
                                )
                            },
                            onExpandParent = { parentId, newStart, newEnd ->
                                val ancestor = itemsById[parentId] ?: return@TimeConflictInlineCard
                                val updatedParent = ancestor.copy(
                                    startAtMillis = newStart?.let { s ->
                                        ancestor.startAtMillis?.let { minOf(it, s) } ?: s
                                    } ?: ancestor.startAtMillis,
                                    endAtMillis = newEnd?.let { e ->
                                        ancestor.endAtMillis?.let { maxOf(it, e) } ?: e
                                    } ?: ancestor.endAtMillis,
                                    isRangeMode = true,
                                    updatedAtMillis = System.currentTimeMillis(),
                                )
                                when (val parentRes = repository.saveItem(updatedParent)) {
                                    is SaveItemResult.Success -> {
                                        onItemsChanged()
                                        applyDateResult(
                                            DateSelectionResult(
                                                startAtMillis = conflict.proposedStartMillis,
                                                endAtMillis = conflict.proposedEndMillis,
                                                isRangeMode = conflict.isRangeMode,
                                                reminderAtMillis = conflict.reminderAtMillis,
                                                repeatRule = conflict.repeatRule,
                                            )
                                        )
                                    }
                                    is SaveItemResult.InvalidTime -> {
                                        timeConflict = conflict.copy(reason = parentRes.reason)
                                    }
                                }
                            },
                            onExpandToIncludeChildren = { conflictingIds ->
                                val children = conflictingIds.mapNotNull { itemsById[it] }
                                val minStart = listOfNotNull(
                                    conflict.proposedStartMillis,
                                    *children.map { it.startAtMillis ?: it.endAtMillis }.toTypedArray(),
                                ).minOrNull()
                                val maxEnd = listOfNotNull(
                                    conflict.proposedEndMillis,
                                    *children.map { it.endAtMillis ?: it.startAtMillis }.toTypedArray(),
                                ).maxOrNull()
                                applyDateResult(
                                    DateSelectionResult(
                                        startAtMillis = minStart,
                                        endAtMillis = maxEnd,
                                        isRangeMode = true,
                                        reminderAtMillis = conflict.reminderAtMillis,
                                        repeatRule = conflict.repeatRule,
                                    )
                                )
                            },
                        )
                    }
                }

                // 4. Quick properties: Priority, Tags, Color
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    // Priority 4-level pills
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            Priority.HIGH to tr("priority.high", "高"),
                            Priority.MEDIUM to tr("priority.medium", "中"),
                            Priority.LOW to tr("priority.low", "低"),
                            Priority.NONE to tr("priority.none", "无"),
                        ).forEach { (priority, label) ->
                            val selected = current.priority == priority
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (current.priority != priority) {
                                            repository.saveItem(
                                                current.copy(
                                                    priority = priority,
                                                    updatedAtMillis = System.currentTimeMillis(),
                                                )
                                            )
                                            onItemsChanged()
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = if (selected) {
                                    BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                                } else {
                                    null
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    PriorityFlagIcon(priority = priority, size = 13.dp)
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Tags row
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        current.tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("action.remove", "移除"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                repository.saveItem(
                                                    current.copy(
                                                        tags = current.tags.filterNot { it == tag },
                                                        updatedAtMillis = System.currentTimeMillis(),
                                                    )
                                                )
                                                onItemsChanged()
                                            },
                                    )
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showAddTagDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = tr("calendar.add_tag", "标签"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    // Color palette (editable for root tasks; inherited hint for subtasks)
                    if (current.parentId == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DefaultParentPalette.colors.forEach { hex ->
                                val selected = current.colorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .then(
                                            if (selected) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable {
                                            if (current.colorHex != hex) {
                                                repository.saveItem(
                                                    current.copy(
                                                        colorHex = hex,
                                                        updatedAtMillis = System.currentTimeMillis(),
                                                    )
                                                )
                                                onItemsChanged()
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(rootColorHex)),
                            )
                            Text(
                                text = tr("calendar.color_inherited", "跟随父任务颜色"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // 5. Subtasks quick list & quick-add input
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "子任务 ($completedChildCount/${directChildren.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    directChildren.forEach { child ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
                                .clickable { onSelectItem(child.id) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InspectorCheckCircle(
                                checked = child.status.isDoneOrAbandoned,
                                accentColor = Color(rootColorHex),
                                onClick = { toggleCompleteWithUndo(child) },
                                sizeDp = 18,
                            )
                            Text(
                                text = child.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (child.status.isDoneOrAbandoned) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textDecoration = if (child.status.isDoneOrAbandoned) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                },
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = { deleteWithUndo(child, closeInspector = false) },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = tr("action.delete", "删除"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    // Quick add subtask row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        BasicTextField(
                            value = newSubtaskTitle,
                            onValueChange = { newSubtaskTitle = it },
                            modifier = Modifier.weight(1f),
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { quickAddSubtask() }),
                            decorationBox = { inner ->
                                if (newSubtaskTitle.isEmpty()) {
                                    Text(
                                        text = tr("calendar.add_subtask_hint", "添加子任务…"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                inner()
                            },
                        )
                        if (newSubtaskTitle.isNotBlank()) {
                            Text(
                                text = tr("action.add", "添加"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { quickAddSubtask() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 6. Fixed Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    TextButton(
                        onClick = { deleteWithUndo(current, closeInspector = true) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = tr("action.delete_task", "删除"),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    TextButton(
                        onClick = {
                            val copied = repository.duplicateSubtree(
                                rootId = current.id,
                                titleTransform = { "${it} 副本" },
                            )
                            if (copied != null) {
                                onItemsChanged()
                                onSelectItem(copied.id)
                                if (snackbarHostState != null) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("已复制「${current.title}」")
                                    }
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = tr("todo.create_copy", "复制一份"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                TextButton(
                    onClick = { onOpenFullDetail(current) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = tr("calendar.open_full_detail", "完整详情 →"),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        if (showDatePicker) {
            DetailedDatePickerDialog(
                initialStartMillis = timeConflict?.proposedStartMillis ?: current.startAtMillis,
                initialEndMillis = timeConflict?.proposedEndMillis ?: current.endAtMillis,
                initialRangeMode = timeConflict?.isRangeMode ?: current.isRangeMode,
                initialReminderMillis = timeConflict?.reminderAtMillis ?: current.reminderAtMillis,
                initialRepeat = timeConflict?.repeatRule ?: current.repeatRule,
                firstDayOfWeek = firstDayOfWeek,
                use24Hour = use24Hour,
                onDismiss = { showDatePicker = false },
                onConfirm = { applyDateResult(it) },
            )
        }

        if (showAddTagDialog) {
            var tagInput by remember { mutableStateOf("") }
            AppAlertDialog(
                onDismissRequest = { showAddTagDialog = false },
                title = { Text(tr("calendar.add_tag_title", "添加标签")) },
                text = {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        singleLine = true,
                        placeholder = { Text(tr("calendar.tag_placeholder", "输入标签名")) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                dismissButton = {
                    TextButton(onClick = { showAddTagDialog = false }) {
                        Text(tr("action.cancel", "取消"))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val clean = tagInput.trim().removePrefix("#")
                            if (clean.isNotEmpty() && clean !in current.tags) {
                                repository.saveItem(
                                    current.copy(
                                        tags = current.tags + clean,
                                        updatedAtMillis = System.currentTimeMillis(),
                                    )
                                )
                                onItemsChanged()
                            }
                            showAddTagDialog = false
                        },
                    ) {
                        Text(tr("action.confirm", "确定"))
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeConflictInlineCard(
    conflict: TimeConflictDraft,
    itemsById: Map<String, TodoItem>,
    use24Hour: Boolean,
    onJumpToChild: (String) -> Unit,
    onDismissConflict: () -> Unit,
    onFixOrderPlusHour: () -> Unit,
    onClampToParentStart: (Long) -> Unit,
    onClampToParentEnd: (Long) -> Unit,
    onExpandParent: (parentId: String, newStart: Long?, newEnd: Long?) -> Unit,
    onExpandToIncludeChildren: (List<String>) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                val message = when (val r = conflict.reason) {
                    is TimeValidationResult.InvalidOrder -> "开始时间不能晚于结束时间"
                    is TimeValidationResult.StartsBeforeParent ->
                        "早于父任务开始时间（${AppTimeFormatter.formatDateTime(r.parentStartAtMillis, use24Hour)}）"
                    is TimeValidationResult.EndsAfterParent ->
                        "晚于父任务结束时间（${AppTimeFormatter.formatDateTime(r.parentEndAtMillis, use24Hour)}）"
                    is TimeValidationResult.ParentShrinkConflict ->
                        "有 ${r.conflictingChildIds.size} 个子任务超出新时间范围"
                    TimeValidationResult.Valid -> ""
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
            }

            when (val r = conflict.reason) {
                is TimeValidationResult.InvalidOrder -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConflictActionChip("设为 +1 小时", onClick = onFixOrderPlusHour)
                        ConflictActionChip("重置", onClick = onDismissConflict, isPrimary = false)
                    }
                }
                is TimeValidationResult.StartsBeforeParent -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConflictActionChip("对齐到父开始", onClick = { onClampToParentStart(r.parentStartAtMillis) })
                        ConflictActionChip(
                            "顺带扩展父任务",
                            onClick = { onExpandParent(r.parentId, r.childStartAtMillis, null) },
                            isPrimary = false,
                        )
                    }
                }
                is TimeValidationResult.EndsAfterParent -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConflictActionChip("对齐到父结束", onClick = { onClampToParentEnd(r.parentEndAtMillis) })
                        ConflictActionChip(
                            "顺带扩展父任务",
                            onClick = { onExpandParent(r.parentId, null, r.childEndAtMillis) },
                            isPrimary = false,
                        )
                    }
                }
                is TimeValidationResult.ParentShrinkConflict -> {
                    val previewChildren = r.conflictingChildIds.take(2).mapNotNull { itemsById[it] }
                    if (previewChildren.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            previewChildren.forEach { child ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onJumpToChild(child.id) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = child.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConflictActionChip(
                            "包含所有子任务",
                            onClick = { onExpandToIncludeChildren(r.conflictingChildIds) },
                        )
                        ConflictActionChip("取消修改", onClick = onDismissConflict, isPrimary = false)
                    }
                }
                TimeValidationResult.Valid -> Unit
            }
        }
    }
}

@Composable
private fun ConflictActionChip(
    label: String,
    onClick: () -> Unit,
    isPrimary: Boolean = true,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (isPrimary) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isPrimary) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun InspectorCheckCircle(
    checked: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Int = 22,
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (checked) accentColor else Color.Transparent)
            .border(
                width = 1.6.dp,
                color = if (checked) accentColor else accentColor.copy(alpha = 0.75f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size((sizeDp - 8).dp),
            )
        }
    }
}

private fun formatInspectorTimeRange(
    startAtMillis: Long?,
    endAtMillis: Long?,
    use24Hour: Boolean,
): String = when {
    startAtMillis != null && endAtMillis != null ->
        "${AppTimeFormatter.formatDateTime(startAtMillis, use24Hour)} – ${AppTimeFormatter.formatDateTime(endAtMillis, use24Hour)}"
    startAtMillis != null -> AppTimeFormatter.formatDateTime(startAtMillis, use24Hour)
    endAtMillis != null -> AppTimeFormatter.formatDateTime(endAtMillis, use24Hour)
    else -> "未设置时间"
}
