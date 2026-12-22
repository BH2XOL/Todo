package com.bh2xol.todo.core.i18n

import android.content.Context
import org.json.JSONObject
import java.io.File

data class LanguagePack(
    val schemaVersion: Int,
    val locale: String,
    val displayName: String,
    val author: String,
    val strings: Map<String, String>,
) {
    fun toJsonString(): String {
        val root = JSONObject()
            .put("schemaVersion", schemaVersion)
            .put("locale", locale)
            .put("displayName", displayName)
            .put("author", author)
        val mapObj = JSONObject()
        strings.toSortedMap().forEach { (k, v) -> mapObj.put(k, v) }
        root.put("strings", mapObj)
        return root.toString(2)
    }

    companion object {
        fun parseJson(raw: String): Result<LanguagePack> = runCatching {
            val obj = JSONObject(raw)
            val locale = obj.optString("locale").trim()
            require(locale.isNotBlank()) { "语言包缺少 locale 字段" }
            val displayName = obj.optString("displayName").ifBlank { locale }
            val author = obj.optString("author").ifBlank { "Custom" }
            val stringsObj = obj.optJSONObject("strings")
                ?: error("语言包缺少 strings 词条对象")
            val map = linkedMapOf<String, String>()
            val keys = stringsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = stringsObj.optString(k)
            }
            LanguagePack(
                schemaVersion = obj.optInt("schemaVersion", 1),
                locale = locale,
                displayName = displayName,
                author = author,
                strings = map,
            )
        }
    }
}

/**
 * External-JSON-driven i18n repository supporting built-in packs and custom imported packs.
 */
class I18nManager(private val context: Context) {
    private val customDir: File = File(context.filesDir, "i18n").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("todo_i18n_prefs", Context.MODE_PRIVATE)

    private val defaultZh: LanguagePack by lazy {
        loadAssetPack("i18n/zh-CN.json") ?: fallbackBuiltIn()
    }

    fun listAvailablePacks(): List<LanguagePack> {
        val packs = linkedMapOf<String, LanguagePack>()
        listOf("i18n/zh-CN.json", "i18n/en-US.json").forEach { path ->
            loadAssetPack(path)?.let { packs[it.locale] = it }
        }
        customDir.listFiles { f -> f.extension.equals("json", ignoreCase = true) }
            ?.sortedBy { it.name }
            ?.forEach { file ->
                LanguagePack.parseJson(file.readText()).getOrNull()?.let { packs[it.locale] = it }
            }
        if (packs.isEmpty()) {
            val fb = fallbackBuiltIn()
            packs[fb.locale] = fb
        }
        return packs.values.toList()
    }

    fun currentLocale(): String = prefs.getString("active_locale", "zh-CN") ?: "zh-CN"

    fun setLocale(locale: String) {
        prefs.edit().putString("active_locale", locale).apply()
    }

    fun currentPack(): LanguagePack {
        val active = currentLocale()
        return listAvailablePacks().firstOrNull { it.locale == active } ?: defaultZh
    }

    fun importCustomPack(rawJson: String): Result<LanguagePack> {
        val parsed = LanguagePack.parseJson(rawJson)
        val pack = parsed.getOrElse { return Result.failure(it) }
        val safeLocale = pack.locale.replace(Regex("[^A-Za-z0-9_-]"), "_")
        File(customDir, "$safeLocale.json").writeText(pack.toJsonString())
        setLocale(pack.locale)
        return Result.success(pack)
    }

    fun exportDefaultTemplate(): String = defaultZh.toJsonString()

    fun tr(key: String, pack: LanguagePack = currentPack()): String =
        pack.strings[key] ?: defaultZh.strings[key] ?: key

    private fun loadAssetPack(assetPath: String): LanguagePack? = runCatching {
        context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { reader ->
            LanguagePack.parseJson(reader.readText()).getOrNull()
        }
    }.getOrNull()

    private fun fallbackBuiltIn(): LanguagePack = LanguagePack(
        schemaVersion = 1,
        locale = "zh-CN",
        displayName = "简体中文",
        author = "BH2XOL",
        strings = mapOf("nav.todo" to "Todo", "nav.settings" to "设置"),
    )
}
