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
    fun `built-in tool schema includes web_search only when enabled`() {
        val withoutSearch = AssistantEngine.buildBuiltInToolSchemas(includeWebSearch = false)
        assertEquals(3, withoutSearch.length())

        val withSearch = AssistantEngine.buildBuiltInToolSchemas(includeWebSearch = true)
        assertEquals(4, withSearch.length())
    }
}
