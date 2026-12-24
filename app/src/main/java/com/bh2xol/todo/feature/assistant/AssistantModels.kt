package com.bh2xol.todo.feature.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class AssistantSkill(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val content: String,
    val enabled: Boolean = true,
)

data class RemoteMcpServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val endpointUrl: String,
    val authHeader: String = "",
    val enabled: Boolean = true,
)

data class AssistantConfig(
    val apiBaseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val modelName: String = "gpt-4o-mini",
    val systemPrompt: String = "你是用户的个人效率助手，擅长整理待办、拆解计划和安排日程。可直接调用内置工具查看、创建、更新、完成或删除任务，也可按需使用云端工具与联网搜索。回答简洁明了。",
    val enableWebSearch: Boolean = false,
    val searchApiUrl: String = "https://api.deepseek.com/v1/tools/search",
    val searchApiKey: String = "",
    val skills: List<AssistantSkill> = emptyList(),
    val mcpServers: List<RemoteMcpServer> = emptyList(),
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // user | assistant | tool
    val content: String,
)

data class AssistantSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "新对话",
    val messages: List<ChatMessage> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

class AssistantSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("todo_assistant_prefs", Context.MODE_PRIVATE)
    private val storeFile = File(context.filesDir, "assistant_sessions.json")

    var activeSessionId: String?
        get() = prefs.getString("active_session_id", null)?.takeIf { it.isNotBlank() }
        set(value) {
            if (value.isNullOrBlank()) {
                prefs.edit().remove("active_session_id").apply()
            } else {
                prefs.edit().putString("active_session_id", value).apply()
            }
        }

    fun loadSessions(): List<AssistantSession> {
        val raw = runCatching {
            if (storeFile.exists()) storeFile.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")
        val parsed = parseSessions(raw)
        return if (parsed.isNotEmpty()) parsed else listOf(AssistantSession())
    }

    fun saveSessions(sessions: List<AssistantSession>, activeId: String? = activeSessionId) {
        val json = serializeSessions(sessions)
        runCatching {
            val tmp = File(storeFile.parentFile, "${storeFile.name}.tmp")
            tmp.writeText(json, Charsets.UTF_8)
            if (storeFile.exists()) storeFile.delete()
            if (!tmp.renameTo(storeFile)) {
                storeFile.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        }
        if (activeId != null) {
            activeSessionId = activeId
        }
    }

    companion object {
        internal fun serializeSessions(sessions: List<AssistantSession>): String {
            val arr = JSONArray()
            sessions.forEach { session ->
                val msgs = JSONArray()
                session.messages.forEach { m ->
                    msgs.put(
                        JSONObject()
                            .put("id", m.id)
                            .put("role", m.role)
                            .put("content", m.content)
                    )
                }
                arr.put(
                    JSONObject()
                        .put("id", session.id)
                        .put("title", session.title)
                        .put("updatedAtMillis", session.updatedAtMillis)
                        .put("messages", msgs)
                )
            }
            return arr.toString()
        }

        internal fun parseSessions(raw: String): List<AssistantSession> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return emptyList()
            return runCatching {
                val arr = JSONArray(trimmed)
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val msgsArr = o.optJSONArray("messages") ?: JSONArray()
                    val msgs = List(msgsArr.length()) { j ->
                        val mo = msgsArr.getJSONObject(j)
                        ChatMessage(
                            id = mo.optString("id").ifBlank { UUID.randomUUID().toString() },
                            role = mo.optString("role", "user"),
                            content = mo.optString("content", ""),
                        )
                    }
                    AssistantSession(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = o.optString("title", "新对话").ifBlank { "新对话" },
                        messages = msgs,
                        updatedAtMillis = o.optLong("updatedAtMillis", 0L),
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

class AssistantConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("todo_assistant_prefs", Context.MODE_PRIVATE)

    fun load(): AssistantConfig {
        val skills = parseSkills(prefs.getString("skills_json", "[]") ?: "[]")
        val mcps = parseMcpServers(prefs.getString("mcp_json", "[]") ?: "[]")
        return AssistantConfig(
            apiBaseUrl = prefs.getString("api_base_url", "https://api.openai.com/v1") ?: "https://api.openai.com/v1",
            apiKey = prefs.getString("api_key", "") ?: "",
            modelName = prefs.getString("model_name", "gpt-4o-mini") ?: "gpt-4o-mini",
            systemPrompt = prefs.getString("system_prompt", AssistantConfig().systemPrompt)
                ?: AssistantConfig().systemPrompt,
            enableWebSearch = prefs.getBoolean("enable_web_search", false),
            searchApiUrl = prefs.getString("search_api_url", AssistantConfig().searchApiUrl)
                ?: AssistantConfig().searchApiUrl,
            searchApiKey = prefs.getString("search_api_key", "") ?: "",
            skills = skills,
            mcpServers = mcps,
        )
    }

    fun save(config: AssistantConfig) {
        val skillsArr = JSONArray().apply {
            config.skills.forEach { s ->
                put(JSONObject().put("id", s.id).put("name", s.name).put("content", s.content).put("enabled", s.enabled))
            }
        }
        val mcpArr = JSONArray().apply {
            config.mcpServers.forEach { m ->
                put(
                    JSONObject()
                        .put("id", m.id)
                        .put("name", m.name)
                        .put("endpointUrl", m.endpointUrl)
                        .put("authHeader", m.authHeader)
                        .put("enabled", m.enabled)
                )
            }
        }
        prefs.edit()
            .putString("api_base_url", config.apiBaseUrl.trim().trimEnd('/'))
            .putString("api_key", config.apiKey.trim())
            .putString("model_name", config.modelName.trim())
            .putString("system_prompt", config.systemPrompt)
            .putBoolean("enable_web_search", config.enableWebSearch)
            .putString("search_api_url", config.searchApiUrl.trim())
            .putString("search_api_key", config.searchApiKey.trim())
            .putString("skills_json", skillsArr.toString())
            .putString("mcp_json", mcpArr.toString())
            .apply()
    }

    private fun parseSkills(raw: String): List<AssistantSkill> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            AssistantSkill(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "Skill"),
                content = o.optString("content", ""),
                enabled = o.optBoolean("enabled", true),
            )
        }
    }.getOrDefault(emptyList())

    private fun parseMcpServers(raw: String): List<RemoteMcpServer> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RemoteMcpServer(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "云端工具"),
                endpointUrl = o.optString("endpointUrl", ""),
                authHeader = o.optString("authHeader", ""),
                enabled = o.optBoolean("enabled", true),
            )
        }
    }.getOrDefault(emptyList())
}
