package com.bh2xol.todo.core.theme

import com.bh2xol.todo.core.model.DefaultParentPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun `all DefaultParentPalette colors meet WCAG AA 4_5 contrast on dark card surface`() {
        val darkCard = ThemePack.DefaultDarkPalette.card // 0xFF1E2732
        DefaultParentPalette.colors.forEach { colorLong ->
            val adjusted = ThemeContrast.accessibleAccentArgb(
                colorLong = colorLong,
                isDark = true,
                darkSurfaceArgb = darkCard,
            )
            val ratio = ThemeContrast.contrastRatio(adjusted, darkCard)
            assertTrue(
                "Expected contrast >= 4.5 for 0x${colorLong.toString(16)}, got $ratio (adjusted 0x${adjusted.toString(16)})",
                ratio >= 4.5,
            )
            // Alpha preserved
            assertEquals(0xFFL, (adjusted ushr 24) and 0xFFL)
        }
    }

    @Test
    fun `light mode preserves original DefaultParentPalette colors unchanged`() {
        DefaultParentPalette.colors.forEach { colorLong ->
            val resolved = ThemeContrast.accessibleAccentArgb(
                colorLong = colorLong,
                isDark = false,
            )
            assertEquals(colorLong, resolved)
        }
    }

    @Test
    fun `already high contrast color is not altered in dark mode`() {
        val white = 0xFFFFFFFFL
        val darkCard = ThemePack.DefaultDarkPalette.card
        assertEquals(white, ThemeContrast.lightenForDarkSurface(white, darkCard))
    }

    @Test
    fun `resolved ColorScheme tokens have zero MD3 default purple leaks and transparent surfaceTint`() {
        val stockMd3Purples = setOf(
            0xFF6750A4L, 0xFFD0BCFFL, 0xFFEADDFFL, 0xFF4F378BL, 0xFF21005DL,
            0xFF625B71L, 0xFFCCC2DCL, 0xFFE8DEF8L, 0xFF4A4458L, 0xFF1D192BL,
            0xFF7D5260L, 0xFFEFB8C8L, 0xFFFFD8E4L, 0xFF633B48L, 0xFF31111DL,
            0xFFECE6F0L, 0xFF2B2930L, 0xFFF3EDF7L, 0xFFFEF7FFL, 0xFFE7E0ECL,
            0xFF49454FL, 0xFF313033L, 0xFFE6E1E5L, 0xFFF4EFF4L,
        )

        val lightTokens = ThemeContrast.resolveColorTokens(ThemePack.DefaultLightPalette, isDark = false)
        val darkTokens = ThemeContrast.resolveColorTokens(ThemePack.DefaultDarkPalette, isDark = true)

        listOf("light" to lightTokens, "dark" to darkTokens).forEach { (mode, tokens) ->
            assertEquals("$mode surfaceTint must be transparent", 0x00000000L, tokens.surfaceTint)
            val allValues = listOf(
                tokens.primary, tokens.onPrimary, tokens.primaryContainer, tokens.onPrimaryContainer,
                tokens.inversePrimary, tokens.secondary, tokens.onSecondary, tokens.secondaryContainer,
                tokens.onSecondaryContainer, tokens.tertiary, tokens.onTertiary, tokens.tertiaryContainer,
                tokens.onTertiaryContainer, tokens.background, tokens.onBackground, tokens.surface,
                tokens.onSurface, tokens.surfaceVariant, tokens.onSurfaceVariant, tokens.inverseSurface,
                tokens.inverseOnSurface, tokens.error, tokens.onError, tokens.errorContainer,
                tokens.onErrorContainer, tokens.outline, tokens.outlineVariant,
                tokens.surfaceBright, tokens.surfaceDim, tokens.surfaceContainer,
                tokens.surfaceContainerHigh, tokens.surfaceContainerHighest,
                tokens.surfaceContainerLow, tokens.surfaceContainerLowest,
            )
            allValues.forEach { argb ->
                assertFalse(
                    "$mode leaked stock MD3 purple token 0x${argb.toString(16)}",
                    argb in stockMd3Purples,
                )
            }

            // Key text/container pairs must pass WCAG AA (>= 4.5:1)
            assertTrue(ThemeContrast.contrastRatio(tokens.onPrimary, tokens.primary) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onPrimaryContainer, tokens.primaryContainer) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onSecondary, tokens.secondary) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onSecondaryContainer, tokens.secondaryContainer) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onBackground, tokens.background) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onSurface, tokens.surface) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onSurfaceVariant, tokens.surfaceContainerLow) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.inverseOnSurface, tokens.inverseSurface) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onError, tokens.error) >= 4.5)
            assertTrue(ThemeContrast.contrastRatio(tokens.onErrorContainer, tokens.errorContainer) >= 4.5)
        }
    }
}
