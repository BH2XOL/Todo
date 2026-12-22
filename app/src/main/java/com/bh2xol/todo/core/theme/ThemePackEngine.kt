package com.bh2xol.todo.core.theme

import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.pow
import kotlin.math.roundToInt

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
    val name: String = "默认主题",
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
            primary = 0xFF2563EB,
            onPrimary = 0xFFFFFFFF,
            surface = 0xFFF6F8FA,
            surfaceContainer = 0xFFEEF2F6,
            card = 0xFFFFFFFF,
            onSurface = 0xFF1E293B,
            mutedText = 0xFF64748B,
            outline = 0xFFDDE4EC,
            quadrantHigh = 0xFFDC2626,
            quadrantMedium = 0xFFD97706,
            quadrantLow = 0xFF16A34A,
            quadrantNone = 0xFF94A3B8,
        )

        val DefaultDarkPalette = ThemePalette(
            primary = 0xFF60A5FA,
            onPrimary = 0xFF0B2545,
            surface = 0xFF0F1419,
            surfaceContainer = 0xFF171E26,
            card = 0xFF1E2732,
            onSurface = 0xFFE2E8F0,
            mutedText = 0xFF94A3B8,
            outline = 0xFF334155,
            quadrantHigh = 0xFFF87171,
            quadrantMedium = 0xFFFBBF24,
            quadrantLow = 0xFF4ADE80,
            quadrantNone = 0xFF94A3B8,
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

/**
 * Complete Material 3 color token set derived from a [ThemePalette] without leaving any
 * stock MD3 purple/lavender fallback slots unset.
 */
data class ThemeColorTokens(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val inversePrimary: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val surfaceTint: Long,
    val inverseSurface: Long,
    val inverseOnSurface: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val outline: Long,
    val outlineVariant: Long,
    val scrim: Long,
    val surfaceBright: Long,
    val surfaceDim: Long,
    val surfaceContainer: Long,
    val surfaceContainerHigh: Long,
    val surfaceContainerHighest: Long,
    val surfaceContainerLow: Long,
    val surfaceContainerLowest: Long,
)

/**
 * Pure-Kotlin WCAG 2.1 color contrast helpers so palette accent colors remain legible on dark surfaces.
 */
object ThemeContrast {

    fun blendArgb(fromArgb: Long, toArgb: Long, ratio: Float): Long {
        val t = ratio.coerceIn(0f, 1f)
        val a1 = ((fromArgb ushr 24) and 0xFFL).toInt()
        val r1 = ((fromArgb ushr 16) and 0xFFL).toInt()
        val g1 = ((fromArgb ushr 8) and 0xFFL).toInt()
        val b1 = (fromArgb and 0xFFL).toInt()

        val a2 = ((toArgb ushr 24) and 0xFFL).toInt()
        val r2 = ((toArgb ushr 16) and 0xFFL).toInt()
        val g2 = ((toArgb ushr 8) and 0xFFL).toInt()
        val b2 = (toArgb and 0xFFL).toInt()

        val a = (a1 + (a2 - a1) * t).roundToInt().coerceIn(0, 255).toLong()
        val r = (r1 + (r2 - r1) * t).roundToInt().coerceIn(0, 255).toLong()
        val g = (g1 + (g2 - g1) * t).roundToInt().coerceIn(0, 255).toLong()
        val b = (b1 + (b2 - b1) * t).roundToInt().coerceIn(0, 255).toLong()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun resolveColorTokens(palette: ThemePalette, isDark: Boolean): ThemeColorTokens {
        val white = 0xFFFFFFFFL
        val black = 0xFF000000L
        if (isDark) {
            val primaryContainer = blendArgb(palette.card, palette.primary, 0.22f)
            val primaryContainerText = blendArgb(palette.primary, white, 0.60f)
            val onPrimaryContainer = if (contrastRatio(primaryContainerText, primaryContainer) >= 4.5) {
                primaryContainerText
            } else {
                palette.onSurface
            }
            val secondary = palette.mutedText
            val onSecondary = if (contrastRatio(palette.surface, secondary) >= 4.5) palette.surface else black
            val secondaryContainer = blendArgb(palette.card, palette.primary, 0.18f)
            val tertiary = blendArgb(palette.primary, palette.mutedText, 0.40f)
            val onTertiary = if (contrastRatio(palette.onPrimary, tertiary) >= 4.5) {
                palette.onPrimary
            } else if (contrastRatio(palette.surface, tertiary) >= 4.5) {
                palette.surface
            } else {
                black
            }
            val tertiaryContainer = blendArgb(palette.card, palette.primary, 0.12f)
            val error = palette.quadrantHigh
            val onError = if (contrastRatio(0xFF450A0AL, error) >= 4.5) 0xFF450A0AL else black
            val errorContainer = blendArgb(palette.card, 0xFFB91C1CL, 0.30f)
            val errorContainerText = blendArgb(palette.quadrantHigh, white, 0.50f)
            val onErrorContainer = if (contrastRatio(errorContainerText, errorContainer) >= 4.5) {
                errorContainerText
            } else {
                palette.onSurface
            }

            return ThemeColorTokens(
                primary = palette.primary,
                onPrimary = palette.onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                inversePrimary = blendArgb(palette.primary, palette.surface, 0.45f),
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = palette.onSurface,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = palette.onSurface,
                background = palette.surface,
                onBackground = palette.onSurface,
                surface = palette.surface,
                onSurface = palette.onSurface,
                surfaceVariant = blendArgb(palette.card, palette.outline, 0.25f),
                onSurfaceVariant = palette.mutedText,
                surfaceTint = 0x00000000L,
                inverseSurface = palette.onSurface,
                inverseOnSurface = palette.surface,
                error = error,
                onError = onError,
                errorContainer = errorContainer,
                onErrorContainer = onErrorContainer,
                outline = blendArgb(palette.outline, palette.mutedText, 0.25f),
                outlineVariant = palette.outline,
                scrim = black,
                surfaceBright = blendArgb(palette.card, palette.outline, 0.60f),
                surfaceDim = palette.surface,
                surfaceContainer = palette.surfaceContainer,
                surfaceContainerHigh = blendArgb(palette.card, palette.outline, 0.28f),
                surfaceContainerHighest = blendArgb(palette.card, palette.outline, 0.50f),
                surfaceContainerLow = palette.card,
                surfaceContainerLowest = blendArgb(palette.surface, black, 0.35f),
            )
        } else {
            val primaryContainer = blendArgb(palette.card, palette.primary, 0.14f)
            val primaryContainerText = blendArgb(palette.primary, palette.onSurface, 0.45f)
            val onPrimaryContainer = if (contrastRatio(primaryContainerText, primaryContainer) >= 4.5) {
                primaryContainerText
            } else {
                palette.onSurface
            }
            val secondary = palette.mutedText
            val onSecondary = if (contrastRatio(white, secondary) >= 4.5) white else palette.onSurface
            val secondaryContainer = blendArgb(palette.surfaceContainer, palette.primary, 0.12f)
            val tertiary = blendArgb(palette.primary, palette.mutedText, 0.40f)
            val onTertiary = if (contrastRatio(white, tertiary) >= 4.5) white else palette.onSurface
            val tertiaryContainer = blendArgb(palette.surfaceContainer, palette.primary, 0.08f)
            val error = palette.quadrantHigh
            val onError = if (contrastRatio(white, error) >= 4.5) white else black
            val errorContainer = blendArgb(palette.card, palette.quadrantHigh, 0.14f)
            val errorContainerText = blendArgb(palette.quadrantHigh, black, 0.45f)
            val onErrorContainer = if (contrastRatio(errorContainerText, errorContainer) >= 4.5) {
                errorContainerText
            } else {
                palette.onSurface
            }

            return ThemeColorTokens(
                primary = palette.primary,
                onPrimary = palette.onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                inversePrimary = blendArgb(palette.primary, white, 0.45f),
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = palette.onSurface,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = palette.onSurface,
                background = palette.surface,
                onBackground = palette.onSurface,
                surface = palette.surface,
                onSurface = palette.onSurface,
                surfaceVariant = palette.surfaceContainer,
                onSurfaceVariant = palette.mutedText,
                surfaceTint = 0x00000000L,
                inverseSurface = palette.onSurface,
                inverseOnSurface = palette.surface,
                error = error,
                onError = onError,
                errorContainer = errorContainer,
                onErrorContainer = onErrorContainer,
                outline = blendArgb(palette.outline, palette.mutedText, 0.30f),
                outlineVariant = palette.outline,
                scrim = black,
                surfaceBright = palette.card,
                surfaceDim = blendArgb(palette.surface, palette.outline, 0.50f),
                surfaceContainer = palette.surfaceContainer,
                surfaceContainerHigh = blendArgb(palette.surfaceContainer, palette.outline, 0.35f),
                surfaceContainerHighest = blendArgb(palette.surfaceContainer, palette.outline, 0.65f),
                surfaceContainerLow = palette.card,
                surfaceContainerLowest = palette.card,
            )
        }
    }

    fun relativeLuminance(argb: Long): Double {
        fun linearize(channel: Int): Double {
            val srgb = (channel.coerceIn(0, 255)) / 255.0
            return if (srgb <= 0.03928) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        val r = ((argb shr 16) and 0xFFL).toInt()
        val g = ((argb shr 8) and 0xFFL).toInt()
        val b = (argb and 0xFFL).toInt()
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    fun contrastRatio(foregroundArgb: Long, backgroundArgb: Long): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Lifts [argb] toward white while preserving RGB hue proportions until WCAG contrast against
     * [backgroundArgb] reaches at least [minContrast] (default 4.5:1 AA normal text).
     */
    fun lightenForDarkSurface(
        argb: Long,
        backgroundArgb: Long = ThemePack.DefaultDarkPalette.card,
        minContrast: Double = 4.5,
    ): Long {
        if (relativeLuminance(backgroundArgb) >= 0.5) return argb
        if (contrastRatio(argb, backgroundArgb) >= minContrast) return argb

        val alpha = (argb ushr 24) and 0xFFL
        val r0 = ((argb shr 16) and 0xFFL).toInt()
        val g0 = ((argb shr 8) and 0xFFL).toInt()
        val b0 = (argb and 0xFFL).toInt()

        fun blend(t: Double): Long {
            val r = (r0 + (255 - r0) * t).roundToInt().coerceIn(0, 255).toLong()
            val g = (g0 + (255 - g0) * t).roundToInt().coerceIn(0, 255).toLong()
            val b = (b0 + (255 - b0) * t).roundToInt().coerceIn(0, 255).toLong()
            return (alpha shl 24) or (r shl 16) or (g shl 8) or b
        }

        val targetContrast = minContrast + 0.08
        var lo = 0.0
        var hi = 1.0
        repeat(24) {
            val mid = (lo + hi) * 0.5
            if (contrastRatio(blend(mid), backgroundArgb) >= targetContrast) {
                hi = mid
            } else {
                lo = mid
            }
        }
        val candidate = blend(hi)
        return if (contrastRatio(candidate, backgroundArgb) >= minContrast) candidate else blend(1.0)
    }

    fun accessibleAccentArgb(
        colorLong: Long,
        isDark: Boolean,
        darkSurfaceArgb: Long = ThemePack.DefaultDarkPalette.card,
        minContrast: Double = 4.5,
    ): Long = if (isDark) {
        lightenForDarkSurface(colorLong, darkSurfaceArgb, minContrast)
    } else {
        colorLong
    }
}
