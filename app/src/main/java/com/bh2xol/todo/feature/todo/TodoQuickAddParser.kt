package com.bh2xol.todo.feature.todo

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class ParsedQuickAdd(
    val title: String,
    val startAtMillis: Long?,
    val endAtMillis: Long?,
    val tags: List<String>,
    val hasTime: Boolean = false,
)

/**
 * Pure-Kotlin natural date/time and `#tag` parser for quick task capture.
 *
 * Conventions aligned with [DateSettingDialog] and [CalendarProjection]:
 * - Date-only tasks: `startAtMillis = date 00:00`, `endAtMillis = date 23:59`
 * - Timed tasks: `startAtMillis = date HH:mm`, `endAtMillis = null`
 */
object TodoQuickAddParser {

    private val TAG_REGEX = Regex("#([^\\s#]+)")
    private val ISO_DATE_REGEX = Regex("(?<!\\d)(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})(?!\\d)")
    private val CN_FULL_DATE_REGEX = Regex("(\\d{4})\\s*年\\s*(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*[日号]")
    private val CN_MONTH_DAY_REGEX = Regex("(?<!\\d)(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*[日号]")
    private val SLASH_MONTH_DAY_REGEX = Regex("(?<![\\d/])(\\d{1,2})/(\\d{1,2})(?![\\d/])")
    private val CN_REL_DATE_REGEX = Regex("(大后天|后天|明天|今天|今晚)")
    private val CN_WEEKDAY_REGEX = Regex("(下周|下星期|本周|这周|周|星期)([一二三四五六日天])")
    private val EN_REL_DATE_REGEX = Regex("\\b(today|tomorrow)\\b", RegexOption.IGNORE_CASE)

    private val COLON_TIME_REGEX = Regex(
        "(早上|清晨|上午|中午|下午|傍晚|晚上|夜间|凌晨)?\\s*(?<!\\d)([01]?\\d|2[0-3])[:：]([0-5]\\d)(?!\\d)\\s*(am|pm)?",
        RegexOption.IGNORE_CASE,
    )
    private val EN_AMPM_TIME_REGEX = Regex("\\b(1[0-2]|0?[1-9])\\s*(am|pm)\\b", RegexOption.IGNORE_CASE)
    private val CN_HOUR_TIME_REGEX = Regex(
        "(早上|清晨|上午|中午|下午|傍晚|晚上|夜间|凌晨)?\\s*(\\d{1,2}|[零〇一二两三四五六七八九十]{1,3})\\s*[点时](半|一刻|三刻|(?:\\d{1,2}|[零〇一二三四五六七八九十]{1,3})分|[0-5]\\d(?=$|[\\s,，。]))?",
    )

    fun parse(
        input: String,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ParsedQuickAdd {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ParsedQuickAdd(
                title = "",
                startAtMillis = null,
                endAtMillis = null,
                tags = emptyList(),
                hasTime = false,
            )
        }

        val tags = mutableListOf<String>()
        val tagSeen = HashSet<String>()
        var working = TAG_REGEX.replace(trimmed) { match ->
            val tag = match.groupValues[1].trim()
            if (tag.isNotEmpty() && tagSeen.add(tag)) {
                tags.add(tag)
            }
            " "
        }

        val today = now.toLocalDate()
        val dateExtraction = extractDate(working, today)
        working = dateExtraction.remainingText
        val parsedDate = dateExtraction.date
        val impliedEvening = dateExtraction.impliedEvening

        val timeExtraction = extractTime(working, impliedEvening)
        working = timeExtraction.remainingText
        val parsedTime = timeExtraction.time

        val startAtMillis: Long?
        val endAtMillis: Long?
        val hasTime: Boolean

        when {
            parsedDate == null && parsedTime == null -> {
                startAtMillis = null
                endAtMillis = null
                hasTime = false
            }
            parsedDate != null && parsedTime == null -> {
                startAtMillis = parsedDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                endAtMillis = parsedDate.atTime(23, 59).atZone(zoneId).toInstant().toEpochMilli()
                hasTime = false
            }
            else -> {
                val effectiveDate = parsedDate ?: today
                val effectiveTime = parsedTime!!
                startAtMillis = effectiveDate.atTime(effectiveTime).atZone(zoneId).toInstant().toEpochMilli()
                endAtMillis = null
                hasTime = true
            }
        }

        val cleanedTitle = working.replace(Regex("\\s+"), " ").trim()
        val finalTitle = cleanedTitle.ifBlank { trimmed }

        return ParsedQuickAdd(
            title = finalTitle,
            startAtMillis = startAtMillis,
            endAtMillis = endAtMillis,
            tags = tags,
            hasTime = hasTime,
        )
    }

    private data class DateExtraction(
        val date: LocalDate?,
        val remainingText: String,
        val impliedEvening: Boolean = false,
    )

    private data class TimeExtraction(
        val time: LocalTime?,
        val remainingText: String,
    )

    private fun extractDate(text: String, today: LocalDate): DateExtraction {
        ISO_DATE_REGEX.find(text)?.let { match ->
            val y = match.groupValues[1].toIntOrNull()
            val m = match.groupValues[2].toIntOrNull()
            val d = match.groupValues[3].toIntOrNull()
            val date = if (y != null && m != null && d != null && y in 1970..2100) {
                runCatching { LocalDate.of(y, m, d) }.getOrNull()
            } else {
                null
            }
            if (date != null) {
                return DateExtraction(date, removeRange(text, match.range))
            }
        }

        CN_FULL_DATE_REGEX.find(text)?.let { match ->
            val y = match.groupValues[1].toIntOrNull()
            val m = match.groupValues[2].toIntOrNull()
            val d = match.groupValues[3].toIntOrNull()
            val date = if (y != null && m != null && d != null && y in 1970..2100) {
                runCatching { LocalDate.of(y, m, d) }.getOrNull()
            } else {
                null
            }
            if (date != null) {
                return DateExtraction(date, removeRange(text, match.range))
            }
        }

        CN_MONTH_DAY_REGEX.find(text)?.let { match ->
            val m = match.groupValues[1].toIntOrNull()
            val d = match.groupValues[2].toIntOrNull()
            val date = if (m != null && d != null) resolveMonthDay(m, d, today) else null
            if (date != null) {
                return DateExtraction(date, removeRange(text, match.range))
            }
        }

        SLASH_MONTH_DAY_REGEX.find(text)?.let { match ->
            val m = match.groupValues[1].toIntOrNull()
            val d = match.groupValues[2].toIntOrNull()
            val date = if (m != null && d != null) resolveMonthDay(m, d, today) else null
            if (date != null) {
                return DateExtraction(date, removeRange(text, match.range))
            }
        }

        CN_REL_DATE_REGEX.find(text)?.let { match ->
            val token = match.groupValues[1]
            val date = when (token) {
                "今天", "今晚" -> today
                "明天" -> today.plusDays(1)
                "后天" -> today.plusDays(2)
                "大后天" -> today.plusDays(3)
                else -> null
            }
            if (date != null) {
                return DateExtraction(
                    date = date,
                    remainingText = removeRange(text, match.range),
                    impliedEvening = token == "今晚",
                )
            }
        }

        CN_WEEKDAY_REGEX.find(text)?.let { match ->
            val prefix = match.groupValues[1]
            val dow = parseChineseDayOfWeek(match.groupValues[2])
            if (dow != null) {
                val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val date = when (prefix) {
                    "下周", "下星期" -> thisMonday.plusWeeks(1).plusDays((dow.value - DayOfWeek.MONDAY.value).toLong())
                    "本周", "这周" -> thisMonday.plusDays((dow.value - DayOfWeek.MONDAY.value).toLong())
                    else -> today.with(TemporalAdjusters.nextOrSame(dow))
                }
                return DateExtraction(date, removeRange(text, match.range))
            }
        }

        EN_REL_DATE_REGEX.find(text)?.let { match ->
            val date = when (match.groupValues[1].lowercase()) {
                "today" -> today
                "tomorrow" -> today.plusDays(1)
                else -> null
            }
            if (date != null) {
                return DateExtraction(date, removeRange(text, match.range))
            }
        }

        return DateExtraction(null, text)
    }

    private fun extractTime(text: String, impliedEvening: Boolean): TimeExtraction {
        COLON_TIME_REGEX.find(text)?.let { match ->
            val prefix = match.groupValues[1]
            val rawHour = match.groupValues[2].toIntOrNull()
            val minute = match.groupValues[3].toIntOrNull()
            val ampm = match.groupValues[4].lowercase()
            if (rawHour != null && minute != null && rawHour in 0..23 && minute in 0..59) {
                val hour = adjustHour(rawHour, prefix, ampm, impliedEvening)
                return TimeExtraction(LocalTime.of(hour, minute), removeRange(text, match.range))
            }
        }

        EN_AMPM_TIME_REGEX.find(text)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull()
            val ampm = match.groupValues[2].lowercase()
            if (rawHour != null && rawHour in 1..12) {
                val hour = adjustHour(rawHour, "", ampm, impliedEvening = false)
                return TimeExtraction(LocalTime.of(hour, 0), removeRange(text, match.range))
            }
        }

        for (match in CN_HOUR_TIME_REGEX.findAll(text)) {
            val prefix = match.groupValues[1]
            val hourToken = match.groupValues[2]
            val minToken = match.groupValues[3]

            // Guard against non-time Chinese phrases such as "有一点累" or "三点意见".
            val hasDigits = hourToken.all { it.isDigit() }
            if (!hasDigits && prefix.isEmpty() && minToken.isEmpty() && !impliedEvening) {
                continue
            }

            val rawHour = parseChineseOrArabicInt(hourToken) ?: continue
            if (rawHour !in 0..23) continue
            val minute = parseMinuteToken(minToken) ?: continue
            if (minute !in 0..59) continue

            val hour = adjustHour(rawHour, prefix, "", impliedEvening)
            return TimeExtraction(LocalTime.of(hour, minute), removeRange(text, match.range))
        }

        return TimeExtraction(null, text)
    }

    private fun adjustHour(
        rawHour: Int,
        cnPrefix: String,
        ampm: String,
        impliedEvening: Boolean,
    ): Int {
        if (ampm == "pm") {
            return if (rawHour in 1..11) rawHour + 12 else rawHour
        }
        if (ampm == "am") {
            return if (rawHour == 12) 0 else rawHour
        }
        return when (cnPrefix) {
            "下午", "傍晚", "晚上", "夜间" -> if (rawHour in 1..11) rawHour + 12 else rawHour
            "中午" -> if (rawHour in 1..10) rawHour + 12 else rawHour
            "凌晨" -> if (rawHour == 12) 0 else rawHour
            "上午", "早上", "清晨" -> rawHour
            else -> if (impliedEvening && rawHour in 1..11) rawHour + 12 else rawHour
        }
    }

    private fun parseMinuteToken(token: String): Int? {
        if (token.isEmpty()) return 0
        return when (token) {
            "半" -> 30
            "一刻" -> 15
            "三刻" -> 45
            else -> {
                val stripped = token.removeSuffix("分")
                parseChineseOrArabicInt(stripped)
            }
        }
    }

    private fun parseChineseOrArabicInt(token: String): Int? {
        token.toIntOrNull()?.let { return it }
        if (token.isEmpty()) return null
        val digits = mapOf(
            '零' to 0, '〇' to 0,
            '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4,
            '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9,
        )
        if (token == "十") return 10
        val tenIdx = token.indexOf('十')
        if (tenIdx >= 0) {
            val tensPart = if (tenIdx == 0) 1 else digits[token[0]] ?: return null
            val onesPart = if (tenIdx == token.lastIndex) 0 else digits[token[tenIdx + 1]] ?: return null
            return tensPart * 10 + onesPart
        }
        if (token.length == 1) return digits[token[0]]
        return null
    }

    private fun parseChineseDayOfWeek(ch: String): DayOfWeek? = when (ch) {
        "一" -> DayOfWeek.MONDAY
        "二" -> DayOfWeek.TUESDAY
        "三" -> DayOfWeek.WEDNESDAY
        "四" -> DayOfWeek.THURSDAY
        "五" -> DayOfWeek.FRIDAY
        "六" -> DayOfWeek.SATURDAY
        "日", "天" -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun resolveMonthDay(month: Int, day: Int, today: LocalDate): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        val currentYearDate = runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
        if (currentYearDate != null) {
            return if (currentYearDate.isBefore(today)) {
                runCatching { LocalDate.of(today.year + 1, month, day) }.getOrDefault(currentYearDate)
            } else {
                currentYearDate
            }
        }
        if (month == 2 && day == 29) {
            for (offset in 1..4) {
                val candidate = runCatching { LocalDate.of(today.year + offset, 2, 29) }.getOrNull()
                if (candidate != null) return candidate
            }
        }
        return null
    }

    private fun removeRange(text: String, range: IntRange): String =
        text.substring(0, range.first) + " " + text.substring(range.last + 1)
}
