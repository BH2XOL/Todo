package com.bh2xol.todo.core.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
val LocalIsDarkTheme = staticCompositionLocalOf { false }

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
                surfaceContainerHighest = Color(p.surfaceContainer),
                onBackground = Color(p.onSurface),
                onSurface = Color(p.onSurface),
                onSurfaceVariant = Color(p.mutedText),
                outline = Color(p.outline),
                outlineVariant = Color(p.outline),
            )
        } else {
            lightColorScheme(
                primary = Color(p.primary),
                onPrimary = Color(p.onPrimary),
                background = Color(p.surface),
                surface = Color(p.surface),
                surfaceContainer = Color(p.surfaceContainer),
                surfaceContainerLow = Color(p.card),
                surfaceContainerHighest = Color(p.surfaceContainer),
                onBackground = Color(p.onSurface),
                onSurface = Color(p.onSurface),
                onSurfaceVariant = Color(p.mutedText),
                outline = Color(p.outline),
                outlineVariant = Color(p.outline),
            )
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

    CompositionLocalProvider(
        LocalTodoThemePack provides themePack,
        LocalIsDarkTheme provides isDark,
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

    Box(modifier = modifier.fillMaxSize()) {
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
