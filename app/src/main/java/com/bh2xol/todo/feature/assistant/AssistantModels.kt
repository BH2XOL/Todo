package com.bh2xol.todo.feature.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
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
    val systemPrompt: String = "你是一个高效极简的个人效率助手。你可以调用内置工具直接查看和创建用户的 Todo 任务、大纲子项、优先级和日期排期，也可以调用已配置的远程 MCP 工具与联网搜索协助构建计划。",
    val enableWebSearch: Boolean = false,
    val searchApiUrl: String = "https://api.duckduckgo.com/?format=json&no_html=1&q=",
    val skills: List<AssistantSkill> = emptyList(),
    val mcpServers: List<RemoteMcpServer> = emptyList(),
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // user | assistant | tool
    val content: String,
)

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
                name = o.optString("name", "MCP"),
                endpointUrl = o.optString("endpointUrl", ""),
                authHeader = o.optString("authHeader", ""),
                enabled = o.optBoolean("enabled", true),
            )
        }
    }.getOrDefault(emptyList())
}
