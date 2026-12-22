package com.bh2xol.todo.feature.pomodoro

import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.TodoItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TrendGranularity {
    WEEK,
    MONTH,
    YEAR,
}

data class TrendBarPoint(
    val label: String,
    val minutes: Int,
)

data class TaskFocusSummary(
    val taskId: String?,
    val title: String,
    val totalMinutes: Int,
    val sessionCount: Int,
)

object PomodoroStats {

    fun totalMinutes(sessions: List<PomodoroSession>): Int =
        sessions.sumOf { it.durationMinutes }

    fun summarizeByTask(
        sessions: List<PomodoroSession>,
        allItems: List<TodoItem>,
    ): List<TaskFocusSummary> {
        val titles = allItems.associate { it.id to it.title }
        return sessions.groupBy { it.taskId }
            .map { (taskId, list) ->
                TaskFocusSummary(
                    taskId = taskId,
                    title = if (taskId == null) "自由专注（未关联任务）" else (titles[taskId] ?: "已删除任务"),
                    totalMinutes = list.sumOf { it.durationMinutes },
                    sessionCount = list.size,
                )
            }
            .sortedByDescending { it.totalMinutes }
    }

    /** Annual heatmap map: LocalDate -> total focused minutes in [year]. */
    fun yearlyHeatmap(
        year: Int,
        sessions: List<PomodoroSession>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<LocalDate, Int> {
        val out = linkedMapOf<LocalDate, Int>()
        sessions.forEach { s ->
            val d = Instant.ofEpochMilli(s.completedAtMillis).atZone(zone).toLocalDate()
            if (d.year == year) {
                out[d] = (out[d] ?: 0) + s.durationMinutes
            }
        }
        return out
    }

    fun trendBars(
        granularity: TrendGranularity,
        sessions: List<PomodoroSession>,
        anchorDate: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<TrendBarPoint> {
        val byDate = sessions.groupBy {
            Instant.ofEpochMilli(it.completedAtMillis).atZone(zone).toLocalDate()
        }.mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

        return when (granularity) {
            TrendGranularity.WEEK -> {
                (6 downTo 0).map { offset ->
                    val d = anchorDate.minusDays(offset.toLong())
                    TrendBarPoint("${d.monthValue}/${d.dayOfMonth}", byDate[d] ?: 0)
                }
            }
            TrendGranularity.MONTH -> {
                val days = anchorDate.lengthOfMonth()
                (1..days).map { day ->
                    val d = anchorDate.withDayOfMonth(day)
                    TrendBarPoint(day.toString(), byDate[d] ?: 0)
                }
            }
            TrendGranularity.YEAR -> {
                (1..12).map { month ->
                    val sum = byDate.entries
                        .filter { it.key.year == anchorDate.year && it.key.monthValue == month }
                        .sumOf { it.value }
                    TrendBarPoint("${month}月", sum)
                }
            }
        }
    }
}
