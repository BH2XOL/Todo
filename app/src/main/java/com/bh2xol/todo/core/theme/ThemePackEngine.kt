package com.bh2xol.todo.core.theme

import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

enum class ListDensity {
    COMPACT,
    COMFORTABLE,
    SPACIOUS,
}

data class ThemeTokens(
    val cornerRadiusDp: Int = 16,
    val cardSpacingDp: Int = 10,
    val listDensity: ListDensity = ListDensity.COMFORTABLE,
    val fontScale: Float = 1.0f,
    val cardOpacity: Float = 1.0f,
    val backgroundBlurDp: Int = 0,
)

data class ThemePalette(
    val primary: Long,
    val onPrimary: Long,
    val surface: Long,
    val surfaceContainer: Long,
    val card: Long,
    val onSurface: Long,
    val mutedText: Long,
    val outline: Long,
    val quadrantHigh: Long = 0xFFD93025,
    val quadrantMedium: Long = 0xFFF9AB00,
    val quadrantLow: Long = 0xFF1E8E3E,
    val quadrantNone: Long = 0xFF9AA0A6,
)

data class ThemePack(
    val schemaVersion: Int = 1,
    val id: String = "default.md3",
    val name: String = "Material 3 默认",
    val author: String = "BH2XOL",
    val version: String = "1.0.0",
    val description: String = "",
    val tokens: ThemeTokens = ThemeTokens(),
    val light: ThemePalette = DefaultLightPalette,
    val dark: ThemePalette = DefaultDarkPalette,
    val lightBgPath: String? = null,
    val darkBgPath: String? = null,
    val iconOverridesSvg: Map<String, String> = emptyMap(),
) {
    fun toJsonString(): String {
        fun hex(color: Long): String = "#%08X".format(color)
        fun paletteObj(p: ThemePalette) = JSONObject()
            .put("primary", hex(p.primary))
            .put("onPrimary", hex(p.onPrimary))
            .put("surface", hex(p.surface))
            .put("surfaceContainer", hex(p.surfaceContainer))
            .put("card", hex(p.card))
            .put("onSurface", hex(p.onSurface))
            .put("mutedText", hex(p.mutedText))
            .put("outline", hex(p.outline))
            .put("quadrantHigh", hex(p.quadrantHigh))
            .put("quadrantMedium", hex(p.quadrantMedium))
            .put("quadrantLow", hex(p.quadrantLow))
            .put("quadrantNone", hex(p.quadrantNone))

        val tokensObj = JSONObject()
            .put("cornerRadiusDp", tokens.cornerRadiusDp)
            .put("cardSpacingDp", tokens.cardSpacingDp)
            .put("listDensity", tokens.listDensity.name.lowercase())
            .put("fontScale", tokens.fontScale.toDouble())
            .put("cardOpacity", tokens.cardOpacity.toDouble())
            .put("backgroundBlurDp", tokens.backgroundBlurDp)

        return JSONObject()
            .put("schemaVersion", schemaVersion)
            .put("id", id)
            .put("name", name)
            .put("author", author)
            .put("version", version)
            .put("description", description)
            .put("tokens", tokensObj)
            .put("light", paletteObj(light))
            .put("dark", paletteObj(dark))
            .toString(2)
    }

    companion object {
        val DefaultLightPalette = ThemePalette(
            primary = 0xFF0B57D0,
            onPrimary = 0xFFFFFFFF,
            surface = 0xFFF8F9FC,
            surfaceContainer = 0xFFEEF2F8,
            card = 0xFFFFFFFF,
            onSurface = 0xFF1B1B1F,
            mutedText = 0xFF44474F,
            outline = 0xFFC4C6D0,
            quadrantHigh = 0xFFD93025,
            quadrantMedium = 0xFFF9AB00,
            quadrantLow = 0xFF1E8E3E,
            quadrantNone = 0xFF9AA0A6,
        )

        val DefaultDarkPalette = ThemePalette(
            primary = 0xFFA8C7FA,
            onPrimary = 0xFF062E6F,
            surface = 0xFF111318,
            surfaceContainer = 0xFF1B1D23,
            card = 0xFF23262E,
            onSurface = 0xFFE3E2E6,
            mutedText = 0xFFC4C6D0,
            outline = 0xFF44474F,
            quadrantHigh = 0xFFF28B82,
            quadrantMedium = 0xFFFDD663,
            quadrantLow = 0xFF81C995,
            quadrantNone = 0xFF9AA0A6,
        )

        val Default = ThemePack()
    }
}

/**
 * Parses Interface A (.zip Theme Pack) safely with Zip-Slip path sanitization.
 */
object ThemePackParser {

    fun parseThemeJson(rawJson: String, extractedRoot: File? = null): Result<ThemePack> = runCatching {
        val root = JSONObject(rawJson)
        val id = root.optString("id").trim().ifBlank { "custom.theme" }
        val name = root.optString("name").trim().ifBlank { id }
        val tokensObj = root.optJSONObject("tokens")
        val tokens = if (tokensObj == null) {
            ThemeTokens()
        } else {
            ThemeTokens(
                cornerRadiusDp = tokensObj.optInt("cornerRadiusDp", 16).coerceIn(0, 32),
                cardSpacingDp = tokensObj.optInt("cardSpacingDp", 10).coerceIn(2, 24),
                listDensity = runCatching {
                    ListDensity.valueOf(tokensObj.optString("listDensity", "COMFORTABLE").uppercase())
                }.getOrDefault(ListDensity.COMFORTABLE),
                fontScale = tokensObj.optDouble("fontScale", 1.0).toFloat().coerceIn(0.8f, 1.4f),
                cardOpacity = tokensObj.optDouble("cardOpacity", 1.0).toFloat().coerceIn(0.3f, 1.0f),
                backgroundBlurDp = tokensObj.optInt("backgroundBlurDp", 0).coerceIn(0, 32),
            )
        }

        val light = parsePalette(root.optJSONObject("light"), ThemePack.DefaultLightPalette)
        val dark = parsePalette(root.optJSONObject("dark"), ThemePack.DefaultDarkPalette)

        val bgObj = root.optJSONObject("backgrounds")
        val lightBg = resolveSafeAsset(extractedRoot, bgObj?.optString("lightImage"))
        val darkBg = resolveSafeAsset(extractedRoot, bgObj?.optString("darkImage"))

        val iconsObj = root.optJSONObject("iconOverrides")
        val iconOverrides = mutableMapOf<String, String>()
        if (iconsObj != null && extractedRoot != null) {
            val keys = iconsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val path = resolveSafeAsset(extractedRoot, iconsObj.optString(key))
                if (path != null) {
                    val file = File(path)
                    if (file.exists()) {
                        iconOverrides[key] = file.readText()
                    }
                }
            }
        }

        ThemePack(
            schemaVersion = root.optInt("schemaVersion", 1),
            id = id,
            name = name,
            author = root.optString("author", "Custom"),
            version = root.optString("version", "1.0.0"),
            description = root.optString("description", ""),
            tokens = tokens,
            light = light,
            dark = dark,
            lightBgPath = lightBg,
            darkBgPath = darkBg,
            iconOverridesSvg = iconOverrides,
        )
    }

    fun extractAndParseZip(zipStream: InputStream, destinationDir: File): Result<ThemePack> = runCatching {
        if (destinationDir.exists()) destinationDir.deleteRecursively()
        destinationDir.mkdirs()

        val canonicalRoot = destinationDir.canonicalFile
        ZipInputStream(zipStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val outFile = File(canonicalRoot, entry.name).canonicalFile
                    require(outFile.path.startsWith(canonicalRoot.path + File.separator)) {
                        "检测到非法压缩包路径: ${entry.name}"
                    }
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { zis.copyTo(it) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val manifest = File(canonicalRoot, "theme.json")
        require(manifest.exists()) { "主题包缺少 theme.json" }
        parseThemeJson(manifest.readText(), canonicalRoot).getOrThrow()
    }

    fun parseHexColor(raw: String, fallback: Long): Long {
        val clean = raw.trim().removePrefix("#")
        if (clean.length != 6 && clean.length != 8) return fallback
        val parsed = clean.toLongOrNull(16) ?: return fallback
        return if (clean.length == 6) (0xFF000000L or parsed) else parsed
    }

    private fun parsePalette(obj: JSONObject?, fallback: ThemePalette): ThemePalette {
        if (obj == null) return fallback
        return ThemePalette(
            primary = parseHexColor(obj.optString("primary"), fallback.primary),
            onPrimary = parseHexColor(obj.optString("onPrimary"), fallback.onPrimary),
            surface = parseHexColor(obj.optString("surface"), fallback.surface),
            surfaceContainer = parseHexColor(obj.optString("surfaceContainer"), fallback.surfaceContainer),
            card = parseHexColor(obj.optString("card"), fallback.card),
            onSurface = parseHexColor(obj.optString("onSurface"), fallback.onSurface),
            mutedText = parseHexColor(obj.optString("mutedText"), fallback.mutedText),
            outline = parseHexColor(obj.optString("outline"), fallback.outline),
            quadrantHigh = parseHexColor(obj.optString("quadrantHigh"), fallback.quadrantHigh),
            quadrantMedium = parseHexColor(obj.optString("quadrantMedium"), fallback.quadrantMedium),
            quadrantLow = parseHexColor(obj.optString("quadrantLow"), fallback.quadrantLow),
            quadrantNone = parseHexColor(obj.optString("quadrantNone"), fallback.quadrantNone),
        )
    }

    private fun resolveSafeAsset(root: File?, relative: String?): String? {
        if (root == null || relative.isNullOrBlank()) return null
        val target = File(root, relative).canonicalFile
        if (!target.path.startsWith(root.canonicalPath + File.separator)) return null
        return if (target.exists()) target.absolutePath else null
    }
}
