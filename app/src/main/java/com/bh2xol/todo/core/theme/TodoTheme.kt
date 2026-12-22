package com.bh2xol.todo.core.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.InputStream

enum class DarkModePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

val LocalTodoThemePack = staticCompositionLocalOf { ThemePack.Default }

class ThemeStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("todo_theme_prefs", Context.MODE_PRIVATE)
    private val activeDir = File(context.filesDir, "active_theme")

    var darkMode: DarkModePreference
        get() = runCatching {
            DarkModePreference.valueOf(prefs.getString("dark_mode", "SYSTEM") ?: "SYSTEM")
        }.getOrDefault(DarkModePreference.SYSTEM)
        set(value) = prefs.edit().putString("dark_mode", value.name).apply()

    var useDynamicColor: Boolean
        get() = prefs.getBoolean("dynamic_color", false)
        set(value) = prefs.edit().putBoolean("dynamic_color", value).apply()

    fun loadActiveTheme(): ThemePack {
        val manifest = File(activeDir, "theme.json")
        if (!manifest.exists()) return ThemePack.Default
        return ThemePackParser.parseThemeJson(manifest.readText(), activeDir).getOrDefault(ThemePack.Default)
    }

    fun importThemeZip(stream: InputStream): Result<ThemePack> =
        ThemePackParser.extractAndParseZip(stream, activeDir)

    fun resetToDefault() {
        if (activeDir.exists()) activeDir.deleteRecursively()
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
        if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else {
        val p = if (isDark) themePack.dark else themePack.light
        if (isDark) {
            darkColorScheme(
                primary = Color(p.primary),
                onPrimary = Color(p.onPrimary),
                background = Color(p.surface),
                surface = Color(p.surface),
                surfaceContainer = Color(p.surfaceContainer),
                surfaceContainerLow = Color(p.card),
                onBackground = Color(p.onSurface),
                onSurface = Color(p.onSurface),
                onSurfaceVariant = Color(p.mutedText),
                outline = Color(p.outline),
            )
        } else {
            lightColorScheme(
                primary = Color(p.primary),
                onPrimary = Color(p.onPrimary),
                background = Color(p.surface),
                surface = Color(p.surface),
                surfaceContainer = Color(p.surfaceContainer),
                surfaceContainerLow = Color(p.card),
                onBackground = Color(p.onSurface),
                onSurface = Color(p.onSurface),
                onSurfaceVariant = Color(p.mutedText),
                outline = Color(p.outline),
            )
        }
    }

    val radius = themePack.tokens.cornerRadiusDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((radius * 0.6f).coerceAtLeast(4.dp)),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape((radius * 1.4f).coerceAtMost(28.dp)),
    )

    val scale = themePack.tokens.fontScale
    val base = Typography()
    val scaledTypography = Typography(
        bodyLarge = base.bodyLarge.copy(fontSize = base.bodyLarge.fontSize * scale),
        bodyMedium = base.bodyMedium.copy(fontSize = base.bodyMedium.fontSize * scale),
        bodySmall = base.bodySmall.copy(fontSize = base.bodySmall.fontSize * scale),
        titleLarge = base.titleLarge.copy(fontSize = base.titleLarge.fontSize * scale),
        titleMedium = base.titleMedium.copy(fontSize = base.titleMedium.fontSize * scale),
        labelMedium = base.labelMedium.copy(fontSize = base.labelMedium.fontSize * scale),
    )

    CompositionLocalProvider(LocalTodoThemePack provides themePack) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = scaledTypography,
            content = content,
        )
    }
}
