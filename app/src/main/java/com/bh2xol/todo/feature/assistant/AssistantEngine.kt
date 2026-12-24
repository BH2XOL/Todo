package com.bh2xol.todo.feature.assistant

import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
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

    private data class HttpJsonResponse(
        val statusCode: Int,
        val json: JSONObject,
        val sessionId: String?,
    )

    fun composeSystemPrompt(
        config: AssistantConfig,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): String {
        val enabledSkills = config.skills.filter { it.enabled && it.content.isNotBlank() }
        val dateStr = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        val weekdayZh = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.SIMPLIFIED_CHINESE)
        val weekdayEn = now.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        val offsetStr = now.offset.id.let { if (it == "Z") "+00:00" else it }

        return buildString {
            appendLine(config.systemPrompt)
            appendLine()
            appendLine("[当前时间上下文]")
            appendLine("本地时间：$dateStr ($weekdayZh / $weekdayEn)")
            appendLine("时区：${now.zone.id} (UTC$offsetStr)")
            appendLine("时间字段约定：工具参数与返回值统一使用 ISO-8601 带偏移量格式（例如 ${now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}）；endAtIso 表示计划结束时间，而非已完成时间。")
            if (enabledSkills.isNotEmpty()) {
                appendLine("\n[已启用的自定义 Skills]")
                enabledSkills.forEach { skill ->
                    appendLine("### Skill: ${skill.name}")
                    appendLine(skill.content)
                }
            }
        }.trimEnd()
    }

    fun parseSseOrJson(raw: String): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JSONObject()

        val lines = trimmed.lines()
        val hasSseData = lines.any { it.trimStart().startsWith("data:") }
        if (hasSseData) {
            var lastValid: JSONObject? = null
            for (line in lines) {
                val stripped = line.trimStart()
                if (!stripped.startsWith("data:")) continue
                val payload = stripped.removePrefix("data:").trim()
                if (payload.isEmpty() || payload == "[DONE]") continue
                val parsed = runCatching { JSONObject(payload) }.getOrNull()
                if (parsed != null) {
                    lastValid = parsed
                }
            }
            if (lastValid != null) return lastValid
        }
        return JSONObject(trimmed)
    }

    fun buildBuiltInToolSchemas(includeWebSearch: Boolean): JSONArray {
        val arr = JSONArray()
        arr.put(
            toolSpec(
                name = "list_tasks",
                description = "列出当前本地/云库中的文件夹和任务卡片（含备注、标签、起止时间、创建/更新/完成时间），支持筛选",
                properties = JSONObject()
                    .put("folderId", JSONObject().put("type", "string").put("description", "可选：按文件夹ID筛选"))
                    .put("parentId", JSONObject().put("type", "string").put("description", "可选：按父任务ID筛选子项；传空字符串仅列顶层任务"))
                    .put("includeCompleted", JSONObject().put("type", "boolean").put("description", "可选：是否包含已完成/已放弃任务，默认 true"))
                    .put("dueAfter", JSONObject().put("type", "string").put("description", "可选：起始/结束时间不早于此 ISO-8601 时间"))
                    .put("dueBefore", JSONObject().put("type", "string").put("description", "可选：起始/结束时间不晚于此 ISO-8601 时间"))
                    .put("limit", JSONObject().put("type", "integer").put("description", "可选：最大返回条数，默认 200，上限 500")),
                required = emptyList(),
            )
        )
        arr.put(
            toolSpec(
                name = "get_task",
                description = "获取单个任务的全部字段及其直接子任务列表",
                properties = JSONObject()
                    .put("taskId", JSONObject().put("type", "string").put("description", "目标任务ID")),
                required = listOf("taskId"),
            )
        )
        arr.put(
            toolSpec(
                name = "create_task",
                description = "创建一个主想法/任务，或指定 parentId 创建层级大纲子项",
                properties = JSONObject()
                    .put("title", JSONObject().put("type", "string").put("description", "任务或子项标题"))
                    .put("folderId", JSONObject().put("type", "string").put("description", "目标文件夹ID，默认 inbox"))
                    .put("parentId", JSONObject().put("type", "string").put("description", "可选父任务ID"))
                    .put("priority", JSONObject().put("type", "string").put("enum", JSONArray(listOf("HIGH", "MEDIUM", "LOW", "NONE"))))
                    .put("note", JSONObject().put("type", "string").put("description", "可选备注内容"))
                    .put(
                        "tags",
                        JSONObject()
                            .put("type", "array")
                            .put("items", JSONObject().put("type", "string"))
                            .put("description", "可选标签列表"),
                    )
                    .put("startAtIso", JSONObject().put("type", "string").put("description", "可选开始时间（ISO-8601）"))
                    .put("endAtIso", JSONObject().put("type", "string").put("description", "可选结束时间（ISO-8601）")),
                required = listOf("title"),
            )
        )
        arr.put(
            toolSpec(
                name = "update_task",
                description = "更新指定 ID 任务的标题、备注、优先级、文件夹、父任务、标签或起止时间",
                properties = JSONObject()
                    .put("taskId", JSONObject().put("type", "string").put("description", "目标任务ID"))
                    .put("title", JSONObject().put("type", "string").put("description", "新标题"))
                    .put("note", JSONObject().put("type", "string").put("description", "新备注"))
                    .put("priority", JSONObject().put("type", "string").put("enum", JSONArray(listOf("HIGH", "MEDIUM", "LOW", "NONE"))))
                    .put("folderId", JSONObject().put("type", "string").put("description", "可选：移动到的目标文件夹ID"))
                    .put("parentId", JSONObject().put("type", "string").put("description", "可选：新的父任务ID；传空字符串可提升为顶层任务"))
                    .put(
                        "tags",
                        JSONObject()
                            .put("type", "array")
                            .put("items", JSONObject().put("type", "string"))
                            .put("description", "可选：替换标签列表"),
                    )
                    .put("startAtIso", JSONObject().put("type", "string").put("description", "新开始时间（ISO-8601）"))
                    .put("endAtIso", JSONObject().put("type", "string").put("description", "新结束时间（ISO-8601）")),
                required = listOf("taskId"),
            )
        )
        arr.put(
            toolSpec(
                name = "complete_task",
                description = "将指定 ID 的任务幂等地标记为已完成",
                properties = JSONObject().put("taskId", JSONObject().put("type", "string")),
                required = listOf("taskId"),
            )
        )
        arr.put(
            toolSpec(
                name = "delete_task",
                description = "删除指定 ID 的任务及其子项",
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
        searchApiKey: String = "",
    ): String {
        val zone = ZoneId.systemDefault()
        return when (name) {
            "list_tasks" -> {
                val folders = repository.listFolders()
                val allItems = repository.listAllItems()
                val folderFilter = args.optString("folderId").trim().takeIf { args.has("folderId") && it.isNotEmpty() }
                val hasParentFilter = args.has("parentId")
                val parentFilter = if (hasParentFilter) args.optString("parentId").trim().ifEmpty { null } else null
                val includeCompleted = args.optBoolean("includeCompleted", true)
                val dueAfter = if (args.has("dueAfter")) parseIsoToMillis(args.optString("dueAfter").trim()) else null
                val dueBefore = if (args.has("dueBefore")) parseIsoToMillis(args.optString("dueBefore").trim()) else null
                val limit = args.optInt("limit", 200).coerceIn(1, 500)

                val filtered = allItems.filter { item ->
                    if (folderFilter != null && item.folderId != folderFilter) return@filter false
                    if (hasParentFilter && item.parentId != parentFilter) return@filter false
                    if (!includeCompleted && item.status.isDoneOrAbandoned) return@filter false
                    if (dueAfter != null || dueBefore != null) {
                        val anchor = item.endAtMillis ?: item.startAtMillis ?: return@filter false
                        if (dueAfter != null && anchor < dueAfter) return@filter false
                        if (dueBefore != null && anchor > dueBefore) return@filter false
                    }
                    true
                }
                val slice = filtered.take(limit)
                JSONObject()
                    .put("folders", JSONArray(folders.map { JSONObject().put("id", it.id).put("name", it.name) }))
                    .put("total", filtered.size)
                    .put("returned", slice.size)
                    .put("truncated", filtered.size > slice.size)
                    .put("items", JSONArray(slice.map { itemToJson(it, zone) }))
                    .toString()
            }
            "get_task" -> {
                val taskId = args.optString("taskId").trim()
                val allItems = repository.listAllItems()
                val target = allItems.firstOrNull { it.id == taskId }
                    ?: return """{"ok":false,"error":"未找到任务"}"""
                val children = allItems.filter { it.parentId == taskId }
                JSONObject()
                    .put("ok", true)
                    .put("task", itemToJson(target, zone))
                    .put("children", JSONArray(children.map { itemToJson(it, zone) }))
                    .toString()
            }
            "create_task" -> {
                val title = args.optString("title").trim()
                if (title.isBlank()) return """{"ok":false,"error":"title不能为空"}"""

                val validFolderIds = repository.listFolders(includeHidden = true).map { it.id }.toSet()
                val requestedFolderId = args.optString("folderId").trim()
                val safeFolderId = if (requestedFolderId in validFolderIds) {
                    requestedFolderId
                } else {
                    TodoFolder.ID_INBOX
                }

                val parentId = args.optString("parentId").trim().ifBlank { null }
                val priority = runCatching { Priority.valueOf(args.optString("priority", "NONE")) }.getOrDefault(Priority.NONE)
                val note = args.optString("note", "")
                val tags = parseStringList(args.optJSONArray("tags"))
                val startParsed = parseIsoToMillis(args.optString("startAtIso").trim())
                val endParsed = parseIsoToMillis(args.optString("endAtIso").trim())

                val all = repository.listAllItems()
                val parent = parentId?.let { pid -> all.firstOrNull { it.id == pid } }
                val resolvedFolderId = parent?.folderId?.takeIf { it in validFolderIds } ?: safeFolderId
                val startAtMillis = startParsed ?: parent?.startAtMillis
                val endAtMillis = endParsed ?: parent?.endAtMillis
                val isRangeMode = startAtMillis != null && endAtMillis != null && endAtMillis > startAtMillis

                val item = TodoItem(
                    id = UUID.randomUUID().toString(),
                    folderId = resolvedFolderId,
                    parentId = parent?.id,
                    title = title,
                    note = note,
                    priority = priority,
                    colorHex = parent?.colorHex ?: DefaultParentPalette.nextForCount(all.count { it.parentId == null }),
                    startAtMillis = startAtMillis,
                    endAtMillis = endAtMillis,
                    isRangeMode = isRangeMode,
                    tags = tags,
                )
                when (val res = repository.saveItem(item)) {
                    is SaveItemResult.Success -> JSONObject().put("ok", true).put("id", res.item.id).toString()
                    is SaveItemResult.InvalidTime -> JSONObject().put("ok", false).put("error", res.reason.toString()).toString()
                }
            }
            "update_task" -> {
                val taskId = args.optString("taskId").trim()
                val allItems = repository.listAllItems()
                val target = allItems.firstOrNull { it.id == taskId }
                    ?: return """{"ok":false,"error":"未找到任务"}"""

                val newTitle = if (args.has("title")) {
                    args.optString("title").trim().ifBlank { target.title }
                } else {
                    target.title
                }
                val newNote = if (args.has("note")) args.optString("note", target.note) else target.note
                val newPriority = if (args.has("priority")) {
                    runCatching { Priority.valueOf(args.optString("priority")) }.getOrDefault(target.priority)
                } else {
                    target.priority
                }
                val newFolderId = if (args.has("folderId")) {
                    val requestedFolder = args.optString("folderId").trim()
                    val validFolderIds = repository.listFolders(includeHidden = true).map { it.id }.toSet()
                    if (requestedFolder in validFolderIds) {
                        requestedFolder
                    } else {
                        return """{"ok":false,"error":"目标文件夹不存在"}"""
                    }
                } else {
                    target.folderId
                }
                val newParentId = if (args.has("parentId")) {
                    val requestedParent = args.optString("parentId").trim()
                    if (requestedParent.isEmpty()) {
                        null
                    } else if (requestedParent == target.id) {
                        return """{"ok":false,"error":"任务不能作为自己的父任务"}"""
                    } else if (allItems.none { it.id == requestedParent }) {
                        return """{"ok":false,"error":"目标父任务不存在"}"""
                    } else {
                        requestedParent
                    }
                } else {
                    target.parentId
                }
                val newTags = if (args.has("tags")) {
                    parseStringList(args.optJSONArray("tags"))
                } else {
                    target.tags
                }
                val newStart = if (args.has("startAtIso")) {
                    parseIsoToMillis(args.optString("startAtIso").trim())
                } else {
                    target.startAtMillis
                }
                val newEnd = if (args.has("endAtIso")) {
                    parseIsoToMillis(args.optString("endAtIso").trim())
                } else {
                    target.endAtMillis
                }
                val updated = target.copy(
                    title = newTitle,
                    note = newNote,
                    priority = newPriority,
                    folderId = newFolderId,
                    parentId = newParentId,
                    tags = newTags,
                    startAtMillis = newStart,
                    endAtMillis = newEnd,
                    isRangeMode = newStart != null && newEnd != null && newEnd > newStart,
                    updatedAtMillis = System.currentTimeMillis(),
                )
                when (val res = repository.saveItem(updated)) {
                    is SaveItemResult.Success -> JSONObject()
                        .put("ok", true)
                        .put("id", res.item.id)
                        .put("task", itemToJson(res.item, zone))
                        .toString()
                    is SaveItemResult.InvalidTime -> JSONObject().put("ok", false).put("error", res.reason.toString()).toString()
                }
            }
            "complete_task" -> {
                val taskId = args.optString("taskId").trim()
                val target = repository.listAllItems().firstOrNull { it.id == taskId }
                    ?: return """{"ok":false,"error":"未找到任务"}"""
                val now = System.currentTimeMillis()
                val completed = if (target.status == TaskStatus.COMPLETED) {
                    target
                } else {
                    target.copy(
                        status = TaskStatus.COMPLETED,
                        completedAtMillis = now,
                        updatedAtMillis = now,
                    )
                }
                repository.saveItem(completed)
                """{"ok":true}"""
            }
            "delete_task" -> {
                val taskId = args.optString("taskId").trim()
                val target = repository.listAllItems().firstOrNull { it.id == taskId }
                    ?: return """{"ok":false,"error":"未找到任务"}"""
                repository.deleteItemCascade(target.id)
                """{"ok":true}"""
            }
            "web_search" -> {
                val q = args.optString("query")
                performWebSearch(searchApiUrl, q, searchApiKey)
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
            require(config.apiKey.isNotBlank()) { "请先在助手设置中填写访问密钥" }
            require(config.apiBaseUrl.isNotBlank()) { "请先在助手设置中填写服务地址" }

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
                        val effectiveSearchKey = config.searchApiKey.ifBlank { config.apiKey }
                        executeBuiltInTool(fnName, fnArgs, repository, config.searchApiUrl, effectiveSearchKey)
                    }

                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", callId)
                            .put("content", toolOutput)
                    )
                }
            }
            finalReply.ifBlank { "已帮你处理完成。" }
        }
    }

    fun fetchMcpTools(server: RemoteMcpServer): List<McpToolSpec> = runCatching {
        val auth = server.authHeader.ifBlank { null }
        val sessionId = initializeMcpSession(server, auth)
        val headers = if (!sessionId.isNullOrBlank()) mapOf("Mcp-Session-Id" to sessionId) else emptyMap()
        val req = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 2)
            .put("method", "tools/list")
            .put("params", JSONObject())
            .toString()
        val resp = postJsonWithHeaders(server.endpointUrl, req, auth, headers).json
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
        val auth = server.authHeader.ifBlank { null }
        val sessionId = initializeMcpSession(server, auth)
        val headers = if (!sessionId.isNullOrBlank()) mapOf("Mcp-Session-Id" to sessionId) else emptyMap()
        val req = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 3)
            .put("method", "tools/call")
            .put("params", JSONObject().put("name", toolName).put("arguments", args))
            .toString()
        postJsonWithHeaders(server.endpointUrl, req, auth, headers).json.toString()
    }.getOrElse { """{"error":"MCP 调用失败: ${it.message}"}""" }

    private fun initializeMcpSession(server: RemoteMcpServer, authHeader: String?): String? {
        val initReq = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", "initialize")
            .put(
                "params",
                JSONObject()
                    .put("protocolVersion", "2025-03-26")
                    .put("capabilities", JSONObject())
                    .put(
                        "clientInfo",
                        JSONObject()
                            .put("name", "Todo")
                            .put("version", "1.0"),
                    ),
            )
            .toString()
        val initResp = postJsonWithHeaders(server.endpointUrl, initReq, authHeader)
        val sessionId = initResp.sessionId
        val notifHeaders = if (!sessionId.isNullOrBlank()) mapOf("Mcp-Session-Id" to sessionId) else emptyMap()
        val initializedNotif = JSONObject()
            .put("jsonrpc", "2.0")
            .put("method", "notifications/initialized")
            .toString()
        runCatching {
            postJsonWithHeaders(server.endpointUrl, initializedNotif, authHeader, notifHeaders)
        }
        return sessionId
    }

    private fun performWebSearch(baseUrl: String, query: String, apiKey: String = ""): String = runCatching {
        val cleanUrl = baseUrl.trim()
        if (cleanUrl.contains("api.deepseek.com")) {
            require(apiKey.isNotBlank()) { "请先在助手设置中填写 DeepSeek 访问密钥" }
            val payload = JSONObject()
                .put("query", query)
                .put("count", 5)
                .put("need_content", false)
                .toString()
            val resp = postJsonWithHeaders(
                url = cleanUrl,
                body = payload,
                authHeader = "Bearer $apiKey",
            )
            return resp.json.toString().take(4000)
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(cleanUrl + encoded).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            require(code in 200..299) { "HTTP $code: $text" }
            text.take(3000)
        } finally {
            conn?.disconnect()
        }
    }.getOrElse { """{"error":"联网搜索失败: ${it.message}"}""" }

    private fun postJson(
        url: String,
        body: String,
        authHeader: String?,
        extraHeaders: Map<String, String> = emptyMap(),
    ): JSONObject = postJsonWithHeaders(url, body, authHeader, extraHeaders).json

    private fun postJsonWithHeaders(
        url: String,
        body: String,
        authHeader: String?,
        extraHeaders: Map<String, String> = emptyMap(),
    ): HttpJsonResponse {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json, text/event-stream")
                if (!authHeader.isNullOrBlank()) {
                    setRequestProperty("Authorization", authHeader)
                }
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val sessionId = conn.getHeaderField("Mcp-Session-Id")
                ?: conn.headerFields.entries
                    .firstOrNull { it.key.equals("Mcp-Session-Id", ignoreCase = true) }
                    ?.value
                    ?.firstOrNull()
            require(code in 200..299) { "HTTP $code: ${text.take(600)}" }
            val parsed = if (text.isBlank()) JSONObject() else parseSseOrJson(text)
            return HttpJsonResponse(statusCode = code, json = parsed, sessionId = sessionId)
        } finally {
            conn?.disconnect()
        }
    }

    private fun itemToJson(item: TodoItem, zone: ZoneId): JSONObject = JSONObject()
        .put("id", item.id)
        .put("folderId", item.folderId)
        .put("parentId", item.parentId ?: JSONObject.NULL)
        .put("title", item.title)
        .put("note", item.note)
        .put("tags", JSONArray(item.tags))
        .put("priority", item.priority.name)
        .put("status", item.status.name)
        .put("isRangeMode", item.isRangeMode)
        .put("startAtIso", formatEpochIso(item.startAtMillis, zone) ?: JSONObject.NULL)
        .put("endAtIso", formatEpochIso(item.endAtMillis, zone) ?: JSONObject.NULL)
        .put("createdAt", formatEpochIso(item.createdAtMillis, zone) ?: JSONObject.NULL)
        .put("updatedAt", formatEpochIso(item.updatedAtMillis, zone) ?: JSONObject.NULL)
        .put("completedAt", formatEpochIso(item.completedAtMillis, zone) ?: JSONObject.NULL)

    private fun formatEpochIso(millis: Long?, zone: ZoneId): String? {
        if (millis == null || millis <= 0L) return null
        return Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i).trim() }.filter { it.isNotBlank() }
    }

    private fun parseIsoToMillis(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val zone = ZoneId.systemDefault()
        return runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDate.parse(text).atStartOfDay(zone).toInstant().toEpochMilli() }.getOrNull()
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
