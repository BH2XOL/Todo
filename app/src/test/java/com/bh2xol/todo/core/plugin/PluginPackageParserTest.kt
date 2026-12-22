package com.bh2xol.todo.core.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PluginPackageParserTest {

    @Test
    fun `extracts and parses valid plugin zip package`() {
        val pluginJson = """
            {
              "schemaVersion": 1,
              "id": "bh2xol.weekly-md",
              "name": "周报导出",
              "permissions": ["todo.read"],
              "contributions": {
                "views": [
                  { "id": "weekly", "title": "周报", "entry": "ui/panel.html" }
                ],
                "hooks": [
                  { "event": "task.completed", "type": "webhook", "url": "https://example.com/hook" }
                ]
              }
            }
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("plugin.json"))
                zos.write(pluginJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val tmp = Files.createTempDirectory("plugin-test").toFile()
        try {
            val res = PluginPackParser.extractAndParseZip(ByteArrayInputStream(zipBytes), tmp)
            assertTrue(res.isSuccess)
            val m = res.getOrThrow()
            assertEquals("bh2xol.weekly-md", m.id)
            assertEquals(listOf("todo.read"), m.permissions)
            assertEquals(1, m.views.size)
            assertEquals(1, m.hooks.size)
        } finally {
            tmp.deleteRecursively()
        }
    }
}
