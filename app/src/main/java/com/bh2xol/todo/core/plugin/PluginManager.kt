package com.bh2xol.todo.core.plugin

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class PluginViewContribution(
    val id: String,
    val title: String,
    val entryPath: String,
)

data class PluginHookContribution(
    val event: String,
    val type: String,
    val url: String,
)

data class PluginManifest(
    val schemaVersion: Int = 1,
    val id: String,
    val name: String,
    val author: String = "Custom",
    val version: String = "1.0.0",
    val description: String = "",
    val permissions: List<String> = emptyList(),
    val views: List<PluginViewContribution> = emptyList(),
    val hooks: List<PluginHookContribution> = emptyList(),
    val enabled: Boolean = true,
)

/**
 * Interface B (.zip Feature Plugin Pack) parser and sandbox registry, separate from AI Assistant Skills/MCP.
 */
object PluginPackParser {

    fun parseManifestJson(raw: String): Result<PluginManifest> = runCatching {
        val obj = JSONObject(raw)
        val id = obj.optString("id").trim()
        require(id.isNotBlank()) { "插件缺少 id 字段" }
        val name = obj.optString("name").trim().ifBlank { id }

        val permsArr = obj.optJSONArray("permissions") ?: JSONArray()
        val perms = List(permsArr.length()) { i -> permsArr.optString(i) }.filter { it.isNotBlank() }

        val contrib = obj.optJSONObject("contributions")
        val viewsArr = contrib?.optJSONArray("views") ?: JSONArray()
        val views = List(viewsArr.length()) { i ->
            val v = viewsArr.getJSONObject(i)
            PluginViewContribution(
                id = v.optString("id"),
                title = v.optString("title", "插件视图"),
                entryPath = v.optString("entry", ""),
            )
        }

        val hooksArr = contrib?.optJSONArray("hooks") ?: JSONArray()
        val hooks = List(hooksArr.length()) { i ->
            val h = hooksArr.getJSONObject(i)
            PluginHookContribution(
                event = h.optString("event"),
                type = h.optString("type", "webhook"),
                url = h.optString("url", ""),
            )
        }

        PluginManifest(
            schemaVersion = obj.optInt("schemaVersion", 1),
            id = id,
            name = name,
            author = obj.optString("author", "Custom"),
            version = obj.optString("version", "1.0.0"),
            description = obj.optString("description", ""),
            permissions = perms,
            views = views,
            hooks = hooks,
        )
    }

    fun extractAndParseZip(stream: InputStream, pluginsRoot: File): Result<PluginManifest> = runCatching {
        val staging = File(pluginsRoot, "_staging_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val canonicalStaging = staging.canonicalFile
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val outFile = File(canonicalStaging, entry.name).canonicalFile
                        require(outFile.path.startsWith(canonicalStaging.path + File.separator)) {
                            "检测到非法压缩包路径: ${entry.name}"
                        }
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { zis.copyTo(it) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            val manifestFile = File(canonicalStaging, "plugin.json")
            require(manifestFile.exists()) { "插件包缺少 plugin.json" }
            val manifest = parseManifestJson(manifestFile.readText()).getOrThrow()
            val safeId = manifest.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dest = File(pluginsRoot, safeId)
            if (dest.exists()) dest.deleteRecursively()
            canonicalStaging.renameTo(dest)
            manifest
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }
}

class PluginManager(context: Context) {
    private val rootDir = File(context.filesDir, "plugins").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("todo_plugin_prefs", Context.MODE_PRIVATE)

    fun listPlugins(): List<PluginManifest> {
        val disabled = disabledSet()
        return rootDir.listFiles { f -> f.isDirectory && !f.name.startsWith("_") }
            ?.sortedBy { it.name }
            ?.mapNotNull { dir ->
                val manifestFile = File(dir, "plugin.json")
                if (!manifestFile.exists()) return@mapNotNull null
                PluginPackParser.parseManifestJson(manifestFile.readText()).getOrNull()?.let { m ->
                    m.copy(enabled = m.id !in disabled)
                }
            }.orEmpty()
    }

    fun importPluginZip(stream: InputStream): Result<PluginManifest> =
        PluginPackParser.extractAndParseZip(stream, rootDir)

    fun setPluginEnabled(pluginId: String, enabled: Boolean) {
        val next = disabledSet().toMutableSet()
        if (enabled) next.remove(pluginId) else next.add(pluginId)
        prefs.edit().putStringSet("disabled_ids", next).apply()
    }

    fun disableAllPlugins() {
        val allIds = listPlugins().map { it.id }.toSet()
        prefs.edit().putStringSet("disabled_ids", allIds).apply()
    }

    fun uninstallPlugin(pluginId: String) {
        val safeId = pluginId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        File(rootDir, safeId).deleteRecursively()
    }

    private fun disabledSet(): Set<String> =
        prefs.getStringSet("disabled_ids", emptySet()).orEmpty()
}
