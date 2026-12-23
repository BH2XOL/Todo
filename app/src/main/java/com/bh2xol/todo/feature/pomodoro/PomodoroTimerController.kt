package com.bh2xol.todo.feature.pomodoro

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bh2xol.todo.core.model.PomodoroSession
import java.util.UUID

enum class PomodoroPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK,
}

data class PomodoroCompletionEvent(
    val id: Long,
    val completedPhase: PomodoroPhase,
    val nextPhase: PomodoroPhase,
    val completedAtMillis: Long,
)

/**
 * App-scoped Pomodoro timer state holder using absolute wall-clock targets (`endAtMillis`)
 * so switching tabs or pausing in background/Doze never resets or drifts the countdown.
 * Supports Goodtime-style Focus -> Short Break -> Long Break cycles in pure Kotlin.
 */
class PomodoroTimerController(
    initialFocusMinutes: Int = 25,
    initialShortBreakMinutes: Int = 5,
    initialLongBreakMinutes: Int = 15,
    initialCyclesBeforeLongBreak: Int = 4,
) {

    var focusMinutes by mutableIntStateOf(initialFocusMinutes.coerceAtLeast(1))
        private set

    var shortBreakMinutes by mutableIntStateOf(initialShortBreakMinutes.coerceAtLeast(1))
        private set

    var longBreakMinutes by mutableIntStateOf(initialLongBreakMinutes.coerceAtLeast(1))
        private set

    var cyclesBeforeLongBreak by mutableIntStateOf(initialCyclesBeforeLongBreak.coerceAtLeast(1))
        private set

    var currentPhase by mutableStateOf(PomodoroPhase.FOCUS)
        private set

    var completedFocusInCycle by mutableIntStateOf(0)
        private set

    var remainingSeconds by mutableIntStateOf(focusMinutes * 60)
        private set

    var isRunning by mutableStateOf(false)
        private set

    var linkedTaskId by mutableStateOf<String?>(null)
        private set

    var startedAtMillis by mutableStateOf<Long?>(null)
        private set

    var endAtMillis by mutableStateOf<Long?>(null)
        private set

    var completionEventId by mutableLongStateOf(0L)
        private set

    var lastCompletedPhase by mutableStateOf<PomodoroPhase?>(null)
        private set

    var lastCompletedEvent by mutableStateOf<PomodoroCompletionEvent?>(null)
        private set

    fun phaseDurationMinutes(phase: PomodoroPhase = currentPhase): Int = when (phase) {
        PomodoroPhase.FOCUS -> focusMinutes
        PomodoroPhase.SHORT_BREAK -> shortBreakMinutes
        PomodoroPhase.LONG_BREAK -> longBreakMinutes
    }

    fun phaseDurationSeconds(phase: PomodoroPhase = currentPhase): Int =
        phaseDurationMinutes(phase) * 60

    fun selectDuration(minutes: Int) {
        if (isRunning || minutes <= 0) return
        focusMinutes = minutes
        if (currentPhase == PomodoroPhase.FOCUS) {
            remainingSeconds = minutes * 60
            startedAtMillis = null
            endAtMillis = null
        }
    }

    fun updateDurations(
        focus: Int,
        shortBreak: Int,
        longBreak: Int,
        cycles: Int = cyclesBeforeLongBreak,
    ) {
        focusMinutes = focus.coerceIn(1, 180)
        shortBreakMinutes = shortBreak.coerceIn(1, 60)
        longBreakMinutes = longBreak.coerceIn(1, 90)
        cyclesBeforeLongBreak = cycles.coerceIn(1, 10)
        if (!isRunning) {
            remainingSeconds = phaseDurationSeconds(currentPhase)
            startedAtMillis = null
            endAtMillis = null
        }
    }

    fun selectTask(taskId: String?) {
        linkedTaskId = taskId
    }

    fun selectPhase(phase: PomodoroPhase) {
        if (phase == PomodoroPhase.FOCUS && completedFocusInCycle >= cyclesBeforeLongBreak) {
            completedFocusInCycle = 0
        }
        isRunning = false
        startedAtMillis = null
        endAtMillis = null
        currentPhase = phase
        remainingSeconds = phaseDurationSeconds(phase)
    }

    fun skipPhase() {
        isRunning = false
        startedAtMillis = null
        endAtMillis = null
        when (currentPhase) {
            PomodoroPhase.FOCUS -> {
                currentPhase = PomodoroPhase.SHORT_BREAK
                remainingSeconds = phaseDurationSeconds(PomodoroPhase.SHORT_BREAK)
            }
            PomodoroPhase.SHORT_BREAK -> {
                currentPhase = PomodoroPhase.FOCUS
                remainingSeconds = phaseDurationSeconds(PomodoroPhase.FOCUS)
            }
            PomodoroPhase.LONG_BREAK -> {
                completedFocusInCycle = 0
                currentPhase = PomodoroPhase.FOCUS
                remainingSeconds = phaseDurationSeconds(PomodoroPhase.FOCUS)
            }
        }
    }

    fun toggleStartPause(nowMillis: Long = System.currentTimeMillis()) {
        if (isRunning) {
            val targetEnd = endAtMillis
            if (targetEnd != null) {
                remainingSeconds = ((targetEnd - nowMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
            }
            endAtMillis = null
            isRunning = false
        } else {
            if (remainingSeconds <= 0) {
                remainingSeconds = phaseDurationSeconds()
            }
            if (startedAtMillis == null) {
                startedAtMillis = nowMillis
            }
            endAtMillis = nowMillis + remainingSeconds * 1000L
            isRunning = true
        }
    }

    fun reset() {
        isRunning = false
        startedAtMillis = null
        endAtMillis = null
        remainingSeconds = phaseDurationSeconds()
    }

    fun resetTimer() {
        reset()
    }

    fun tick(nowMillis: Long = System.currentTimeMillis()): PomodoroSession? {
        if (!isRunning) return null
        val targetEnd = endAtMillis ?: return null
        val nextRemaining = ((targetEnd - nowMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
        remainingSeconds = nextRemaining
        if (nextRemaining == 0) {
            val finishedPhase = currentPhase
            isRunning = false
            endAtMillis = null
            return if (finishedPhase == PomodoroPhase.FOCUS) {
                val started = startedAtMillis ?: (nowMillis - focusMinutes * 60_000L)
                startedAtMillis = null
                val completed = PomodoroSession(
                    id = UUID.randomUUID().toString(),
                    taskId = linkedTaskId,
                    durationMinutes = focusMinutes,
                    startedAtMillis = started,
                    completedAtMillis = nowMillis,
                )
                val nextCount = (completedFocusInCycle + 1).coerceAtMost(cyclesBeforeLongBreak)
                completedFocusInCycle = nextCount
                val nextPhase = if (nextCount >= cyclesBeforeLongBreak) {
                    PomodoroPhase.LONG_BREAK
                } else {
                    PomodoroPhase.SHORT_BREAK
                }
                currentPhase = nextPhase
                remainingSeconds = phaseDurationSeconds(nextPhase)
                recordCompletionEvent(
                    completedPhase = PomodoroPhase.FOCUS,
                    nextPhase = nextPhase,
                    completedAtMillis = nowMillis,
                )
                completed
            } else {
                startedAtMillis = null
                if (finishedPhase == PomodoroPhase.LONG_BREAK) {
                    completedFocusInCycle = 0
                }
                val nextPhase = PomodoroPhase.FOCUS
                currentPhase = nextPhase
                remainingSeconds = phaseDurationSeconds(nextPhase)
                recordCompletionEvent(
                    completedPhase = finishedPhase,
                    nextPhase = nextPhase,
                    completedAtMillis = nowMillis,
                )
                null
            }
        }
        return null
    }

    private fun recordCompletionEvent(
        completedPhase: PomodoroPhase,
        nextPhase: PomodoroPhase,
        completedAtMillis: Long,
    ) {
        val nextId = completionEventId + 1L
        completionEventId = nextId
        lastCompletedPhase = completedPhase
        lastCompletedEvent = PomodoroCompletionEvent(
            id = nextId,
            completedPhase = completedPhase,
            nextPhase = nextPhase,
            completedAtMillis = completedAtMillis,
        )
    }
}
