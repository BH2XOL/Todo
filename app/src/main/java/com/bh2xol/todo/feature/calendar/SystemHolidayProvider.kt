package com.bh2xol.todo.feature.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

sealed interface SystemHolidayLoadResult {
    data object PermissionDenied : SystemHolidayLoadResult
    data class Loaded(
        val badges: Map<LocalDate, HolidayBadge>,
        val matchedCalendarNames: List<String>,
    ) : SystemHolidayLoadResult
}

internal data class SystemCalendarMeta(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val isHolidayCalendar: Boolean,
)

/**
 * Pure JVM classification & date extraction for system calendar events (Xiaomi / Google / Huawei / ICS).
 * Avoids hardcoding statutory holiday dates by reading directly from the device's calendar provider.
 */
internal object HolidayEventClassifier {

    private val HOLIDAY_CALENDAR_KEYWORDS = listOf(
        "节假日", "假期", "法定", "调休", "黄历", "农历",
        "holiday", "holidays", "public holiday", "china", "chinese",
    )

    private val WORK_MARKERS_STRICT = listOf(
        "(班)", "（班）", "[班]", "【班】", "补班", "调休补班", "调休上班", "调休工作", "makeup workday",
    )

    private val REST_MARKERS_STRICT = listOf(
        "(休)", "（休）", "[休]", "【休】", "休假", "放假", "法定节假日", "public holiday", "statutory holiday",
    )

    private val WORK_KEYWORDS_IN_HOLIDAY_CAL = listOf(
        "补班", "调休上班", "调休工作", "上班", "工作", "班", "workday", "makeup",
    )

    private val REST_KEYWORDS_IN_HOLIDAY_CAL = listOf(
        "休", "假", "放假", "休息", "元旦", "春节", "除夕", "清明", "劳动节", "五一",
        "端午", "中秋", "国庆", "十一", "holiday", "vacation", "day off",
    )

    fun isHolidayCalendar(displayName: String?, accountName: String?): Boolean {
        val combined = "${displayName.orEmpty()} ${accountName.orEmpty()}".lowercase()
        return HOLIDAY_CALENDAR_KEYWORDS.any { it in combined }
    }

    fun classify(
        title: String?,
        isHolidayCalendar: Boolean,
        isAllDay: Boolean,
    ): HolidayBadge {
        val text = title?.trim().orEmpty()
        if (text.isEmpty()) return HolidayBadge.NONE
        val lower = text.lowercase()

        if (WORK_MARKERS_STRICT.any { it in lower }) return HolidayBadge.WORK
        if (REST_MARKERS_STRICT.any { it in lower }) return HolidayBadge.REST

        if (!isHolidayCalendar) {
            // Only trust strict markers inside general/personal calendars so normal user events are not mislabeled.
            return HolidayBadge.NONE
        }

        if (!isAllDay) {
            // Statutory rest/work badges are day-level events.
            return HolidayBadge.NONE
        }

        val hasWork = WORK_KEYWORDS_IN_HOLIDAY_CAL.any { it in lower }
        val hasRest = REST_KEYWORDS_IN_HOLIDAY_CAL.any { it in lower }
        return when {
            hasWork && !hasRest -> HolidayBadge.WORK
            // e.g. "调休上班" already caught above; if a title explicitly says 班 without 休/假, mark WORK.
            hasWork && ("班" in text && "休" !in text && "假" !in text) -> HolidayBadge.WORK
            hasRest -> HolidayBadge.REST
            else -> HolidayBadge.NONE
        }
    }

    /**
     * Extracts all [LocalDate]s covered by an instance.
     * Android's CalendarContract stores all-day event bounds as UTC midnight with an exclusive [endMs].
     */
    fun extractDates(
        isAllDay: Boolean,
        beginMs: Long,
        endMs: Long,
        zone: ZoneId,
    ): List<LocalDate> {
        if (beginMs <= 0L) return emptyList()
        val effectiveZone = if (isAllDay) ZoneOffset.UTC else zone
        val startDate = Instant.ofEpochMilli(beginMs).atZone(effectiveZone).toLocalDate()
        val adjustedEndMs = if (endMs > beginMs) endMs - 1L else beginMs
        val endDate = Instant.ofEpochMilli(adjustedEndMs).atZone(effectiveZone).toLocalDate()
        if (endDate.isBefore(startDate)) return listOf(startDate)

        // Safety cap for aberrant multi-year recurring anomalies
        val out = mutableListOf<LocalDate>()
        var cur = startDate
        var guard = 0
        while (!cur.isAfter(endDate) && guard < 31) {
            out.add(cur)
            cur = cur.plusDays(1)
            guard++
        }
        return out
    }
}

object SystemHolidayProvider {

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Queries Android's CalendarContract for statutory holiday / makeup workday badges across [startYear..endYear].
     * Never hardcodes dates; relies purely on system/subscribed calendars present on the device.
     */
    fun loadHolidayBadges(
        context: Context,
        startYear: Int,
        endYear: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): SystemHolidayLoadResult {
        if (!hasCalendarPermission(context)) {
            return SystemHolidayLoadResult.PermissionDenied
        }

        val resolver = context.contentResolver
        val calendars = HashMap<Long, SystemCalendarMeta>()
        val calProj = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
        )
        runCatching {
            resolver.query(CalendarContract.Calendars.CONTENT_URI, calProj, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val acc = if (accIdx >= 0) cursor.getString(accIdx).orEmpty() else ""
                    calendars[id] = SystemCalendarMeta(
                        id = id,
                        displayName = name,
                        accountName = acc,
                        isHolidayCalendar = HolidayEventClassifier.isHolidayCalendar(name, acc),
                    )
                }
            }
        }

        val rangeStartMs = LocalDate.of(startYear, 1, 1)
            .minusDays(2)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val rangeEndMs = LocalDate.of(endYear, 12, 31)
            .plusDays(3)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, rangeStartMs)
        ContentUris.appendId(uriBuilder, rangeEndMs)

        val instProj = arrayOf(
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
        )

        val fromHolidayCal = HashMap<LocalDate, HolidayBadge>()
        val fromGeneralCal = HashMap<LocalDate, HolidayBadge>()
        val matchedCalendars = LinkedHashSet<String>()

        runCatching {
            resolver.query(uriBuilder.build(), instProj, null, null, null)?.use { cursor ->
                val calIdIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)

                while (cursor.moveToNext()) {
                    val calId = if (calIdIdx >= 0) cursor.getLong(calIdIdx) else -1L
                    val meta = calendars[calId]
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx) else null
                    val isAllDay = if (allDayIdx >= 0) cursor.getInt(allDayIdx) == 1 else false
                    val begin = if (beginIdx >= 0) cursor.getLong(beginIdx) else 0L
                    val end = if (endIdx >= 0) cursor.getLong(endIdx) else begin

                    val badge = HolidayEventClassifier.classify(
                        title = title,
                        isHolidayCalendar = meta?.isHolidayCalendar == true,
                        isAllDay = isAllDay,
                    )
                    if (badge == HolidayBadge.NONE) continue

                    val target = if (meta?.isHolidayCalendar == true) fromHolidayCal else fromGeneralCal
                    if (meta != null && meta.displayName.isNotBlank()) {
                        matchedCalendars.add(meta.displayName)
                    }
                    val dates = HolidayEventClassifier.extractDates(isAllDay, begin, end, zone)
                    dates.forEach { d ->
                        if (d.year in startYear..endYear) {
                            val prev = target[d]
                            // Makeup workdays override generic holiday spans if both appear on the same date
                            if (prev == null || badge == HolidayBadge.WORK) {
                                target[d] = badge
                            }
                        }
                    }
                }
            }
        }

        val merged = HashMap<LocalDate, HolidayBadge>(fromGeneralCal)
        merged.putAll(fromHolidayCal)
        return SystemHolidayLoadResult.Loaded(
            badges = merged,
            matchedCalendarNames = matchedCalendars.toList(),
        )
    }
}
