package com.bh2xol.todo.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

data class I18nState(
    val manager: I18nManager? = null,
    val pack: LanguagePack? = null,
) {
    fun tr(key: String, fallback: String = key): String {
        val m = manager ?: return fallback
        val p = pack ?: return fallback
        val resolved = m.tr(key, p)
        return if (resolved == key) fallback else resolved
    }
}

val LocalI18n = staticCompositionLocalOf { I18nState() }

@Composable
fun tr(key: String, fallback: String = key): String = LocalI18n.current.tr(key, fallback)
