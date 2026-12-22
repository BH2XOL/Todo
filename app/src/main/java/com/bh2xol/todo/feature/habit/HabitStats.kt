package com.bh2xol.todo.feature.habit

import com.bh2xol.todo.core.model.HabitItem
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.sqrt

object HabitStats {

    /**
     * Returns calendar cells (leading nulls + days of [yearMonth]) aligned to [weekStartDay].
     */
    fun buildMonthGrid(
        yearMonth: YearMonth,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    ): List<LocalDate?> {
        val firstDay = yearMonth.atDay(1)
        val leadingNulls = Math.floorMod(firstDay.dayOfWeek.value - weekStartDay.value, 7)
        val cells = ArrayList<LocalDate?>(leadingNulls + yearMonth.lengthOfMonth())
        repeat(leadingNulls) { cells.add(null) }
        for (day in 1..yearMonth.lengthOfMonth()) {
            cells.add(yearMonth.atDay(day))
        }
        return cells
    }

    /**
     * Returns the 7 weekdays ordered starting from [weekStartDay].
     */
    fun orderedWeekdays(weekStartDay: DayOfWeek = DayOfWeek.MONDAY): List<DayOfWeek> =
        (0..6).map { offset -> weekStartDay.plus(offset.toLong()) }

    /**
     * Computes completion rate in `0f..1f` within the trailing [windowDays] up to [today],
     * clamping cleanly against the habit's creation date (while respecting earlier backfilled logs).
     */
    fun computeCompletionRate(
        habit: HabitItem,
        completedDays: Set<Long>,
        today: LocalDate,
        windowDays: Int = 30,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Float {
        if (windowDays <= 0) return 0f
        val todayEpoch = today.toEpochDay()
        val windowStart = today.minusDays((windowDays - 1).toLong())
        val windowStartEpoch = windowStart.toEpochDay()
        val createdDate = Instant.ofEpochMilli(habit.createdAtMillis).atZone(zone).toLocalDate()
        val baseStart = when {
            createdDate.isAfter(today) -> windowStart
            createdDate.isAfter(windowStart) -> createdDate
            else -> windowStart
        }
        val earliestDoneInWindow = completedDays
            .asSequence()
            .filter { it in windowStartEpoch..todayEpoch }
            .minOrNull()
        val effectiveStartEpoch = if (earliestDoneInWindow != null && earliestDoneInWindow < baseStart.toEpochDay()) {
            earliestDoneInWindow
        } else {
            baseStart.toEpochDay()
        }
        val activeDays = (todayEpoch - effectiveStartEpoch + 1L).coerceAtLeast(1L)
        val doneCount = completedDays.count { it in effectiveStartEpoch..todayEpoch }
        return (doneCount.toFloat() / activeDays.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Computes a Loop Habit Tracker-style exponential moving score (`0f..1f`)
     * weighted by target frequency (`targetPerWeek / 7.0`).
     * Score increases smoothly on check-ins and decays gradually on missed days.
     */
    fun computeLoopScore(
        habit: HabitItem,
        completedDays: Set<Long>,
        today: LocalDate,
        lookbackDays: Int = 90,
    ): Float {
        if (lookbackDays <= 0 || completedDays.isEmpty()) return 0f
        val frequency = habit.targetPerWeek.coerceIn(1, 7) / 7.0
        val multiplier = 0.5.pow(sqrt(frequency) / 13.0)
        val todayEpoch = today.toEpochDay()
        val startEpoch = todayEpoch - (lookbackDays - 1).toLong()

        var score = 0.0
        for (epochDay in startEpoch..todayEpoch) {
            score = if (epochDay in completedDays) {
                (score * multiplier + (1.0 - multiplier) / frequency).coerceAtMost(1.0)
            } else {
                score * multiplier
            }
        }
        return score.toFloat().coerceIn(0f, 1f)
    }

    /**
     * Computes current consecutive-day streak ending at [todayEpochDay] or yesterday
     * (so an unchecked "today" does not prematurely break yesterday's active streak).
     */
    fun computeStreak(todayEpochDay: Long, doneDays: Set<Long>): Int {
        var cursor = if (todayEpochDay in doneDays) todayEpochDay else todayEpochDay - 1L
        var streak = 0
        while (cursor in doneDays) {
            streak++
            cursor--
        }
        return streak
    }

    fun computeStreak(today: LocalDate, doneDays: Set<Long>): Int =
        computeStreak(today.toEpochDay(), doneDays)
}
