package com.bh2xol.todo.feature.pomodoro

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bh2xol.todo.core.model.PomodoroSession
import java.util.UUID

/**
 * App-scoped Pomodoro timer state holder using absolute wall-clock targets (`endAtMillis`)
 * so switching tabs or pausing in background/Doze never resets or drifts the countdown.
 */
class PomodoroTimerController(initialFocusMinutes: Int = 25) {

    var focusMinutes by mutableIntStateOf(initialFocusMinutes.coerceAtLeast(1))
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

    fun selectDuration(minutes: Int) {
        if (isRunning || minutes <= 0) return
        focusMinutes = minutes
        remainingSeconds = minutes * 60
        startedAtMillis = null
        endAtMillis = null
    }

    fun selectTask(taskId: String?) {
        linkedTaskId = taskId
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
                remainingSeconds = focusMinutes * 60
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
        remainingSeconds = focusMinutes * 60
    }

    fun tick(nowMillis: Long = System.currentTimeMillis()): PomodoroSession? {
        if (!isRunning) return null
        val targetEnd = endAtMillis ?: return null
        val nextRemaining = ((targetEnd - nowMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
        remainingSeconds = nextRemaining
        if (nextRemaining == 0) {
            val started = startedAtMillis ?: (nowMillis - focusMinutes * 60_000L)
            val completed = PomodoroSession(
                id = UUID.randomUUID().toString(),
                taskId = linkedTaskId,
                durationMinutes = focusMinutes,
                startedAtMillis = started,
                completedAtMillis = nowMillis,
            )
            isRunning = false
            startedAtMillis = null
            endAtMillis = null
            remainingSeconds = focusMinutes * 60
            return completed
        }
        return null
    }
}
