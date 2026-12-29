package com.bh2xol.todo.feature.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.RepeatRule
import com.bh2xol.todo.core.model.TimeValidationResult
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import com.bh2xol.todo.feature.todo.DetailedDatePickerDialog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/**
 * Quick-add dialog triggered by the Calendar top-right `+` button.
 * Pre-fills [initialDate] and supports optional folder, date/time range, priority, and tags.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarQuickAddDialog(
    initialDate: LocalDate,
    folders: List<TodoFolder>,
    existingTopLevelCount: Int,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    use24Hour: Boolean = true,
    repository: TodoRepository,
    onDismiss: () -> Unit,
    onCreated: (TodoItem) -> Unit,
    initialStartTime: LocalTime? = null,
    initialEndTime: LocalTime? = null,
    initialIsRangeMode: Boolean = false,
) {
    val zone = ZoneId.systemDefault()
    val selectableFolders = remember(folders) {
        folders.filter { it.kind != FolderKind.SUBSCRIBED_CALENDAR }.ifEmpty { folders }
    }
    val defaultFolderId = remember(selectableFolders) {
        selectableFolders.firstOrNull { it.id == TodoFolder.ID_INBOX }?.id
            ?: selectableFolders.firstOrNull()?.id
            ?: TodoFolder.ID_INBOX
    }

    var title by remember { mutableStateOf("") }
    var selectedFolderId by remember(defaultFolderId) { mutableStateOf(defaultFolderId) }
    var priority by remember { mutableStateOf(Priority.NONE) }
    var startAtMillis by remember(initialDate, initialStartTime) {
        val st = initialStartTime ?: LocalTime.of(9, 0)
        mutableStateOf<Long?>(initialDate.atTime(st).atZone(zone).toInstant().toEpochMilli())
    }
    var endAtMillis by remember(initialDate, initialStartTime, initialEndTime) {
        val et = initialEndTime ?: initialStartTime?.plusMinutes(30) ?: LocalTime.of(10, 0)
        mutableStateOf<Long?>(initialDate.atTime(et).atZone(zone).toInstant().toEpochMilli())
    }
    var isRangeMode by remember(initialDate, initialStartTime, initialIsRangeMode) {
        mutableStateOf(initialIsRangeMode || (initialStartTime != null && initialEndTime != null))
    }
    var reminderAtMillis by remember { mutableStateOf<Long?>(null) }
    var repeatRule by remember { mutableStateOf(RepeatRule.NONE) }
    var tags by remember { mutableStateOf<List<String>>(emptyList()) }
    var tagInput by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("calendar.quick_add_title", "新建任务"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text(tr("calendar.task_title", "任务标题")) },
                    placeholder = { Text(tr("calendar.task_title_hint", "输入要做的事…")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Folder selection
                if (selectableFolders.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("calendar.folder", "清单"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            selectableFolders.forEach { folder ->
                                val selected = selectedFolderId == folder.id
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedFolderId = folder.id },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = if (selected) {
                                        BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                                    } else {
                                        null
                                    },
                                ) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Optional date/time row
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
                            tint = if (startAtMillis != null || endAtMillis != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        val label = when {
                            startAtMillis != null && endAtMillis != null && isRangeMode ->
                                "${AppTimeFormatter.formatDateTime(startAtMillis!!, use24Hour)} – ${AppTimeFormatter.formatDateTime(endAtMillis!!, use24Hour)}"
                            startAtMillis != null ->
                                AppTimeFormatter.formatDateTime(startAtMillis!!, use24Hour)
                            else -> tr("calendar.no_date_optional", "不设置日期（可选）")
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (startAtMillis != null) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (startAtMillis != null || endAtMillis != null) {
                            IconButton(
                                onClick = {
                                    startAtMillis = null
                                    endAtMillis = null
                                    isRangeMode = false
                                    reminderAtMillis = null
                                    repeatRule = RepeatRule.NONE
                                },
                                modifier = Modifier.size(24.dp),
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

                // Priority selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("calendar.priority_optional", "优先级（可选）"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            Priority.HIGH to tr("priority.high", "高"),
                            Priority.MEDIUM to tr("priority.medium", "中"),
                            Priority.LOW to tr("priority.low", "低"),
                            Priority.NONE to tr("priority.none", "无"),
                        ).forEach { (p, label) ->
                            val selected = priority == p
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { priority = p },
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
                                    PriorityFlagIcon(priority = p, size = 13.dp)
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
                }

                // Optional tags
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("calendar.tags_optional", "标签（可选）"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (tags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            tags.forEach { tag ->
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
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .clickable { tags = tags.filterNot { it == tag } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = tagInput,
                            onValueChange = { tagInput = it },
                            placeholder = { Text(tr("calendar.tag_placeholder", "输入标签名")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                val clean = tagInput.trim().removePrefix("#")
                                if (clean.isNotEmpty() && clean !in tags) {
                                    tags = tags + clean
                                }
                                tagInput = ""
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = tr("action.add", "添加"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("action.cancel", "取消"))
            }
        },
        confirmButton = {
            val titleRequiredMsg = tr("calendar.title_required", "请输入任务标题")
            TextButton(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = titleRequiredMsg
                        return@TextButton
                    }
                    val cleanPendingTag = tagInput.trim().removePrefix("#")
                    val finalTags = if (cleanPendingTag.isNotEmpty() && cleanPendingTag !in tags) {
                        tags + cleanPendingTag
                    } else {
                        tags
                    }
                    val newItem = TodoItem(
                        id = UUID.randomUUID().toString(),
                        folderId = selectedFolderId,
                        parentId = null,
                        title = trimmed,
                        priority = priority,
                        colorHex = DefaultParentPalette.nextForCount(existingTopLevelCount),
                        startAtMillis = startAtMillis,
                        endAtMillis = endAtMillis,
                        isRangeMode = isRangeMode,
                        reminderAtMillis = reminderAtMillis,
                        repeatRule = repeatRule,
                        tags = finalTags,
                    )
                    when (val res = repository.saveItem(newItem)) {
                        is SaveItemResult.Success -> {
                            onCreated(res.item)
                            onDismiss()
                        }
                        is SaveItemResult.InvalidTime -> {
                            errorMessage = when (res.reason) {
                                is TimeValidationResult.InvalidOrder -> "开始时间不能晚于结束时间"
                                is TimeValidationResult.StartsBeforeParent -> "子任务开始时间不能早于父任务时间"
                                is TimeValidationResult.EndsAfterParent -> "子任务结束时间不能晚于父任务时间"
                                is TimeValidationResult.ParentShrinkConflict -> "缩短时间后与现有子任务时间冲突"
                                TimeValidationResult.Valid -> null
                            }
                        }
                    }
                },
            ) {
                Text(
                    text = tr("action.create", "创建"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )

    if (showDatePicker) {
        DetailedDatePickerDialog(
            initialStartMillis = startAtMillis,
            initialEndMillis = endAtMillis,
            initialRangeMode = isRangeMode,
            initialReminderMillis = reminderAtMillis,
            initialRepeat = repeatRule,
            firstDayOfWeek = firstDayOfWeek,
            use24Hour = use24Hour,
            onDismiss = { showDatePicker = false },
            onConfirm = { sel ->
                startAtMillis = sel.startAtMillis
                endAtMillis = sel.endAtMillis
                isRangeMode = sel.isRangeMode
                reminderAtMillis = sel.reminderAtMillis
                repeatRule = sel.repeatRule
                errorMessage = null
            },
        )
    }
}
