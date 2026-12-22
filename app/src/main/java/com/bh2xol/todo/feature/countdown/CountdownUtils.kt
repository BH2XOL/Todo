package com.bh2xol.todo.feature.countdown

import com.bh2xol.todo.core.model.CountdownItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class CountdownKind {
    UPCOMING,
    TODAY,
    PAST,
}

data class CountdownMetrics(
    val kind: CountdownKind,
    val absoluteDays: Long,
    val effectiveTargetDate: LocalDate,
)

object CountdownUtils {

    fun resolveEffectiveTargetDate(
        targetDateEpochDay: Long,
        repeatYearly: Boolean,
        today: LocalDate,
    ): LocalDate {
        val rawTarget = LocalDate.ofEpochDay(targetDateEpochDay)
        if (!repeatYearly) return rawTarget
        var next = rawTarget.withYear(today.year)
        if (next.isBefore(today)) {
            next = next.plusYears(1)
        }
        return next
    }

    fun computeMetrics(
        item: CountdownItem,
        today: LocalDate,
    ): CountdownMetrics {
        val effective = resolveEffectiveTargetDate(
            targetDateEpochDay = item.targetDateEpochDay,
            repeatYearly = item.repeatYearly,
            today = today,
        )
        val diff = ChronoUnit.DAYS.between(today, effective)
        val kind = when {
            diff > 0L -> CountdownKind.UPCOMING
            diff < 0L -> CountdownKind.PAST
            else -> CountdownKind.TODAY
        }
        return CountdownMetrics(
            kind = kind,
            absoluteDays = kotlin.math.abs(diff),
            effectiveTargetDate = effective,
        )
    }

    fun formatRelativeDays(
        metrics: CountdownMetrics,
        daysLeftTemplate: String = "还有 %d 天",
        daysAgoTemplate: String = "已过去 %d 天",
        todayLabel: String = "就是今天",
    ): String = when (metrics.kind) {
        CountdownKind.UPCOMING -> String.format(daysLeftTemplate, metrics.absoluteDays)
        CountdownKind.PAST -> String.format(daysAgoTemplate, metrics.absoluteDays)
        CountdownKind.TODAY -> todayLabel
    }

    /**
     * Splits a `%d` format template (e.g. `"还有 %d 天"` or `"%d days left"`) into
     * `(prefix, suffix)` around the number placeholder so the hero number can be styled independently.
     */
    fun splitDayTemplate(template: String): Pair<String, String> {
        val idx = template.indexOf("%d")
        if (idx < 0) return "" to template.trim()
        val prefix = template.substring(0, idx).trim()
        val suffix = template.substring(idx + 2).trim()
        return prefix to suffix
    }

    fun formatDisplayDate(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): String = if (locale.language.equals("zh", ignoreCase = true)) {
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    } else {
        date.toString()
    }

    /**
     * Material 3 DatePicker interprets `selectedDateMillis` in UTC midnight.
     */
    fun localDateToPickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun pickerMillisToLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
}
