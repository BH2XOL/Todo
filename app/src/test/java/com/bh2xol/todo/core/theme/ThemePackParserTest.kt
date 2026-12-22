package com.bh2xol.todo.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ThemePackParserTest {

    @Test
    fun `parses valid zip theme pack with custom tokens and colors`() {
        val themeJson = """
            {
              "schemaVersion": 1,
              "id": "ocean.v1",
              "name": "Ocean",
              "tokens": { "cornerRadiusDp": 20, "fontScale": 1.1 },
              "light": { "primary": "#112233" }
            }
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("theme.json"))
                zos.write(themeJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val tmpDir = Files.createTempDirectory("theme-test").toFile()
        try {
            val res = ThemePackParser.extractAndParseZip(ByteArrayInputStream(zipBytes), tmpDir)
            assertTrue(res.isSuccess)
            val pack = res.getOrThrow()
            assertEquals("ocean.v1", pack.id)
            assertEquals(20, pack.tokens.cornerRadiusDp)
            assertEquals(1.1f, pack.tokens.fontScale, 0.001f)
            assertEquals(0xFF112233L, pack.light.primary)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `blocks zip slip path traversal entries`() {
        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("../../evil.txt"))
                zos.write("nope".toByteArray())
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val tmpDir = Files.createTempDirectory("theme-slip").toFile()
        try {
            val res = ThemePackParser.extractAndParseZip(ByteArrayInputStream(zipBytes), tmpDir)
            assertTrue(res.isFailure)
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
