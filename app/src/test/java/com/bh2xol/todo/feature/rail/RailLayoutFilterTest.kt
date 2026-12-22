package com.bh2xol.todo.feature.rail

import com.bh2xol.todo.core.model.NavModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RailLayoutFilterTest {

    @Test
    fun `settings can never be hidden even when all hideable modules are hidden`() {
        val allHideable = NavModule.entries.filter { it.hideable }.toSet()
        val visible = RailLayoutFilter.visibleModules(allHideable)
        assertEquals(listOf(NavModule.SETTINGS), visible)
    }

    @Test
    fun `phone compact hides habit and countdown in phase 1 while keeping locked order`() {
        val visible = RailLayoutFilter.visibleModules(emptySet(), isPhoneCompact = true)
        assertTrue(NavModule.HABIT !in visible)
        assertTrue(NavModule.COUNTDOWN !in visible)
        assertEquals(
            listOf(
                NavModule.TODO,
                NavModule.CALENDAR,
                NavModule.SEARCH,
                NavModule.QUADRANT,
                NavModule.POMODORO,
                NavModule.ASSISTANT,
                NavModule.SETTINGS,
            ),
            visible,
        )
    }
}
