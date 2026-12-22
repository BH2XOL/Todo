package com.bh2xol.todo.core.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePackTest {

    @Test
    fun `parses custom language pack json and serializes back cleanly`() {
        val raw = """
            {
              "schemaVersion": 1,
              "locale": "ja-JP",
              "displayName": "日本語",
              "author": "Test",
              "strings": {
                "nav.todo": "タスク",
                "nav.settings": "設定"
              }
            }
        """.trimIndent()

        val parsed = LanguagePack.parseJson(raw)
        assertTrue(parsed.isSuccess)
        val pack = parsed.getOrThrow()
        assertEquals("ja-JP", pack.locale)
        assertEquals("日本語", pack.displayName)
        assertEquals("タスク", pack.strings["nav.todo"])

        val roundTrip = LanguagePack.parseJson(pack.toJsonString()).getOrThrow()
        assertEquals(pack, roundTrip)
    }

    @Test
    fun `rejects language pack without locale or strings`() {
        assertTrue(LanguagePack.parseJson("""{"displayName": "Bad"}""").isFailure)
        assertTrue(LanguagePack.parseJson("""{"locale": "en"}""").isFailure)
    }
}
