package com.bh2xol.todo.core.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.io.InputStream

enum class DarkModePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

val LocalTodoThemePack = staticCompositionLocalOf { ThemePack.Default }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalTodoCardOpacity = staticCompositionLocalOf { 1f }

@Composable
fun accessibleAccentColor(
    colorLong: Long,
    isDark: Boolean = LocalIsDarkTheme.current,
    surfaceColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    minContrast: Double = 4.5,
): Color {
    val surfaceArgb = surfaceColor.copy(alpha = 1f).toArgb().toLong() and 0xFFFFFFFFL
    return Color(
        ThemeContrast.accessibleAccentArgb(
            colorLong = colorLong,
            isDark = isDark,
            darkSurfaceArgb = surfaceArgb,
            minContrast = minContrast,
        )
    )
}

fun Long.toAccessibleAccentColor(
    isDark: Boolean,
    darkSurfaceArgb: Long = ThemePack.DefaultDarkPalette.card,
    minContrast: Double = 4.5,
): Color = Color(
    ThemeContrast.accessibleAccentArgb(
        colorLong = this,
        isDark = isDark,
        darkSurfaceArgb = darkSurfaceArgb,
        minContrast = minContrast,
    )
)

class ThemeStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("todo_theme_prefs", Context.MODE_PRIVATE)
    private val themesRoot = File(context.filesDir, "themes")
    private val legacyActiveDir = File(context.filesDir, "active_theme")

    var darkMode: DarkModePreference
        get() = runCatching {
            DarkModePreference.valueOf(prefs.getString("dark_mode", "SYSTEM") ?: "SYSTEM")
        }.getOrDefault(DarkModePreference.SYSTEM)
        set(value) = prefs.edit().putString("dark_mode", value.name).apply()

    var useDynamicColor: Boolean
        get() = prefs.getBoolean("dynamic_color", false)
        set(value) = prefs.edit().putBoolean("dynamic_color", value).apply()

    var activeThemeId: String?
        get() = prefs.getString("active_theme_id", null)?.takeIf { it.isNotBlank() }
        set(value) {
            if (value.isNullOrBlank()) {
                prefs.edit().remove("active_theme_id").apply()
            } else {
                prefs.edit().putString("active_theme_id", value).apply()
            }
        }

    private fun safeThemeDirName(id: String): String {
        val cleaned = id.lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "_")
            .trim('_')
        return cleaned.ifBlank { "theme_${id.hashCode().toUInt()}" }
    }

    private fun migrateLegacyThemeIfNeeded() {
        val legacyManifest = File(legacyActiveDir, "theme.json")
        if (!legacyManifest.exists()) return
        runCatching {
            val parsed = ThemePackParser.parseThemeJson(legacyManifest.readText(), legacyActiveDir).getOrNull()
                ?: return
            val targetDir = File(themesRoot, safeThemeDirName(parsed.id))
            if (!targetDir.exists()) {
                targetDir.mkdirs()
                legacyActiveDir.copyRecursively(targetDir, overwrite = true)
            }
            if (activeThemeId == null) {
                activeThemeId = parsed.id
            }
            legacyActiveDir.deleteRecursively()
        }
    }

    fun listThemes(): List<ThemePack> {
        migrateLegacyThemeIfNeeded()
        if (!themesRoot.exists()) return emptyList()
        return themesRoot.listFiles()
            .orEmpty()
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .mapNotNull { dir ->
                val manifest = File(dir, "theme.json")
                if (!manifest.exists()) return@mapNotNull null
                runCatching {
                    ThemePackParser.parseThemeJson(manifest.readText(), dir).getOrNull()
                }.getOrNull()
            }
            .sortedBy { it.name.lowercase() }
    }

    fun loadActiveTheme(): ThemePack {
        migrateLegacyThemeIfNeeded()
        val id = activeThemeId ?: return ThemePack.Default
        return listThemes().firstOrNull { it.id == id } ?: ThemePack.Default
    }

    fun importThemeZip(stream: InputStream): Result<ThemePack> = runCatching {
        migrateLegacyThemeIfNeeded()
        themesRoot.mkdirs()
        val tempDir = File(themesRoot, ".tmp_import_${System.currentTimeMillis()}")
        try {
            val parsed = ThemePackParser.extractAndParseZip(stream, tempDir).getOrThrow()
            val targetDir = File(themesRoot, safeThemeDirName(parsed.id))
            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()
            tempDir.copyRecursively(targetDir, overwrite = true)
            val manifest = File(targetDir, "theme.json")
            val finalPack = ThemePackParser.parseThemeJson(manifest.readText(), targetDir).getOrThrow()
            activeThemeId = finalPack.id
            finalPack
        } finally {
            if (tempDir.exists()) tempDir.deleteRecursively()
        }
    }

    fun selectTheme(themeId: String): ThemePack {
        migrateLegacyThemeIfNeeded()
        if (themeId == ThemePack.Default.id) {
            activeThemeId = null
            return ThemePack.Default
        }
        val match = listThemes().firstOrNull { it.id == themeId } ?: return ThemePack.Default
        activeThemeId = match.id
        return match
    }

    fun deleteTheme(themeId: String): ThemePack {
        migrateLegacyThemeIfNeeded()
        val dir = themesRoot.listFiles().orEmpty().firstOrNull { d ->
            if (!d.isDirectory) return@firstOrNull false
            val manifest = File(d, "theme.json")
            if (!manifest.exists()) return@firstOrNull false
            runCatching {
                ThemePackParser.parseThemeJson(manifest.readText(), d).getOrNull()?.id == themeId
            }.getOrDefault(false)
        }
        dir?.deleteRecursively()
        if (activeThemeId == themeId) {
            activeThemeId = null
            return ThemePack.Default
        }
        return loadActiveTheme()
    }

    fun resetToDefault() {
        migrateLegacyThemeIfNeeded()
        activeThemeId = null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun ThemePalette.toColorScheme(isDark: Boolean): ColorScheme {
    val t = ThemeContrast.resolveColorTokens(this, isDark)
    return if (isDark) {
        darkColorScheme(
            primary = Color(t.primary),
            onPrimary = Color(t.onPrimary),
            primaryContainer = Color(t.primaryContainer),
            onPrimaryContainer = Color(t.onPrimaryContainer),
            inversePrimary = Color(t.inversePrimary),
            secondary = Color(t.secondary),
            onSecondary = Color(t.onSecondary),
            secondaryContainer = Color(t.secondaryContainer),
            onSecondaryContainer = Color(t.onSecondaryContainer),
            tertiary = Color(t.tertiary),
            onTertiary = Color(t.onTertiary),
            tertiaryContainer = Color(t.tertiaryContainer),
            onTertiaryContainer = Color(t.onTertiaryContainer),
            background = Color(t.background),
            onBackground = Color(t.onBackground),
            surface = Color(t.surface),
            onSurface = Color(t.onSurface),
            surfaceVariant = Color(t.surfaceVariant),
            onSurfaceVariant = Color(t.onSurfaceVariant),
            surfaceTint = Color.Transparent,
            inverseSurface = Color(t.inverseSurface),
            inverseOnSurface = Color(t.inverseOnSurface),
            error = Color(t.error),
            onError = Color(t.onError),
            errorContainer = Color(t.errorContainer),
            onErrorContainer = Color(t.onErrorContainer),
            outline = Color(t.outline),
            outlineVariant = Color(t.outlineVariant),
            scrim = Color(t.scrim),
            surfaceBright = Color(t.surfaceBright),
            surfaceDim = Color(t.surfaceDim),
            surfaceContainer = Color(t.surfaceContainer),
            surfaceContainerHigh = Color(t.surfaceContainerHigh),
            surfaceContainerHighest = Color(t.surfaceContainerHighest),
            surfaceContainerLow = Color(t.surfaceContainerLow),
            surfaceContainerLowest = Color(t.surfaceContainerLowest),
        )
    } else {
        lightColorScheme(
            primary = Color(t.primary),
            onPrimary = Color(t.onPrimary),
            primaryContainer = Color(t.primaryContainer),
            onPrimaryContainer = Color(t.onPrimaryContainer),
            inversePrimary = Color(t.inversePrimary),
            secondary = Color(t.secondary),
            onSecondary = Color(t.onSecondary),
            secondaryContainer = Color(t.secondaryContainer),
            onSecondaryContainer = Color(t.onSecondaryContainer),
            tertiary = Color(t.tertiary),
            onTertiary = Color(t.onTertiary),
            tertiaryContainer = Color(t.tertiaryContainer),
            onTertiaryContainer = Color(t.onTertiaryContainer),
            background = Color(t.background),
            onBackground = Color(t.onBackground),
            surface = Color(t.surface),
            onSurface = Color(t.onSurface),
            surfaceVariant = Color(t.surfaceVariant),
            onSurfaceVariant = Color(t.onSurfaceVariant),
            surfaceTint = Color.Transparent,
            inverseSurface = Color(t.inverseSurface),
            inverseOnSurface = Color(t.inverseOnSurface),
            error = Color(t.error),
            onError = Color(t.onError),
            errorContainer = Color(t.errorContainer),
            onErrorContainer = Color(t.onErrorContainer),
            outline = Color(t.outline),
            outlineVariant = Color(t.outlineVariant),
            scrim = Color(t.scrim),
            surfaceBright = Color(t.surfaceBright),
            surfaceDim = Color(t.surfaceDim),
            surfaceContainer = Color(t.surfaceContainer),
            surfaceContainerHigh = Color(t.surfaceContainerHigh),
            surfaceContainerHighest = Color(t.surfaceContainerHighest),
            surfaceContainerLow = Color(t.surfaceContainerLow),
            surfaceContainerLowest = Color(t.surfaceContainerLowest),
        )
    }
}

@Composable
fun TodoAppTheme(
    themePack: ThemePack = ThemePack.Default,
    darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (darkMode) {
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }

    val colorScheme = if (useDynamicColor && themePack.id == ThemePack.Default.id && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val ctx = LocalContext.current
        (if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx))
            .copy(surfaceTint = Color.Transparent)
    } else {
        val palette = if (isDark) themePack.dark else themePack.light
        palette.toColorScheme(isDark = isDark)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        val bgArgb = colorScheme.background.toArgb()
        SideEffect {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                view.isForceDarkAllowed = false
            }
            view.context.findActivity()?.window?.let { window ->
                window.setBackgroundDrawable(ColorDrawable(bgArgb))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.decorView.isForceDarkAllowed = false
                }
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    }

    val radius = themePack.tokens.cornerRadiusDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((radius * 0.55f).coerceAtLeast(6.dp)),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape((radius * 1.35f).coerceAtMost(28.dp)),
    )

    val scale = themePack.tokens.fontScale
    val base = Typography()
    val scaledTypography = Typography(
        headlineMedium = base.headlineMedium.copy(fontSize = base.headlineMedium.fontSize * scale),
        headlineSmall = base.headlineSmall.copy(fontSize = base.headlineSmall.fontSize * scale),
        titleLarge = base.titleLarge.copy(fontSize = base.titleLarge.fontSize * scale),
        titleMedium = base.titleMedium.copy(fontSize = base.titleMedium.fontSize * scale),
        titleSmall = base.titleSmall.copy(fontSize = base.titleSmall.fontSize * scale),
        bodyLarge = base.bodyLarge.copy(fontSize = base.bodyLarge.fontSize * scale),
        bodyMedium = base.bodyMedium.copy(fontSize = base.bodyMedium.fontSize * scale),
        bodySmall = base.bodySmall.copy(fontSize = base.bodySmall.fontSize * scale),
        labelLarge = base.labelLarge.copy(fontSize = base.labelLarge.fontSize * scale),
        labelMedium = base.labelMedium.copy(fontSize = base.labelMedium.fontSize * scale),
        labelSmall = base.labelSmall.copy(fontSize = base.labelSmall.fontSize * scale),
    )

    val cardOpacity = themePack.tokens.cardOpacity.coerceIn(0.4f, 1f)

    CompositionLocalProvider(
        LocalTodoThemePack provides themePack,
        LocalIsDarkTheme provides isDark,
        LocalTodoCardOpacity provides cardOpacity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = scaledTypography,
            content = content,
        )
    }
}

/**
 * Renders optional theme-pack background image with configured blur beneath the app content.
 */
@Composable
fun ThemeBackgroundContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val pack = LocalTodoThemePack.current
    val isDark = LocalIsDarkTheme.current
    val bgPath = if (isDark) pack.darkBgPath else pack.lightBgPath
    val bitmap = remember(bgPath) {
        bgPath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (bitmap != null) {
            val blurMod = if (pack.tokens.backgroundBlurDp > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(pack.tokens.backgroundBlurDp.dp)
            } else {
                Modifier
            }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod),
            )
        }
        content()
    }
}
