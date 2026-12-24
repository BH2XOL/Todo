package com.bh2xol.todo.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AssistantToolBridgeTest {

    @Test
    fun `composeSystemPrompt injects only enabled skills and current time context`() {
        val cfg = AssistantConfig(
            systemPrompt = "BASE",
            skills = listOf(
                AssistantSkill(name = "Planner", content = "Split into 3 steps", enabled = true),
                AssistantSkill(name = "Disabled", content = "Ignore me", enabled = false),
            ),
        )
        val fixedNow = ZonedDateTime.of(2026, 12, 24, 21, 15, 0, 0, ZoneId.of("Asia/Shanghai"))
        val prompt = AssistantEngine.composeSystemPrompt(cfg, now = fixedNow)
        assertTrue(prompt.contains("BASE"))
        assertTrue(prompt.contains("2026-12-24 21:15:00"))
        assertTrue(prompt.contains("Asia/Shanghai"))
        assertTrue(prompt.contains("+08:00"))
        assertTrue(prompt.contains("endAtIso"))
        assertTrue(prompt.contains("Planner"))
        assertTrue(prompt.contains("Split into 3 steps"))
        assertTrue(!prompt.contains("Ignore me"))
    }

    @Test
    fun `built-in tool schema includes get_task, filters, update fields, and optional web_search`() {
        val withoutSearch = AssistantEngine.buildBuiltInToolSchemas(includeWebSearch = false)
        assertEquals(6, withoutSearch.length())
        val namesWithout = List(withoutSearch.length()) { i ->
            withoutSearch.getJSONObject(i).getJSONObject("function").getString("name")
        }
        assertEquals(
            listOf("list_tasks", "get_task", "create_task", "update_task", "complete_task", "delete_task"),
            namesWithout,
        )

        val listProps = withoutSearch.getJSONObject(0)
            .getJSONObject("function")
            .getJSONObject("parameters")
            .getJSONObject("properties")
        assertTrue(listProps.has("folderId"))
        assertTrue(listProps.has("parentId"))
        assertTrue(listProps.has("includeCompleted"))
        assertTrue(listProps.has("dueAfter"))
        assertTrue(listProps.has("dueBefore"))
        assertTrue(listProps.has("limit"))

        val updateProps = withoutSearch.getJSONObject(3)
            .getJSONObject("function")
            .getJSONObject("parameters")
            .getJSONObject("properties")
        assertTrue(updateProps.has("folderId"))
        assertTrue(updateProps.has("parentId"))
        assertTrue(updateProps.has("tags"))

        val withSearch = AssistantEngine.buildBuiltInToolSchemas(includeWebSearch = true)
        assertEquals(7, withSearch.length())
        val namesWith = List(withSearch.length()) { i ->
            withSearch.getJSONObject(i).getJSONObject("function").getString("name")
        }
        assertTrue("web_search" in namesWith)
    }

    @Test
    fun `session store serializes and restores multiple chat sessions`() {
        val sessions = listOf(
            AssistantSession(
                id = "s1",
                title = "晚间计划",
                updatedAtMillis = 1000L,
                messages = listOf(
                    ChatMessage(id = "m1", role = "user", content = "帮我排一下今晚任务"),
                    ChatMessage(id = "m2", role = "assistant", content = "好的，已按时间排序。"),
                ),
            ),
            AssistantSession(
                id = "s2",
                title = "周报草稿",
                updatedAtMillis = 2000L,
                messages = emptyList(),
            ),
        )
        val raw = AssistantSessionStore.serializeSessions(sessions)
        val restored = AssistantSessionStore.parseSessions(raw)
        assertEquals(2, restored.size)
        assertEquals("s1", restored[0].id)
        assertEquals("晚间计划", restored[0].title)
        assertEquals(2, restored[0].messages.size)
        assertEquals("帮我排一下今晚任务", restored[0].messages[0].content)
        assertEquals("s2", restored[1].id)
        assertEquals(2000L, restored[1].updatedAtMillis)
    }

    @Test
    fun `parseSseOrJson parses plain JSON and SSE event streams`() {
        val plain = AssistantEngine.parseSseOrJson("""{"jsonrpc":"2.0","id":1,"result":{"ok":true}}""")
        assertEquals(1, plain.getInt("id"))
        assertTrue(plain.getJSONObject("result").getBoolean("ok"))

        val sse = """
            event: message
            data: {"jsonrpc":"2.0","id":1,"result":{"step":"first"}}

            event: message
            data: {"jsonrpc":"2.0","id":2,"result":{"tools":[{"name":"echo"}]}}
            data: [DONE]
        """.trimIndent()
        val parsedSse = AssistantEngine.parseSseOrJson(sse)
        assertEquals(2, parsedSse.getInt("id"))
        assertEquals(
            "echo",
            parsedSse.getJSONObject("result").getJSONArray("tools").getJSONObject(0).getString("name"),
        )
    }
}
