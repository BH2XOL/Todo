package com.bh2xol.todo.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantToolBridgeTest {

    @Test
    fun `composeSystemPrompt injects only enabled skills`() {
        val cfg = AssistantConfig(
            systemPrompt = "BASE",
            skills = listOf(
                AssistantSkill(name = "Planner", content = "Split into 3 steps", enabled = true),
                AssistantSkill(name = "Disabled", content = "Ignore me", enabled = false),
            ),
        )
        val prompt = AssistantEngine.composeSystemPrompt(cfg)
        assertTrue(prompt.contains("BASE"))
        assertTrue(prompt.contains("Planner"))
        assertTrue(prompt.contains("Split into 3 steps"))
        assertTrue(!prompt.contains("Ignore me"))
    }

    @Test
    fun `built-in tool schema includes all task tools and optional web_search`() {
        val withoutSearch = AssistantEngine.buildBuiltInToolSchemas(includeWebSearch = false)
        assertEquals(5, withoutSearch.length())
        val namesWithout = List(withoutSearch.length()) { i ->
            withoutSearch.getJSONObject(i).getJSONObject("function").getString("name")
        }
        assertEquals(
            listOf("list_tasks", "create_task", "update_task", "complete_task", "delete_task"),
            namesWithout,
        )

        val withSearch = AssistantEngine.buildBuiltInToolSchemas(includeWebSearch = true)
        assertEquals(6, withSearch.length())
        val namesWith = List(withSearch.length()) { i ->
            withSearch.getJSONObject(i).getJSONObject("function").getString("name")
        }
        assertTrue("web_search" in namesWith)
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
