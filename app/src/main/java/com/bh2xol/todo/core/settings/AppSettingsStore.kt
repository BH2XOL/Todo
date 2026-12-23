package com.bh2xol.todo.core.settings

import android.content.Context
import com.bh2xol.todo.core.model.NavModule
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.Locale

enum class TimeFormatPreference {
    SYSTEM,
    HOUR_24,
    HOUR_12,
}

enum class WeekStartPreference {
    SYSTEM,
    MONDAY,
    SUNDAY,
    SATURDAY,
    ;

    fun resolveDayOfWeek(): DayOfWeek = when (this) {
        SYSTEM -> java.time.temporal.WeekFields.of(Locale.getDefault()).firstDayOfWeek
        MONDAY -> DayOfWeek.MONDAY
        SUNDAY -> DayOfWeek.SUNDAY
        SATURDAY -> DayOfWeek.SATURDAY
    }
}

enum class TimeZoneRolloverPreference {
    SYSTEM,
    CUSTOM,
}

data class AppSettings(
    val avatarLabel: String = "BH",
    val avatarImagePath: String = "",
    val showAvatar: Boolean = true,
    val authBaseUrl: String = "",
    val syncBaseUrl: String = "",
    val authToken: String = "",
    val authEmail: String = "",
    val hiddenModules: Set<NavModule> = emptySet(),
    val defaultDetailPaneFraction: Float = 0.45f,
    val timeFormat: TimeFormatPreference = TimeFormatPreference.SYSTEM,
    val weekStart: WeekStartPreference = WeekStartPreference.SYSTEM,
    val timeZoneMode: TimeZoneRolloverPreference = TimeZoneRolloverPreference.SYSTEM,
    val customRolloverHour: Int = 0,
    val customZoneId: String = ZoneId.systemDefault().id,
    val enableLocalReminders: Boolean = true,
    val requireBiometricLock: Boolean = false,
    val showLunarCalendar: Boolean = true,
    val showHolidayBadges: Boolean = true,
)

class AppSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("todo_app_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val hiddenKeys = prefs.getStringSet("hidden_modules", emptySet()).orEmpty()
        val hidden = hiddenKeys.mapNotNull { k ->
            NavModule.entries.firstOrNull { it.key == k && it.hideable }
        }.toSet()

        return AppSettings(
            avatarLabel = prefs.getString("avatar_label", "BH") ?: "BH",
            avatarImagePath = prefs.getString("avatar_image_path", "") ?: "",
            showAvatar = prefs.getBoolean("show_avatar", true),
            authBaseUrl = prefs.getString("auth_base_url", "") ?: "",
            syncBaseUrl = prefs.getString("sync_base_url", "") ?: "",
            authToken = prefs.getString("auth_token", "") ?: "",
            authEmail = prefs.getString("auth_email", "") ?: "",
            hiddenModules = hidden,
            defaultDetailPaneFraction = prefs.getFloat("detail_fraction", 0.45f).coerceIn(0.32f, 0.72f),
            timeFormat = runCatching {
                TimeFormatPreference.valueOf(prefs.getString("time_format", "SYSTEM") ?: "SYSTEM")
            }.getOrDefault(TimeFormatPreference.SYSTEM),
            weekStart = runCatching {
                WeekStartPreference.valueOf(prefs.getString("week_start", "SYSTEM") ?: "SYSTEM")
            }.getOrDefault(WeekStartPreference.SYSTEM),
            timeZoneMode = runCatching {
                TimeZoneRolloverPreference.valueOf(prefs.getString("tz_mode", "SYSTEM") ?: "SYSTEM")
            }.getOrDefault(TimeZoneRolloverPreference.SYSTEM),
            customRolloverHour = prefs.getInt("custom_rollover_hour", 0).coerceIn(0, 6),
            customZoneId = prefs.getString("custom_zone_id", ZoneId.systemDefault().id) ?: ZoneId.systemDefault().id,
            enableLocalReminders = prefs.getBoolean("enable_local_reminders", true),
            requireBiometricLock = prefs.getBoolean("biometric_lock", false),
            showLunarCalendar = prefs.getBoolean("show_lunar_calendar", true),
            showHolidayBadges = prefs.getBoolean("show_holiday_badges", true),
        )
    }

    fun save(s: AppSettings) {
        prefs.edit()
            .putString("avatar_label", s.avatarLabel.ifBlank { "BH" })
            .putString("avatar_image_path", s.avatarImagePath)
            .putBoolean("show_avatar", s.showAvatar)
            .putString("auth_base_url", s.authBaseUrl.trim().trimEnd('/'))
            .putString("sync_base_url", s.syncBaseUrl.trim().trimEnd('/'))
            .putString("auth_token", s.authToken)
            .putString("auth_email", s.authEmail.trim())
            .putStringSet("hidden_modules", s.hiddenModules.filter { it.hideable }.map { it.key }.toSet())
            .putFloat("detail_fraction", s.defaultDetailPaneFraction.coerceIn(0.32f, 0.72f))
            .putString("time_format", s.timeFormat.name)
            .putString("week_start", s.weekStart.name)
            .putString("tz_mode", s.timeZoneMode.name)
            .putInt("custom_rollover_hour", s.customRolloverHour.coerceIn(0, 6))
            .putString("custom_zone_id", s.customZoneId)
            .putBoolean("enable_local_reminders", s.enableLocalReminders)
            .putBoolean("biometric_lock", s.requireBiometricLock)
            .putBoolean("show_lunar_calendar", s.showLunarCalendar)
            .putBoolean("show_holiday_badges", s.showHolidayBadges)
            .apply()
    }
}
