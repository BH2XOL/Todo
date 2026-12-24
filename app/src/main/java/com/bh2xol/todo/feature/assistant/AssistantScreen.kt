package com.bh2xol.todo.feature.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSectionCard
import com.bh2xol.todo.core.ui.AppSettingRow
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.feature.rail.AssistantSparkleIcon
import kotlinx.coroutines.launch

/**
 * Minimalist AI Assistant workspace inspired by Cherry Studio & modern AI apps.
 * Supports OpenAI-compatible APIs, System Prompt, Skills, Remote MCP, Web Search, and built-in Todo tools.
 */
@Composable
fun AssistantScreen(
    configStore: AssistantConfigStore,
    repository: TodoRepository,
    messages: MutableList<ChatMessage>,
    onClearMessages: () -> Unit,
    onDataChanged: () -> Unit,
    modifier: Modifier = Modifier,
    draftInput: String = "",
    onDraftInputChange: (String) -> Unit = {},
    sessions: List<AssistantSession> = emptyList(),
    activeSessionId: String = "",
    onSelectSession: (String) -> Unit = {},
    onNewSession: () -> Unit = onClearMessages,
    onRenameSession: (String, String) -> Unit = { _, _ -> },
    onDeleteSession: (String) -> Unit = {},
    onMessagesUpdated: (List<ChatMessage>) -> Unit = {},
) {
    var config by remember { mutableStateOf(configStore.load()) }
    var busy by remember { mutableStateOf(false) }
    var showConfig by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AssistantSession?>(null) }
    var renameText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    fun sendPrompt(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || busy) return
        messages.add(ChatMessage(role = "user", content = trimmed))
        onMessagesUpdated(messages.toList())
        onDraftInputChange("")
        busy = true
        scope.launch {
            val res = AssistantEngine.chat(config, messages.toList(), repository)
            res.onSuccess { reply ->
                messages.add(ChatMessage(role = "assistant", content = reply))
                onMessagesUpdated(messages.toList())
                onDataChanged()
            }.onFailure { err ->
                messages.add(
                    ChatMessage(
                        role = "assistant",
                        content = "请求未能完成：${err.message ?: "请检查网络或模型配置"}",
                    )
                )
                onMessagesUpdated(messages.toList())
            }
            busy = false
        }
    }

    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (showConfig) {
        AssistantConfigView(
            initial = config,
            onBack = { showConfig = false },
            onSave = { updated ->
                configStore.save(updated)
                config = updated
                showConfig = false
            },
            modifier = modifier,
        )
        return
    }

    val isCompactPhone = LocalIsCompactPhone.current
    val pageHorizontalPad = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = pageHorizontalPad, vertical = AppSpacing.md),
    ) {
        if (isCompactPhone) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                ModelPill(
                    modelName = config.modelName.ifBlank { tr("assistant.unconfigured_model", "未配置模型") },
                    onClick = { showConfig = true },
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.weight(1f))
                if (sessions.isNotEmpty()) {
                    IconButton(
                        onClick = { showSessionsDialog = true },
                        enabled = !busy,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "历史对话",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = { if (!busy) onNewSession() },
                    enabled = !busy,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = tr("assistant.new_chat", "新对话"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { showConfig = true },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = tr("assistant.settings", "助手设置"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            AppPageHeader(
                title = tr("assistant.title", "助手"),
                hideTitleOnCompactPhone = true,
                actions = {
                    ModelPill(
                        modelName = config.modelName.ifBlank { tr("assistant.unconfigured_model", "未配置模型") },
                        onClick = { showConfig = true },
                    )
                    if (sessions.isNotEmpty()) {
                        IconButton(
                            onClick = { showSessionsDialog = true },
                            enabled = !busy,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "历史对话",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!busy) onNewSession() },
                        enabled = !busy,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = tr("assistant.new_chat", "新对话"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showConfig = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = tr("assistant.settings", "助手设置"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        }

        if (messages.isEmpty()) {
            AssistantEmptyState(
                onSelectPrompt = { sendPrompt(it) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = AppSpacing.sm),
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatBubbleItem(message = msg)
                }
                if (busy) {
                    item(key = "assistant_typing_indicator") {
                        ThinkingBubble()
                    }
                }
            }
        }

        if (config.apiKey.isBlank()) {
            Spacer(Modifier.height(AppSpacing.sm))
            UnconfiguredApiBanner(onClick = { showConfig = true })
        }

        Spacer(Modifier.height(AppSpacing.sm))

        ChatInputBar(
            value = draftInput,
            onValueChange = onDraftInputChange,
            busy = busy,
            onSend = { sendPrompt(draftInput) },
        )
    }

    if (showSessionsDialog) {
        val sortedSessions = remember(sessions) {
            sessions.sortedByDescending { it.updatedAtMillis }
        }
        AppAlertDialog(
            onDismissRequest = { showSessionsDialog = false },
            title = { Text("对话历史") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    sortedSessions.forEach { session ->
                        val isActive = session.id == activeSessionId
                        Surface(
                            onClick = {
                                onSelectSession(session.id)
                                showSessionsDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title.ifBlank { "新对话" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${session.messages.size} 条消息",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        renameTarget = session
                                        renameText = session.title
                                    },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "重命名",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSession(session.id) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "删除对话",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onNewSession()
                        showSessionsDialog = false
                    },
                ) {
                    Text("新建对话")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSessionsDialog = false }) {
                    Text(tr("action.close", "关闭"))
                }
            },
        )
    }

    renameTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名对话") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    placeholder = { Text("输入对话标题") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameText.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameSession(target.id, trimmed)
                        }
                        renameTarget = null
                    },
                ) {
                    Text(tr("action.save", "保存"))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }
}

@Composable
private fun ModelPill(
    modelName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = cardSurfaceColor(baseColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Text(
            text = modelName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 160.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AssistantEmptyState(
    onSelectPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starters = listOf(
        Triple(Icons.Outlined.Checklist, "梳理今天的待办优先级", "按重要与紧急程度帮你排好今天顺序"),
        Triple(Icons.Outlined.EventNote, "帮我拆解一个本周学习计划", "生成清晰阶段目标与可执行子任务"),
        Triple(Icons.Outlined.Inbox, "查看收集箱里还没排期的任务", "盘点待整理想法并给出排期建议"),
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = AppSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            AssistantSparkleIcon(
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        }

        Spacer(Modifier.height(AppSpacing.lg))

        Text(
            text = tr("assistant.welcome_title", "有什么需要我帮你规划？"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = tr("assistant.welcome_subtitle", "可以整理待办、拆解计划，或调用你配置的工具"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )

        Spacer(Modifier.height(AppSpacing.xl))

        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            starters.forEach { (icon, prompt, hint) ->
                StarterPromptCard(
                    icon = icon,
                    title = prompt,
                    subtitle = hint,
                    onClick = { onSelectPrompt(prompt) },
                )
            }
        }
    }
}

@Composable
private fun StarterPromptCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardSurfaceColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ChatBubbleItem(message: ChatMessage) {
    val isUser = message.role == "user"
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 620.dp),
            shape = if (isUser) {
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
            },
            color = if (isUser) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            } else {
                cardSurfaceColor()
            },
            border = if (isUser) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
            } else {
                null
            },
        ) {
            SelectionContainer {
                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    )
                } else {
                    MarkdownText(
                        markdown = message.content,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp),
            color = cardSurfaceColor(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "正在思考...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UnconfiguredApiBanner(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = tr("assistant.unconfigured_banner", "尚未配置智能助手，轻点开始设置"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    busy: Boolean,
    onSend: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardSurfaceColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = if (busy) "正在思考并调用工具..." else "输入想法、任务或指令...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = !busy,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 21.sp,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (busy) {
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                val canSend = value.isNotBlank()
                Surface(
                    onClick = onSend,
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "发送",
                            tint = if (canSend) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantConfigView(
    initial: AssistantConfig,
    onBack: () -> Unit,
    onSave: (AssistantConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var apiBase by remember(initial) { mutableStateOf(initial.apiBaseUrl) }
    var apiKey by remember(initial) { mutableStateOf(initial.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var model by remember(initial) { mutableStateOf(initial.modelName) }
    var prompt by remember(initial) { mutableStateOf(initial.systemPrompt) }
    var webSearch by remember(initial) { mutableStateOf(initial.enableWebSearch) }
    var searchUrl by remember(initial) { mutableStateOf(initial.searchApiUrl) }
    var searchKey by remember(initial) { mutableStateOf(initial.searchApiKey) }
    var showSearchKey by remember { mutableStateOf(false) }
    var skills by remember(initial) { mutableStateOf(initial.skills) }
    var mcps by remember(initial) { mutableStateOf(initial.mcpServers) }

    var editingSkillId by remember { mutableStateOf<String?>(null) }
    var editSkillName by remember { mutableStateOf("") }
    var editSkillContent by remember { mutableStateOf("") }

    var newSkillName by remember { mutableStateOf("") }
    var newSkillBody by remember { mutableStateOf("") }

    var newMcpName by remember { mutableStateOf("") }
    var newMcpUrl by remember { mutableStateOf("") }
    var newMcpAuth by remember { mutableStateOf("") }
    var showMcpAuth by remember { mutableStateOf(false) }

    val isCompactPhone = LocalIsCompactPhone.current
    val rowHorizPad = if (isCompactPhone) AppSpacing.md else AppSpacing.lg

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.pagePadPhone, vertical = AppSpacing.md),
    ) {
        // Top header with back arrow and Save button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = AppSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = tr("action.back", "返回"),
                )
            }
            Text(
                text = tr("assistant.settings", "助手设置"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    onSave(
                        AssistantConfig(
                            apiBaseUrl = apiBase,
                            apiKey = apiKey,
                            modelName = model,
                            systemPrompt = prompt,
                            enableWebSearch = webSearch,
                            searchApiUrl = searchUrl,
                            searchApiKey = searchKey,
                            skills = skills,
                            mcpServers = mcps,
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(tr("action.save", "保存"))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
        ) {
            // 1. Model Connection
            AppSectionCard(title = tr("assistant.model_connection", "模型连接")) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    OutlinedTextField(
                        value = apiBase,
                        onValueChange = { apiBase = it },
                        label = { Text(tr("assistant.service_url", "服务地址")) },
                        placeholder = { Text(tr("assistant.service_url_hint", "填写服务商提供的网址")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(tr("assistant.access_key", "访问密钥")) },
                        placeholder = { Text(tr("assistant.access_key_hint", "填写你的访问密钥")) },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showApiKey) "隐藏密钥" else "显示密钥",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text(tr("assistant.model_name", "模型名称")) },
                        placeholder = { Text(tr("assistant.model_name_hint", "例如 通用对话模型")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 2. Role / System Prompt
            AppSectionCard(title = tr("assistant.role_settings", "角色设定")) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(tr("assistant.system_prompt", "助手引导语")) },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 3. Skills
            AppSectionCard(title = tr("assistant.custom_skills", "自定义技能")) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (skills.isEmpty()) {
                        Text(
                            text = tr("assistant.skills_empty", "尚未添加技能，可在下方创建可复用的助手指令。"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                        )
                    } else {
                        skills.forEachIndexed { index, sk ->
                            if (editingSkillId == sk.id) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .padding(AppSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                ) {
                                    OutlinedTextField(
                                        value = editSkillName,
                                        onValueChange = { editSkillName = it },
                                        label = { Text("技能名称") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = editSkillContent,
                                        onValueChange = { editSkillContent = it },
                                        label = { Text("技能指令") },
                                        minLines = 2,
                                        maxLines = 6,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TextButton(onClick = { editingSkillId = null }) {
                                            Text("取消")
                                        }
                                        Spacer(Modifier.width(AppSpacing.xs))
                                        FilledTonalButton(
                                            onClick = {
                                                if (editSkillName.isNotBlank() && editSkillContent.isNotBlank()) {
                                                    skills = skills.map {
                                                        if (it.id == sk.id) {
                                                            it.copy(
                                                                name = editSkillName.trim(),
                                                                content = editSkillContent.trim(),
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }
                                                    editingSkillId = null
                                                }
                                            },
                                        ) {
                                            Text("完成编辑")
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = rowHorizPad, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = sk.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = sk.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Switch(
                                        checked = sk.enabled,
                                        onCheckedChange = { on ->
                                            skills = skills.map { if (it.id == sk.id) it.copy(enabled = on) else it }
                                        },
                                    )
                                    IconButton(
                                        onClick = {
                                            editingSkillId = sk.id
                                            editSkillName = sk.name
                                            editSkillContent = sk.content
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "编辑技能",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            skills = skills.filterNot { it.id == sk.id }
                                            if (editingSkillId == sk.id) editingSkillId = null
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "删除技能",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (index < skills.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = AppSpacing.lg),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = "添加新技能",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = newSkillName,
                            onValueChange = { newSkillName = it },
                            label = { Text("技能名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newSkillBody,
                            onValueChange = { newSkillBody = it },
                            label = { Text("技能指令内容") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    if (newSkillName.isNotBlank() && newSkillBody.isNotBlank()) {
                                        skills = skills + AssistantSkill(
                                            name = newSkillName.trim(),
                                            content = newSkillBody.trim(),
                                        )
                                        newSkillName = ""
                                        newSkillBody = ""
                                    }
                                },
                                enabled = newSkillName.isNotBlank() && newSkillBody.isNotBlank(),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("添加技能")
                            }
                        }
                    }
                }
            }

            // 4. Tools & Web Search + Remote MCP
            AppSectionCard(title = "工具与联网") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppSettingRow(
                        title = "启用联网搜索",
                        subtitle = "开启后助手可联网获取最新信息",
                        trailing = {
                            Switch(
                                checked = webSearch,
                                onCheckedChange = { webSearch = it },
                            )
                        },
                        showDivider = false,
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = AppSpacing.lg, end = AppSpacing.lg, bottom = AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = { searchUrl = "https://api.deepseek.com/v1/tools/search" },
                                shape = CircleShape,
                                color = if (searchUrl.contains("api.deepseek.com")) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                            ) {
                                Text(
                                    text = "DeepSeek 搜索",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (searchUrl.contains("api.deepseek.com")) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            Surface(
                                onClick = { searchUrl = "https://api.duckduckgo.com/?format=json&no_html=1&q=" },
                                shape = CircleShape,
                                color = if (searchUrl.contains("duckduckgo.com")) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                            ) {
                                Text(
                                    text = "DuckDuckGo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (searchUrl.contains("duckduckgo.com")) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = searchUrl,
                            onValueChange = { searchUrl = it },
                            label = { Text("搜索引擎地址") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (searchUrl.contains("api.deepseek.com")) {
                            OutlinedTextField(
                                value = searchKey,
                                onValueChange = { searchKey = it },
                                label = { Text("搜索密钥（留空复用上方模型密钥）") },
                                singleLine = true,
                                visualTransformation = if (showSearchKey) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showSearchKey = !showSearchKey }) {
                                        Icon(
                                            imageVector = if (showSearchKey) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                            contentDescription = if (showSearchKey) "隐藏密钥" else "显示密钥",
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = AppSpacing.lg),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Text(
                        text = tr("assistant.cloud_tools", "云端工具"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = AppSpacing.lg, end = AppSpacing.lg, top = AppSpacing.md),
                    )

                    if (mcps.isEmpty()) {
                        Text(
                            text = tr("assistant.cloud_tools_empty", "尚未添加云端工具连接。"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                        )
                    } else {
                        mcps.forEachIndexed { index, m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = rowHorizPad, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = m.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (m.authHeader.isNotBlank()) {
                                            AppSoftBadge(text = "已验证")
                                        }
                                    }
                                    Text(
                                        text = m.endpointUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Switch(
                                    checked = m.enabled,
                                    onCheckedChange = { on ->
                                        mcps = mcps.map { if (it.id == m.id) it.copy(enabled = on) else it }
                                    },
                                )
                                IconButton(
                                    onClick = { mcps = mcps.filterNot { it.id == m.id } },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = tr("assistant.remove_cloud_tool", "移除工具"),
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (index < mcps.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = AppSpacing.lg),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = tr("assistant.add_cloud_tool", "添加云端工具"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = newMcpName,
                            onValueChange = { newMcpName = it },
                            label = { Text(tr("assistant.cloud_tool_name", "工具名称")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newMcpUrl,
                            onValueChange = { newMcpUrl = it },
                            label = { Text(tr("assistant.cloud_tool_url", "连接地址")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newMcpAuth,
                            onValueChange = { newMcpAuth = it },
                            label = { Text(tr("assistant.cloud_tool_auth", "访问凭证（可选）")) },
                            placeholder = { Text(tr("assistant.cloud_tool_auth_hint", "如需验证，请填写访问凭证")) },
                            singleLine = true,
                            visualTransformation = if (showMcpAuth) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showMcpAuth = !showMcpAuth }) {
                                    Icon(
                                        imageVector = if (showMcpAuth) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showMcpAuth) "隐藏凭证" else "显示凭证",
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    if (newMcpName.isNotBlank() && newMcpUrl.isNotBlank()) {
                                        mcps = mcps + RemoteMcpServer(
                                            name = newMcpName.trim(),
                                            endpointUrl = newMcpUrl.trim(),
                                            authHeader = newMcpAuth.trim(),
                                        )
                                        newMcpName = ""
                                        newMcpUrl = ""
                                        newMcpAuth = ""
                                        showMcpAuth = false
                                    }
                                },
                                enabled = newMcpName.isNotBlank() && newMcpUrl.isNotBlank(),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(tr("assistant.add_cloud_tool_btn", "添加工具"))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(AppSpacing.lg))
        }
    }
}
