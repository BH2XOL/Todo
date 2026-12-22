package com.bh2xol.todo.feature.countdown

import com.bh2xol.todo.core.model.CountdownItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class CountdownUtilsTest {

    @Test
    fun `computeMetrics distinguishes upcoming, today, and past dates`() {
        val today = LocalDate.of(2026, 6, 20)

        val upcoming = CountdownItem("1", "Trip", today.plusDays(12).toEpochDay(), repeatYearly = false)
        val upMetrics = CountdownUtils.computeMetrics(upcoming, today)
        assertEquals(CountdownKind.UPCOMING, upMetrics.kind)
        assertEquals(12L, upMetrics.absoluteDays)
        assertEquals(today.plusDays(12), upMetrics.effectiveTargetDate)

        val onToday = CountdownItem("2", "Launch", today.toEpochDay(), repeatYearly = false)
        val todayMetrics = CountdownUtils.computeMetrics(onToday, today)
        assertEquals(CountdownKind.TODAY, todayMetrics.kind)
        assertEquals(0L, todayMetrics.absoluteDays)

        val past = CountdownItem("3", "Joined", today.minusDays(45).toEpochDay(), repeatYearly = false)
        val pastMetrics = CountdownUtils.computeMetrics(past, today)
        assertEquals(CountdownKind.PAST, pastMetrics.kind)
        assertEquals(45L, pastMetrics.absoluteDays)
        assertEquals(today.minusDays(45), pastMetrics.effectiveTargetDate)
    }

    @Test
    fun `repeatYearly rolls past anniversaries forward to next occurrence`() {
        val today = LocalDate.of(2026, 6, 20)

        // Earlier in year -> rolls to next year
        val passedThisYear = CountdownItem(
            id = "b1",
            title = "Birthday",
            targetDateEpochDay = LocalDate.of(1998, 3, 10).toEpochDay(),
            repeatYearly = true,
        )
        val nextYearMetrics = CountdownUtils.computeMetrics(passedThisYear, today)
        assertEquals(CountdownKind.UPCOMING, nextYearMetrics.kind)
        assertEquals(LocalDate.of(2027, 3, 10), nextYearMetrics.effectiveTargetDate)

        // Same month/day as today -> TODAY
        val anniversaryToday = CountdownItem(
            id = "b2",
            title = "Anniversary",
            targetDateEpochDay = LocalDate.of(2020, 6, 20).toEpochDay(),
            repeatYearly = true,
        )
        val sameDayMetrics = CountdownUtils.computeMetrics(anniversaryToday, today)
        assertEquals(CountdownKind.TODAY, sameDayMetrics.kind)
        assertEquals(0L, sameDayMetrics.absoluteDays)

        // Leap-day Feb 29 handled safely on non-leap year
        val leapBirthday = CountdownItem(
            id = "b3",
            title = "Leap",
            targetDateEpochDay = LocalDate.of(2024, 2, 29).toEpochDay(),
            repeatYearly = true,
        )
        val leapMetrics = CountdownUtils.computeMetrics(leapBirthday, today)
        assertEquals(CountdownKind.UPCOMING, leapMetrics.kind)
        assertEquals(LocalDate.of(2027, 2, 28), leapMetrics.effectiveTargetDate)
    }

    @Test
    fun `formatRelativeDays, splitDayTemplate, and display date formatting work in zh and en`() {
        val today = LocalDate.of(2026, 6, 20)
        val up = CountdownMetrics(CountdownKind.UPCOMING, 7, today.plusDays(7))
        val past = CountdownMetrics(CountdownKind.PAST, 14, today.minusDays(14))
        val now = CountdownMetrics(CountdownKind.TODAY, 0, today)

        assertEquals("还有 7 天", CountdownUtils.formatRelativeDays(up))
        assertEquals("已过去 14 天", CountdownUtils.formatRelativeDays(past))
        assertEquals("就是今天", CountdownUtils.formatRelativeDays(now))

        assertEquals("7 days left", CountdownUtils.formatRelativeDays(up, "%d days left", "%d days ago", "Today"))
        assertEquals("14 days ago", CountdownUtils.formatRelativeDays(past, "%d days left", "%d days ago", "Today"))
        assertEquals("Today", CountdownUtils.formatRelativeDays(now, "%d days left", "%d days ago", "Today"))

        assertEquals("还有" to "天", CountdownUtils.splitDayTemplate("还有 %d 天"))
        assertEquals("" to "days left", CountdownUtils.splitDayTemplate("%d days left"))

        assertEquals("2026年6月20日", CountdownUtils.formatDisplayDate(today, Locale.SIMPLIFIED_CHINESE))
        assertEquals("2026-06-20", CountdownUtils.formatDisplayDate(today, Locale.US))
    }

    @Test
    fun `UTC picker millis round-trips LocalDate without timezone shift`() {
        val date = LocalDate.of(2026, 10, 1)
        val millis = CountdownUtils.localDateToPickerMillis(date)
        assertEquals(date, CountdownUtils.pickerMillisToLocalDate(millis))
    }
}
