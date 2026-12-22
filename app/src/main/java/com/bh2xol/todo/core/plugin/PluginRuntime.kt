package com.bh2xol.todo.core.plugin

import android.content.Context
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Runtime execution sandbox for installed Interface B (.zip) feature plugins:
 * - Dispatches webhook hooks asynchronously for enabled plugins with `network.webhook`.
 * - Resolves plugin-local view assets with canonical-path Zip-Slip protection.
 * - Builds permission-scoped read-only JSON snapshots for embedded plugin views.
 */
object PluginRuntime {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun dispatchEvent(
        plugins: List<PluginManifest>,
        event: String,
        payload: JSONObject,
    ) {
        if (event.isBlank()) return
        val targets = plugins
            .filter { it.enabled && "network.webhook" in it.permissions }
            .flatMap { plugin ->
                plugin.hooks
                    .filter { it.event == event && it.type == "webhook" && it.url.isNotBlank() }
                    .map { hook -> plugin.id to hook.url.trim() }
            }
        if (targets.isEmpty()) return

        val body = JSONObject()
            .put("event", event)
            .put("timestamp", System.currentTimeMillis())
            .put("payload", payload)
            .toString()

        scope.launch {
            targets.forEach { (pluginId, urlStr) ->
                postWebhook(pluginId = pluginId, event = event, urlStr = urlStr, body = body)
            }
        }
    }

    fun resolvePluginViewFile(
        context: Context,
        pluginId: String,
        entryPath: String,
    ): File? = runCatching {
        val safeId = sanitizePluginId(pluginId)
        val normalizedEntry = entryPath.trim().removePrefix("/")
        if (safeId.isBlank() || normalizedEntry.isBlank()) return@runCatching null

        val pluginDir = File(context.filesDir, "plugins/$safeId").canonicalFile
        if (!pluginDir.exists() || !pluginDir.isDirectory) return@runCatching null

        val target = File(pluginDir, normalizedEntry).canonicalFile
        if (!target.path.startsWith(pluginDir.path + File.separator)) return@runCatching null
        if (!target.exists() || !target.isFile) return@runCatching null
        target
    }.getOrNull()

    fun buildReadOnlySummaryJson(
        plugin: PluginManifest,
        items: List<TodoItem>,
        folders: List<TodoFolder>,
        sessions: List<PomodoroSession>,
    ): String {
        val perms = plugin.permissions.toSet()
        val root = JSONObject()
            .put("pluginId", plugin.id)
            .put("permissions", JSONArray(plugin.permissions))
            .put("generatedAtMillis", System.currentTimeMillis())

        if ("folder.read" in perms) {
            val foldersArr = JSONArray()
            folders.forEach { f ->
                foldersArr.put(
                    JSONObject()
                        .put("id", f.id)
                        .put("name", f.name)
                        .put("kind", f.kind.name)
                        .put("isPinned", f.isPinned)
                        .put("isHidden", f.isHidden)
                        .put("colorHex", f.colorHex)
                )
            }
            root.put("folders", foldersArr)
        }

        if ("todo.read" in perms) {
            val itemsArr = JSONArray()
            items.forEach { item ->
                itemsArr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("folderId", item.folderId)
                        .put("parentId", item.parentId)
                        .put("title", item.title)
                        .put("priority", item.priority.name)
                        .put("status", item.status.name)
                        .put("isPinned", item.isPinned)
                        .put("startAtMillis", item.startAtMillis)
                        .put("endAtMillis", item.endAtMillis)
                        .put("tags", JSONArray(item.tags))
                        .put("completedAtMillis", item.completedAtMillis)
                )
            }
            root.put("items", itemsArr)
        }

        if ("pomodoro.read" in perms) {
            val sessionsArr = JSONArray()
            sessions.forEach { s ->
                sessionsArr.put(
                    JSONObject()
                        .put("id", s.id)
                        .put("taskId", s.taskId)
                        .put("durationMinutes", s.durationMinutes)
                        .put("startedAtMillis", s.startedAtMillis)
                        .put("completedAtMillis", s.completedAtMillis)
                )
            }
            root.put("pomodoroSessions", sessionsArr)
        }

        return root.toString()
    }

    private fun postWebhook(pluginId: String, event: String, urlStr: String, body: String) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(urlStr)
            if (url.protocol != "http" && url.protocol != "https") return
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("X-Todo-Plugin-Id", pluginId)
                setRequestProperty("X-Todo-Event", event)
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            stream?.use { it.readBytes() }
        } catch (_: Throwable) {
            // Best-effort webhook dispatch; never crash host app.
        } finally {
            conn?.disconnect()
        }
    }

    private fun sanitizePluginId(pluginId: String): String =
        pluginId.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
}
