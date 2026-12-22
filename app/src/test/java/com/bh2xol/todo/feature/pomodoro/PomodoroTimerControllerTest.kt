package com.bh2xol.todo.feature.pomodoro

import com.bh2xol.todo.core.model.PomodoroSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroTimerControllerTest {

    private fun runCurrentPhaseToCompletion(
        controller: PomodoroTimerController,
        startMillis: Long,
    ): PomodoroSession? {
        assertFalse(controller.isRunning)
        controller.toggleStartPause(startMillis)
        assertTrue(controller.isRunning)
        val endMillis = startMillis + controller.phaseDurationSeconds() * 1000L
        return controller.tick(endMillis)
    }

    @Test
    fun `full four-round Goodtime cycle transitions Focus, ShortBreak, LongBreak, and resets`() {
        val controller = PomodoroTimerController(
            initialFocusMinutes = 25,
            initialShortBreakMinutes = 5,
            initialLongBreakMinutes = 15,
            initialCyclesBeforeLongBreak = 4,
        )

        assertEquals(PomodoroPhase.FOCUS, controller.currentPhase)
        assertEquals(0, controller.completedFocusInCycle)
        assertEquals(25 * 60, controller.remainingSeconds)
        assertEquals(0L, controller.completionEventId)
        assertNull(controller.lastCompletedPhase)

        var now = 1_000_000L
        val emittedSessions = mutableListOf<PomodoroSession>()

        // Rounds 1..3: Focus -> Short Break -> Focus
        for (round in 1..3) {
            val focusSession = runCurrentPhaseToCompletion(controller, now)
            assertNotNull("Round $round focus should emit a PomodoroSession", focusSession)
            emittedSessions += focusSession!!
            assertEquals(round, controller.completedFocusInCycle)
            assertEquals(PomodoroPhase.SHORT_BREAK, controller.currentPhase)
            assertEquals(5 * 60, controller.remainingSeconds)
            assertFalse(controller.isRunning)
            assertEquals(PomodoroPhase.FOCUS, controller.lastCompletedPhase)
            assertEquals((round * 2 - 1).toLong(), controller.completionEventId)

            now += 2_000_000L
            val breakResult = runCurrentPhaseToCompletion(controller, now)
            assertNull("Short break must not emit a PomodoroSession", breakResult)
            assertEquals(round, controller.completedFocusInCycle)
            assertEquals(PomodoroPhase.FOCUS, controller.currentPhase)
            assertEquals(25 * 60, controller.remainingSeconds)
            assertFalse(controller.isRunning)
            assertEquals(PomodoroPhase.SHORT_BREAK, controller.lastCompletedPhase)
            assertEquals((round * 2).toLong(), controller.completionEventId)

            now += 1_000_000L
        }

        // Round 4: Focus -> Long Break -> Focus (resets cycle count)
        val fourthSession = runCurrentPhaseToCompletion(controller, now)
        assertNotNull(fourthSession)
        emittedSessions += fourthSession!!
        assertEquals(4, controller.completedFocusInCycle)
        assertEquals(PomodoroPhase.LONG_BREAK, controller.currentPhase)
        assertEquals(15 * 60, controller.remainingSeconds)
        assertFalse(controller.isRunning)
        assertEquals(PomodoroPhase.FOCUS, controller.lastCompletedPhase)
        assertEquals(7L, controller.completionEventId)

        now += 2_000_000L
        val longBreakResult = runCurrentPhaseToCompletion(controller, now)
        assertNull("Long break must not emit a PomodoroSession", longBreakResult)
        assertEquals(0, controller.completedFocusInCycle)
        assertEquals(PomodoroPhase.FOCUS, controller.currentPhase)
        assertEquals(25 * 60, controller.remainingSeconds)
        assertFalse(controller.isRunning)
        assertEquals(PomodoroPhase.LONG_BREAK, controller.lastCompletedPhase)
        assertEquals(8L, controller.completionEventId)

        assertEquals(4, emittedSessions.size)
        assertTrue(emittedSessions.all { it.durationMinutes == 25 })
    }

    @Test
    fun `sessions are emitted only for focus phase and preserve linked task`() {
        val controller = PomodoroTimerController(
            initialFocusMinutes = 15,
            initialShortBreakMinutes = 5,
        )
        controller.selectTask("task-99")

        val session = runCurrentPhaseToCompletion(controller, 10_000L)
        assertNotNull(session)
        assertEquals("task-99", session!!.taskId)
        assertEquals(15, session.durationMinutes)
        assertEquals(10_000L, session.startedAtMillis)
        assertEquals(10_000L + 15 * 60 * 1000L, session.completedAtMillis)

        val breakSession = runCurrentPhaseToCompletion(controller, 2_000_000L)
        assertNull(breakSession)
        assertEquals(2L, controller.completionEventId)
    }

    @Test
    fun `skipPhase transitions short break, long break, and focus cleanly without completion events`() {
        val controller = PomodoroTimerController(
            initialFocusMinutes = 25,
            initialShortBreakMinutes = 5,
            initialLongBreakMinutes = 15,
            initialCyclesBeforeLongBreak = 2,
        )

        // Complete focus 1 -> enters SHORT_BREAK
        assertNotNull(runCurrentPhaseToCompletion(controller, 1_000L))
        assertEquals(PomodoroPhase.SHORT_BREAK, controller.currentPhase)
        assertEquals(1, controller.completedFocusInCycle)
        assertEquals(1L, controller.completionEventId)

        // Skip SHORT_BREAK -> returns to FOCUS without bumping completionEventId
        controller.skipPhase()
        assertEquals(PomodoroPhase.FOCUS, controller.currentPhase)
        assertEquals(25 * 60, controller.remainingSeconds)
        assertEquals(1, controller.completedFocusInCycle)
        assertEquals(1L, controller.completionEventId)
        assertFalse(controller.isRunning)

        // Skip FOCUS -> enters SHORT_BREAK without recording focus count or completion event
        controller.skipPhase()
        assertEquals(PomodoroPhase.SHORT_BREAK, controller.currentPhase)
        assertEquals(5 * 60, controller.remainingSeconds)
        assertEquals(1, controller.completedFocusInCycle)
        assertEquals(1L, controller.completionEventId)

        // Skip back to FOCUS and complete focus 2 -> enters LONG_BREAK
        controller.skipPhase()
        assertNotNull(runCurrentPhaseToCompletion(controller, 5_000_000L))
        assertEquals(PomodoroPhase.LONG_BREAK, controller.currentPhase)
        assertEquals(2, controller.completedFocusInCycle)
        assertEquals(2L, controller.completionEventId)

        // Skip LONG_BREAK -> returns to FOCUS and resets cycle count to 0
        controller.skipPhase()
        assertEquals(PomodoroPhase.FOCUS, controller.currentPhase)
        assertEquals(25 * 60, controller.remainingSeconds)
        assertEquals(0, controller.completedFocusInCycle)
        assertEquals(2L, controller.completionEventId)
    }

    @Test
    fun `selectPhase, selectDuration, and resetTimer manage phase state properly`() {
        val controller = PomodoroTimerController()

        controller.selectDuration(45)
        assertEquals(45, controller.focusMinutes)
        assertEquals(45 * 60, controller.remainingSeconds)

        controller.toggleStartPause(1_000L)
        controller.selectDuration(15) // ignored while running
        assertEquals(45, controller.focusMinutes)

        controller.selectPhase(PomodoroPhase.SHORT_BREAK)
        assertFalse(controller.isRunning)
        assertEquals(PomodoroPhase.SHORT_BREAK, controller.currentPhase)
        assertEquals(5 * 60, controller.remainingSeconds)

        controller.toggleStartPause(10_000L)
        assertNull(controller.tick(70_000L))
        assertEquals(240, controller.remainingSeconds)

        controller.resetTimer()
        assertFalse(controller.isRunning)
        assertEquals(5 * 60, controller.remainingSeconds)
        assertNull(controller.startedAtMillis)
        assertNull(controller.endAtMillis)
    }
}
