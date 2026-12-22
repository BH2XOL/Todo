package com.bh2xol.todo.feature.habit

import com.bh2xol.todo.core.model.HabitItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class HabitStatsTest {

    private val zone = ZoneId.of("UTC")

    private fun millisOf(date: LocalDate): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun `buildMonthGrid aligns Monday and Sunday week starts accurately`() {
        // 2026-12-01 is a Tuesday
        val dec2026 = YearMonth.of(2026, 12)
        val mondayGrid = HabitStats.buildMonthGrid(dec2026, DayOfWeek.MONDAY)
        assertEquals(32, mondayGrid.size) // 1 leading null (Mon) + 31 days
        assertNull(mondayGrid[0])
        assertEquals(LocalDate.of(2026, 12, 1), mondayGrid[1])
        assertEquals(LocalDate.of(2026, 12, 31), mondayGrid.last())

        val sundayGrid = HabitStats.buildMonthGrid(dec2026, DayOfWeek.SUNDAY)
        assertEquals(33, sundayGrid.size) // 2 leading nulls (Sun, Mon) + 31 days
        assertNull(sundayGrid[0])
        assertNull(sundayGrid[1])
        assertEquals(LocalDate.of(2026, 12, 1), sundayGrid[2])

        // 2026-06-01 is a Monday -> 0 leading nulls for Monday start
        val june2026 = YearMonth.of(2026, 6)
        val juneGrid = HabitStats.buildMonthGrid(june2026, DayOfWeek.MONDAY)
        assertEquals(30, juneGrid.size)
        assertEquals(LocalDate.of(2026, 6, 1), juneGrid.first())
    }

    @Test
    fun `computeCompletionRate clamps to creation date and window`() {
        val today = LocalDate.of(2026, 6, 20)
        val created10DaysAgo = HabitItem(
            id = "h1",
            name = "Read",
            targetPerWeek = 7,
            createdAtMillis = millisOf(today.minusDays(9)),
        )
        val done5 = (0L..4L).map { today.minusDays(it * 2).toEpochDay() }.toSet()
        val rate5 = HabitStats.computeCompletionRate(created10DaysAgo, done5, today, windowDays = 30, zone = zone)
        assertEquals(0.5f, rate5, 0.001f)

        // Old habit (> 30 days) only counts trailing 30-day window
        val oldHabit = HabitItem(
            id = "h2",
            name = "Run",
            targetPerWeek = 7,
            createdAtMillis = millisOf(today.minusDays(120)),
        )
        val oldAndRecentDone = setOf(
            today.minusDays(45).toEpochDay(), // outside 30-day window
            today.minusDays(2).toEpochDay(),
            today.minusDays(1).toEpochDay(),
            today.toEpochDay(),
        )
        val rateOld = HabitStats.computeCompletionRate(oldHabit, oldAndRecentDone, today, windowDays = 30, zone = zone)
        assertEquals(3f / 30f, rateOld, 0.001f)

        // Backfilling before creation date does not exceed 1.0f
        val newHabit = HabitItem(
            id = "h3",
            name = "Stretch",
            targetPerWeek = 7,
            createdAtMillis = millisOf(today),
        )
        val backfilled = setOf(
            today.minusDays(4).toEpochDay(),
            today.minusDays(2).toEpochDay(),
            today.toEpochDay(),
        )
        val rateBackfilled = HabitStats.computeCompletionRate(newHabit, backfilled, today, windowDays = 30, zone = zone)
        assertEquals(3f / 5f, rateBackfilled, 0.001f)
    }

    @Test
    fun `computeLoopScore grows with check-ins, decays on misses, and respects target frequency`() {
        val today = LocalDate.of(2026, 6, 20)
        val dailyHabit = HabitItem(id = "d", name = "Daily", targetPerWeek = 7, createdAtMillis = millisOf(today.minusDays(90)))
        val threePerWeekHabit = HabitItem(id = "w3", name = "Gym", targetPerWeek = 3, createdAtMillis = millisOf(today.minusDays(90)))

        assertEquals(0f, HabitStats.computeLoopScore(dailyHabit, emptySet(), today), 0.0001f)

        val full90Days = (0L until 90L).map { today.minusDays(it).toEpochDay() }.toSet()
        val fullScore = HabitStats.computeLoopScore(dailyHabit, full90Days, today)
        assertTrue("Expected near-1.0 score after 90-day streak, got $fullScore", fullScore > 0.95f && fullScore <= 1f)

        // Missing today decays smoothly rather than resetting to zero
        val missedToday = full90Days - today.toEpochDay()
        val decayed1Day = HabitStats.computeLoopScore(dailyHabit, missedToday, today)
        assertTrue("Expected gradual 1-day decay: $decayed1Day < $fullScore", decayed1Day < fullScore)
        assertTrue("Expected score still high after single miss: $decayed1Day", decayed1Day > 0.85f)

        // 3x/week pattern yields higher score for targetPerWeek=3 than targetPerWeek=7
        val threeTimesPerWeekDays = (0L until 90L)
            .filter { it % 7L in setOf(0L, 2L, 4L) }
            .map { today.minusDays(it).toEpochDay() }
            .toSet()
        val scoreTarget3 = HabitStats.computeLoopScore(threePerWeekHabit, threeTimesPerWeekDays, today)
        val scoreTarget7 = HabitStats.computeLoopScore(dailyHabit, threeTimesPerWeekDays, today)
        assertTrue(
            "Expected targetPerWeek=3 score ($scoreTarget3) > targetPerWeek=7 score ($scoreTarget7)",
            scoreTarget3 > scoreTarget7 + 0.3f,
        )
        assertTrue("Expected targetPerWeek=3 meeting goal to be > 0.8, got $scoreTarget3", scoreTarget3 > 0.8f)
    }

    @Test
    fun `computeStreak handles today checked, yesterday only, and gaps`() {
        val today = LocalDate.of(2026, 6, 20)
        val t = today.toEpochDay()

        assertEquals(0, HabitStats.computeStreak(today, emptySet()))
        assertEquals(3, HabitStats.computeStreak(today, setOf(t, t - 1, t - 2, t - 4)))
        // Yesterday checked but today not yet checked preserves streak
        assertEquals(2, HabitStats.computeStreak(today, setOf(t - 1, t - 2, t - 5)))
        // Gap yesterday breaks streak even if older days exist
        assertEquals(0, HabitStats.computeStreak(today, setOf(t - 2, t - 3)))
    }
}
