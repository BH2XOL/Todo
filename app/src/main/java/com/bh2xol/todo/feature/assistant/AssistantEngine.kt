package com.bh2xol.todo.feature.assistant

import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class McpToolSpec(
    val server: RemoteMcpServer,
    val name: String,
    val description: String,
    val inputSchema: JSONObject,
) {
    val qualifiedName: String get() = "mcp__${server.id.take(8)}__$name"
}

/**
 * Pure HTTP/JSON-RPC MCP client + OpenAI-compatible LLM loop + Built-in Todo control bridge.
 */
object AssistantEngine {

    fun composeSystemPrompt(config: AssistantConfig): String {
        val enabledSkills = config.skills.filter { it.enabled && it.content.isNotBlank() }
        if (enabledSkills.isEmpty()) return config.systemPrompt
        return buildString {
            appendLine(config.systemPrompt)
            appendLine("\n[已启用的自定义 Skills]")
            enabledSkills.forEach { skill ->
                appendLine("### Skill: ${skill.name}")
                appendLine(skill.content)
            }
        }
    }

    fun buildBuiltInToolSchemas(includeWebSearch: Boolean): JSONArray {
        val arr = JSONArray()
        arr.put(
            toolSpec(
                name = "list_tasks",
                description = "列出当前本地/云库中的文件夹和任务卡片，供规划或修改参考",
                properties = JSONObject(),
                required = emptyList(),
            )
        )
        arr.put(
            toolSpec(
                name = "create_task",
                description = "创建一个主想法/任务，或指定 parentId 创建层级大纲子项",
                properties = JSONObject()
                    .put("title", JSONObject().put("type", "string").put("description", "任务或子项标题"))
                    .put("folderId", JSONObject().put("type", "string").put("description", "inbox 或 today"))
                    .put("parentId", JSONObject().put("type", "string").put("description", "可选父任务ID"))
                    .put("priority", JSONObject().put("type", "string").put("enum", JSONArray(listOf("HIGH", "MEDIUM", "LOW", "NONE")))),
                required = listOf("title"),
            )
        )
        arr.put(
            toolSpec(
                name = "complete_task",
                description = "将指定 ID 的任务标记为完成",
                properties = JSONObject().put("taskId", JSONObject().put("type", "string")),
                required = listOf("taskId"),
            )
        )
        if (includeWebSearch) {
            arr.put(
                toolSpec(
                    name = "web_search",
                    description = "联网搜索实时公开资料以辅助制定计划",
                    properties = JSONObject().put("query", JSONObject().put("type", "string")),
                    required = listOf("query"),
                )
            )
        }
        return arr
    }

    fun executeBuiltInTool(
        name: String,
        args: JSONObject,
        repository: TodoRepository,
        searchApiUrl: String,
    ): String {
        return when (name) {
            "list_tasks" -> {
                val folders = repository.listFolders()
                val items = repository.listAllItems()
                JSONObject()
                    .put("folders", JSONArray(folders.map { JSONObject().put("id", it.id).put("name", it.name) }))
                    .put(
                        "items",
                        JSONArray(
                            items.take(50).map {
                                JSONObject()
                                    .put("id", it.id)
                                    .put("folderId", it.folderId)
                                    .put("parentId", it.parentId)
                                    .put("title", it.title)
                                    .put("priority", it.priority.name)
                                    .put("status", it.status.name)
                            }
                        ),
                    )
                    .toString()
            }
            "create_task" -> {
                val title = args.optString("title").trim()
                if (title.isBlank()) return """{"ok":false,"error":"title不能为空"}"""
                val folderId = args.optString("folderId").ifBlank { TodoFolder.ID_INBOX }
                val parentId = args.optString("parentId").ifBlank { null }
                val priority = runCatching { Priority.valueOf(args.optString("priority", "NONE")) }.getOrDefault(Priority.NONE)
                val all = repository.listAllItems()
                val parent = parentId?.let { pid -> all.firstOrNull { it.id == pid } }
                val item = TodoItem(
                    id = UUID.randomUUID().toString(),
                    folderId = parent?.folderId ?: folderId,
                    parentId = parentId,
                    title = title,
                    priority = priority,
                    colorHex = parent?.colorHex ?: DefaultParentPalette.nextForCount(all.count { it.parentId == null }),
                    startAtMillis = parent?.startAtMillis,
                    endAtMillis = parent?.endAtMillis,
                )
                when (val res = repository.saveItem(item)) {
                    is SaveItemResult.Success -> JSONObject().put("ok", true).put("id", res.item.id).toString()
                    is SaveItemResult.InvalidTime -> JSONObject().put("ok", false).put("error", res.reason.toString()).toString()
                }
            }
            "complete_task" -> {
                val taskId = args.optString("taskId")
                val target = repository.listAllItems().firstOrNull { it.id == taskId }
                    ?: return """{"ok":false,"error":"未找到任务"}"""
                repository.saveItem(target.toggleComplete())
                """{"ok":true}"""
            }
            "web_search" -> {
                val q = args.optString("query")
                performWebSearch(searchApiUrl, q)
            }
            else -> """{"ok":false,"error":"未知内置工具: $name"}"""
        }
    }

    suspend fun chat(
        config: AssistantConfig,
        history: List<ChatMessage>,
        repository: TodoRepository,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(config.apiKey.isNotBlank()) { "请先在助手设置中填写大模型 API Key" }
            require(config.apiBaseUrl.isNotBlank()) { "请先配置 API Base URL" }

            // Fetch remote MCP tool definitions (Streamable HTTP / JSON-RPC)
            val mcpTools = config.mcpServers
                .filter { it.enabled && it.endpointUrl.isNotBlank() }
                .flatMap { fetchMcpTools(it) }

            val toolsArray = buildBuiltInToolSchemas(config.enableWebSearch)
            mcpTools.forEach { mcp ->
                toolsArray.put(
                    JSONObject()
                        .put("type", "function")
                        .put(
                            "function",
                            JSONObject()
                                .put("name", mcp.qualifiedName)
                                .put("description", "[MCP:${mcp.server.name}] ${mcp.description}")
                                .put("parameters", mcp.inputSchema),
                        )
                )
            }

            val messages = JSONArray()
            messages.put(JSONObject().put("role", "system").put("content", composeSystemPrompt(config)))
            history.forEach { m ->
                if (m.role == "user" || m.role == "assistant") {
                    messages.put(JSONObject().put("role", m.role).put("content", m.content))
                }
            }

            var finalReply = ""
            for (step in 0 until 5) {
                val reqBody = JSONObject()
                    .put("model", config.modelName)
                    .put("messages", messages)
                    .put("tools", toolsArray)
                    .toString()

                val respJson = postJson(
                    url = "${config.apiBaseUrl.trimEnd('/')}/chat/completions",
                    body = reqBody,
                    authHeader = "Bearer ${config.apiKey}",
                )
                val choice = respJson.getJSONArray("choices").getJSONObject(0)
                val msg = choice.getJSONObject("message")
                val toolCalls = msg.optJSONArray("tool_calls")

                if (toolCalls == null || toolCalls.length() == 0) {
                    finalReply = msg.optString("content", "")
                    break
                }

                messages.put(msg)
                for (i in 0 until toolCalls.length()) {
                    val call = toolCalls.getJSONObject(i)
                    val callId = call.getString("id")
                    val fn = call.getJSONObject("function")
                    val fnName = fn.getString("name")
                    val fnArgs = runCatching { JSONObject(fn.optString("arguments", "{}")) }.getOrDefault(JSONObject())

                    val mcpMatch = mcpTools.firstOrNull { it.qualifiedName == fnName }
                    val toolOutput = if (mcpMatch != null) {
                        callMcpTool(mcpMatch.server, mcpMatch.name, fnArgs)
                    } else {
                        executeBuiltInTool(fnName, fnArgs, repository, config.searchApiUrl)
                    }

                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", callId)
                            .put("content", toolOutput)
                    )
                }
            }
            finalReply.ifBlank { "已完成工具操作。" }
        }
    }

    fun fetchMcpTools(server: RemoteMcpServer): List<McpToolSpec> = runCatching {
        val req = JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/list").toString()
        val resp = postJson(server.endpointUrl, req, server.authHeader.ifBlank { null })
        val tools = resp.optJSONObject("result")?.optJSONArray("tools") ?: return emptyList()
        List(tools.length()) { i ->
            val t = tools.getJSONObject(i)
            McpToolSpec(
                server = server,
                name = t.getString("name"),
                description = t.optString("description", ""),
                inputSchema = t.optJSONObject("inputSchema") ?: JSONObject().put("type", "object").put("properties", JSONObject()),
            )
        }
    }.getOrDefault(emptyList())

    fun callMcpTool(server: RemoteMcpServer, toolName: String, args: JSONObject): String = runCatching {
        val req = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 2)
            .put("method", "tools/call")
            .put("params", JSONObject().put("name", toolName).put("arguments", args))
            .toString()
        postJson(server.endpointUrl, req, server.authHeader.ifBlank { null }).toString()
    }.getOrElse { """{"error":"MCP 调用失败: ${it.message}"}""" }

    private fun performWebSearch(baseUrl: String, query: String): String = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val conn = (URL(baseUrl + encoded).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
        }
        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        text.take(3000)
    }.getOrElse { """{"error":"联网搜索失败: ${it.message}"}""" }

    private fun postJson(url: String, body: String, authHeader: String?): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json, text/event-stream")
            if (!authHeader.isNullOrBlank()) {
                setRequestProperty("Authorization", authHeader)
            }
            outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
        conn.disconnect()
        require(code in 200..299) { "HTTP $code: $text" }
        return JSONObject(text)
    }

    private fun toolSpec(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String>,
    ): JSONObject = JSONObject()
        .put("type", "function")
        .put(
            "function",
            JSONObject()
                .put("name", name)
                .put("description", description)
                .put(
                    "parameters",
                    JSONObject()
                        .put("type", "object")
                        .put("properties", properties)
                        .put("required", JSONArray(required)),
                ),
        )
}
