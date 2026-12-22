package com.bh2xol.todo.feature.pomodoro

import com.bh2xol.todo.core.model.PomodoroSession
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class PomodoroStatsTest {

    private val zone = ZoneId.of("UTC")

    private fun epoch(y: Int, m: Int, d: Int, hh: Int): Long =
        LocalDateTime.of(y, m, d, hh, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `yearly heatmap and trend bars aggregate correctly`() {
        val s1 = PomodoroSession("1", "t1", 25, epoch(2026, 6, 10, 9), epoch(2026, 6, 10, 9))
        val s2 = PomodoroSession("2", "t1", 50, epoch(2026, 6, 10, 14), epoch(2026, 6, 10, 14))
        val s3 = PomodoroSession("3", null, 30, epoch(2026, 6, 12, 10), epoch(2026, 6, 12, 10))
        val sessions = listOf(s1, s2, s3)

        val heatmap = PomodoroStats.yearlyHeatmap(2026, sessions, zone)
        assertEquals(75, heatmap[LocalDate.of(2026, 6, 10)])
        assertEquals(30, heatmap[LocalDate.of(2026, 6, 12)])

        val yearBars = PomodoroStats.trendBars(TrendGranularity.YEAR, sessions, LocalDate.of(2026, 6, 12), zone)
        assertEquals(12, yearBars.size)
        assertEquals(105, yearBars[5].minutes) // June is index 5

        val weekBars = PomodoroStats.trendBars(TrendGranularity.WEEK, sessions, LocalDate.of(2026, 6, 12), zone)
        assertEquals(7, weekBars.size)
        assertEquals(75, weekBars[4].minutes)
        assertEquals(30, weekBars[6].minutes)
    }
}
