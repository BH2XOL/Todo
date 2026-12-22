package com.bh2xol.todo.feature.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.db.TodoRepository
import kotlinx.coroutines.launch

/**
 * Model-agnostic AI Assistant workspace:
 * Custom LLM API, System Prompt, Skills, Remote HTTP/SSE MCP, Web Search, and Built-in Todo control.
 */
@Composable
fun AssistantScreen(
    configStore: AssistantConfigStore,
    repository: TodoRepository,
    onDataChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var config by remember { mutableStateOf(configStore.load()) }
    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                role = "assistant",
                content = "你好！我是模型无关的规划助手（仅图标采用四角星）。配好右上角的 API、提示词、Skill、远程 MCP 或联网搜索后，我可以直接帮你在本地/云库里创建想法大纲和排期。",
            )
        )
    }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showConfig by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun sendPrompt(text: String) {
        if (text.isBlank() || busy) return
        messages.add(ChatMessage(role = "user", content = text))
        input = ""
        busy = true
        scope.launch {
            val res = AssistantEngine.chat(config, messages.toList(), repository)
            res.onSuccess { reply ->
                messages.add(ChatMessage(role = "assistant", content = reply))
                onDataChanged()
            }.onFailure { err ->
                messages.add(ChatMessage(role = "assistant", content = "调用失败：${err.message}"))
            }
            busy = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("助手", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "模型：${config.modelName} · Skill ${config.skills.count { it.enabled }} · MCP ${config.mcpServers.count { it.enabled }} · 联网${if (config.enableWebSearch) "开" else "关"}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { showConfig = true }) {
                Icon(Icons.Default.Tune, contentDescription = "助手配置")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { sendPrompt("帮我梳理今天和收集箱里的任务优先级") }, label = { Text("梳理今日计划", fontSize = 12.sp) })
            AssistChip(onClick = { sendPrompt("帮我在收集箱创建一个学习计划主想法和子大纲") }, label = { Text("创建示例计划", fontSize = 12.sp) })
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 560.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = msg.content,
                            color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(if (busy) "正在思考并调用工具..." else "输入指令，直接控制软件或调用远程 MCP...") },
                modifier = Modifier.weight(1f),
                enabled = !busy,
            )
            IconButton(onClick = { sendPrompt(input.trim()) }, enabled = !busy && input.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送")
            }
        }
    }

    if (showConfig) {
        AssistantConfigDialog(
            initial = config,
            onDismiss = { showConfig = false },
            onSave = { updated ->
                configStore.save(updated)
                config = updated
                showConfig = false
            },
        )
    }
}

@Composable
private fun AssistantConfigDialog(
    initial: AssistantConfig,
    onDismiss: () -> Unit,
    onSave: (AssistantConfig) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var apiBase by remember { mutableStateOf(initial.apiBaseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var model by remember { mutableStateOf(initial.modelName) }
    var prompt by remember { mutableStateOf(initial.systemPrompt) }
    var webSearch by remember { mutableStateOf(initial.enableWebSearch) }
    var searchUrl by remember { mutableStateOf(initial.searchApiUrl) }
    var skills by remember { mutableStateOf(initial.skills) }
    var mcps by remember { mutableStateOf(initial.mcpServers) }

    var newSkillName by remember { mutableStateOf("") }
    var newSkillBody by remember { mutableStateOf("") }
    var newMcpName by remember { mutableStateOf("") }
    var newMcpUrl by remember { mutableStateOf("") }
    var newMcpAuth by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("API/提示词", fontSize = 11.sp) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Skills", fontSize = 11.sp) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("远程MCP", fontSize = 11.sp) })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("联网搜索", fontSize = 11.sp) })
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(340.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (tab) {
                    0 -> {
                        OutlinedTextField(value = apiBase, onValueChange = { apiBase = it }, label = { Text("API Base URL (OpenAI 兼容)") }, singleLine = true)
                        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key") }, singleLine = true)
                        OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model Name") }, singleLine = true)
                        OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("System Prompt（提示词）") }, minLines = 3)
                    }
                    1 -> {
                        skills.forEach { sk ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(sk.name, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                Switch(
                                    checked = sk.enabled,
                                    onCheckedChange = { on ->
                                        skills = skills.map { if (it.id == sk.id) it.copy(enabled = on) else it }
                                    },
                                )
                            }
                        }
                        OutlinedTextField(value = newSkillName, onValueChange = { newSkillName = it }, label = { Text("新 Skill 名称") }, singleLine = true)
                        OutlinedTextField(value = newSkillBody, onValueChange = { newSkillBody = it }, label = { Text("Skill 指令内容") }, minLines = 2)
                        Button(onClick = {
                            if (newSkillName.isNotBlank() && newSkillBody.isNotBlank()) {
                                skills = skills + AssistantSkill(name = newSkillName.trim(), content = newSkillBody.trim())
                                newSkillName = ""
                                newSkillBody = ""
                            }
                        }) { Text("插入 Skill") }
                    }
                    2 -> {
                        mcps.forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.name, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                    Text(m.endpointUrl, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = m.enabled,
                                    onCheckedChange = { on ->
                                        mcps = mcps.map { if (it.id == m.id) it.copy(enabled = on) else it }
                                    },
                                )
                            }
                        }
                        OutlinedTextField(value = newMcpName, onValueChange = { newMcpName = it }, label = { Text("MCP 名称") }, singleLine = true)
                        OutlinedTextField(value = newMcpUrl, onValueChange = { newMcpUrl = it }, label = { Text("远程 MCP URL (HTTP/SSE)") }, singleLine = true)
                        OutlinedTextField(value = newMcpAuth, onValueChange = { newMcpAuth = it }, label = { Text("Authorization Header（可选）") }, singleLine = true)
                        Button(onClick = {
                            if (newMcpName.isNotBlank() && newMcpUrl.isNotBlank()) {
                                mcps = mcps + RemoteMcpServer(name = newMcpName.trim(), endpointUrl = newMcpUrl.trim(), authHeader = newMcpAuth.trim())
                                newMcpName = ""
                                newMcpUrl = ""
                                newMcpAuth = ""
                            }
                        }) { Text("添加远程 MCP") }
                    }
                    3 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("启用联网搜索工具")
                            Switch(checked = webSearch, onCheckedChange = { webSearch = it })
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(value = searchUrl, onValueChange = { searchUrl = it }, label = { Text("搜索接口 URL 前缀") }, singleLine = true)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    AssistantConfig(
                        apiBaseUrl = apiBase,
                        apiKey = apiKey,
                        modelName = model,
                        systemPrompt = prompt,
                        enableWebSearch = webSearch,
                        searchApiUrl = searchUrl,
                        skills = skills,
                        mcpServers = mcps,
                    )
                )
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
