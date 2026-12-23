package com.bh2xol.todo.feature.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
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

data class CombinedHolidayLoadResult(
    val badges: Map<LocalDate, HolidayBadge>,
    val fromSystemCalendarCount: Int,
    val fromPublicFeedCount: Int,
    val hasCalendarPermission: Boolean,
)

internal data class SystemCalendarMeta(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val isHolidayCalendar: Boolean,
)

/**
 * Pure JVM classification & date extraction for system calendar events (Xiaomi / Google / Huawei / ICS)
 * and parser for public State Council holiday JSON (`holiday-cn` schema).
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

        if (!isHolidayCalendar || !isAllDay) {
            return HolidayBadge.NONE
        }

        val hasWork = WORK_KEYWORDS_IN_HOLIDAY_CAL.any { it in lower }
        val hasRest = REST_KEYWORDS_IN_HOLIDAY_CAL.any { it in lower }
        return when {
            hasWork && !hasRest -> HolidayBadge.WORK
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

    /**
     * Parses `holiday-cn` annual JSON (`{"days":[{"date":"YYYY-MM-DD","isOffDay":true/false}]}`).
     */
    fun parseHolidayCnJson(rawJson: String): Map<LocalDate, HolidayBadge> {
        val result = HashMap<LocalDate, HolidayBadge>()
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyMap()
        val days = root.optJSONArray("days") ?: return emptyMap()
        for (i in 0 until days.length()) {
            val obj = days.optJSONObject(i) ?: continue
            val dateStr = obj.optString("date").trim()
            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
            if (!obj.has("isOffDay")) continue
            val badge = if (obj.optBoolean("isOffDay")) HolidayBadge.REST else HolidayBadge.WORK
            result[date] = badge
        }
        return result
    }
}

object SystemHolidayProvider {

    private const val CACHE_TTL_MS = 7L * 24L * 3600L * 1000L
    private const val HTTP_TIMEOUT_MS = 5_000

    private val PUBLIC_YEAR_URLS = listOf(
        "https://cdn.jsdelivr.net/gh/NateScarlet/holiday-cn@master/%d.json",
        "https://fastly.jsdelivr.net/gh/NateScarlet/holiday-cn@master/%d.json",
        "https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/%d.json",
    )

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Reads cached holidays immediately without performing network I/O (safe for instant UI hydration).
     */
    fun loadCachedPublicHolidays(
        context: Context,
        startYear: Int,
        endYear: Int,
    ): Map<LocalDate, HolidayBadge> {
        val dir = File(context.filesDir, "holiday_cache")
        if (!dir.exists()) return emptyMap()
        val out = HashMap<LocalDate, HolidayBadge>()
        for (year in startYear..endYear) {
            val file = File(dir, "$year.json")
            if (file.exists()) {
                runCatching { HolidayEventClassifier.parseHolidayCnJson(file.readText()) }
                    .getOrNull()
                    ?.let { out.putAll(it) }
            }
        }
        return out
    }

    /**
     * Dynamically loads statutory holiday & makeup workday badges across [startYear..endYear]:
     * 1. Reads Android's CalendarContract when `READ_CALENDAR` is granted (works on Google/ICS/AOSP calendars).
     * 2. Fetches & caches official annual holiday JSON (`holiday-cn`) for ROMs like Xiaomi HyperOS/MIUI
     *    that keep holidays out of CalendarContract. Never hardcodes any year table.
     */
    fun loadCombinedHolidays(
        context: Context,
        startYear: Int,
        endYear: Int,
        forceNetworkRefresh: Boolean = false,
        zone: ZoneId = ZoneId.systemDefault(),
    ): CombinedHolidayLoadResult {
        val permGranted = hasCalendarPermission(context)
        val systemBadges = if (permGranted) {
            when (val res = loadHolidayBadges(context, startYear, endYear, zone)) {
                is SystemHolidayLoadResult.Loaded -> res.badges
                SystemHolidayLoadResult.PermissionDenied -> emptyMap()
            }
        } else {
            emptyMap()
        }

        val publicBadges = loadOrFetchPublicHolidays(
            context = context,
            startYear = startYear,
            endYear = endYear,
            forceRefresh = forceNetworkRefresh,
        )

        val merged = HashMap<LocalDate, HolidayBadge>(publicBadges)
        merged.putAll(systemBadges)
        return CombinedHolidayLoadResult(
            badges = merged,
            fromSystemCalendarCount = systemBadges.size,
            fromPublicFeedCount = publicBadges.size,
            hasCalendarPermission = permGranted,
        )
    }

    private fun loadOrFetchPublicHolidays(
        context: Context,
        startYear: Int,
        endYear: Int,
        forceRefresh: Boolean,
    ): Map<LocalDate, HolidayBadge> {
        val cacheDir = File(context.filesDir, "holiday_cache").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val out = HashMap<LocalDate, HolidayBadge>()

        for (year in startYear..endYear) {
            val cacheFile = File(cacheDir, "$year.json")
            val cachedMap = if (cacheFile.exists()) {
                runCatching { HolidayEventClassifier.parseHolidayCnJson(cacheFile.readText()) }.getOrNull()
            } else {
                null
            }
            val cacheFresh = cachedMap != null &&
                cachedMap.isNotEmpty() &&
                (now - cacheFile.lastModified()) < CACHE_TTL_MS

            if (!forceRefresh && cacheFresh) {
                out.putAll(cachedMap!!)
                continue
            }

            val fetchedRaw = fetchFirstValidYearJson(year)
            if (fetchedRaw != null) {
                val parsed = HolidayEventClassifier.parseHolidayCnJson(fetchedRaw)
                if (parsed.isNotEmpty()) {
                    runCatching { cacheFile.writeText(fetchedRaw) }
                    out.putAll(parsed)
                    continue
                }
            }

            if (cachedMap != null) {
                out.putAll(cachedMap)
            }
        }
        return out
    }

    private fun fetchFirstValidYearJson(year: Int): String? {
        for (template in PUBLIC_YEAR_URLS) {
            val urlStr = template.format(year)
            val body = runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = HTTP_TIMEOUT_MS
                    readTimeout = HTTP_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (!body.isNullOrBlank() && body.contains("\"days\"")) {
                return body
            }
        }
        return null
    }

    /**
     * Queries Android's CalendarContract for statutory holiday / makeup workday badges across [startYear..endYear].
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
