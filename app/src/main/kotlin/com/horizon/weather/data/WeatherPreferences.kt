package com.horizon.weather.data

import android.annotation.SuppressLint
import android.content.Context
import com.horizon.weather.model.HolidayCategory
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class LocationMode {
    AUTOMATIC,
    MANUAL,
}

object WeatherPreferences {
    private const val PREFS_NAME = "horizon_weather_prefs"
    private const val KEY_LAST_SNAPSHOT = "last_snapshot_json"
    private const val KEY_WIDGET_SNAPSHOT = "widget_snapshot_json"
    private const val KEY_WIDGET_LOCATION = "widget_location_json"
    private const val KEY_SAVED_LOCATIONS = "saved_locations_json"
    private const val KEY_LOCATION_MODE = "location_mode"
    private const val KEY_TEMP_UNIT = "temp_unit"
    private const val KEY_WIND_UNIT = "wind_unit"
    private const val KEY_REFRESH_INTERVAL_MIN = "refresh_interval_minutes"
    private const val KEY_DEV_ANIM_BAR = "dev_animation_bar_enabled"
    private const val KEY_WIDGET_SHOW_CLOCK = "widget_show_clock"
    private const val KEY_WIDGET_TEXT_SCALE = "widget_text_scale"
    private const val KEY_WIDGET_BG_ALPHA = "widget_bg_alpha"
    private const val KEY_SEASONAL_DECOR = "seasonal_decor_enabled"
    private const val KEY_FULL_SCREEN_WEATHER_FX = "full_screen_weather_effects_enabled"
    private const val KEY_ENABLED_HOLIDAY_CATEGORIES = "enabled_holiday_categories"
    private const val KEY_ALERT_NOTIFICATIONS = "alert_notifications_enabled"
    private const val KEY_MAJOR_WARNINGS = "major_weather_warnings_enabled"
    private const val KEY_EVERYDAY_ALERTS = "everyday_weather_alerts_enabled"
    private const val KEY_LAST_NOTIF_KEY = "last_alert_notif_key"
    private const val KEY_LAST_NOTIF_TIME = "last_alert_notif_time"
    private const val KEY_LAST_REFRESH_MS = "last_refresh_timestamp_ms"

    private val json = Json { ignoreUnknownKeys = true }

    @SuppressLint("ApplySharedPref")
    fun saveSnapshot(context: Context, snapshot: WeatherSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_SNAPSHOT, json.encodeToString(snapshot))
            .putLong(KEY_LAST_REFRESH_MS, System.currentTimeMillis())
            .commit()
        HorizonWeatherContentProvider.notifyUpdated(context)
    }

    fun isSnapshotStale(context: Context, maxAgeMs: Long = 15 * 60_000L): Boolean {
        val last = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_REFRESH_MS, 0L)
        return last <= 0L || (System.currentTimeMillis() - last) >= maxAgeMs
    }

    fun loadSnapshotOrNull(context: Context): WeatherSnapshot? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SNAPSHOT, null) ?: return null
        return runCatching { json.decodeFromString<WeatherSnapshot>(raw) }.getOrNull()
    }

    fun loadSnapshot(context: Context): WeatherSnapshot {
        return loadSnapshotOrNull(context)
            ?: DemoWeatherFactory.snapshotFor(WeatherCondition.MOSTLY_CLOUDY)
    }

    @SuppressLint("ApplySharedPref")
    fun saveLocations(context: Context, locations: List<SavedLocation>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVED_LOCATIONS, json.encodeToString(locations))
            .commit()
    }

    fun loadLocations(context: Context): List<SavedLocation> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_LOCATIONS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedLocation>>(raw) }
            .getOrDefault(emptyList())
    }

    @SuppressLint("ApplySharedPref")
    fun saveWidgetLocation(context: Context, location: SavedLocation?) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (location == null) {
            editor.remove(KEY_WIDGET_LOCATION)
            editor.remove(KEY_WIDGET_SNAPSHOT)
        } else {
            editor.putString(KEY_WIDGET_LOCATION, json.encodeToString(location))
        }
        editor.commit()
    }

    fun loadWidgetLocation(context: Context): SavedLocation? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WIDGET_LOCATION, null) ?: return null
        return runCatching { json.decodeFromString<SavedLocation>(raw) }.getOrNull()
    }

    @SuppressLint("ApplySharedPref")
    fun saveWidgetSnapshot(context: Context, snapshot: WeatherSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WIDGET_SNAPSHOT, json.encodeToString(snapshot))
            .commit()
        HorizonWeatherContentProvider.notifyUpdated(context)
    }

    fun loadWidgetSnapshot(context: Context): WeatherSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinnedLoc = loadWidgetLocation(context)
        if (pinnedLoc != null) {
            val pinnedRaw = prefs.getString(KEY_WIDGET_SNAPSHOT, null)
            if (pinnedRaw != null) {
                runCatching { json.decodeFromString<WeatherSnapshot>(pinnedRaw) }.getOrNull()?.let { return it }
            }
        }
        return loadSnapshot(context)
    }

    fun saveLocationMode(context: Context, mode: LocationMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LOCATION_MODE, mode.name)
            .apply()
    }

    fun loadLocationMode(context: Context): LocationMode {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOCATION_MODE, LocationMode.AUTOMATIC.name)
        return runCatching { LocationMode.valueOf(raw ?: LocationMode.AUTOMATIC.name) }
            .getOrDefault(LocationMode.AUTOMATIC)
    }

    fun saveTempUnit(context: Context, unit: TempUnit) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TEMP_UNIT, unit.name)
            .apply()
        HorizonWeatherContentProvider.notifyUpdated(context)
    }

    fun loadTempUnit(context: Context): TempUnit {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TEMP_UNIT, TempUnit.CELSIUS.name)
        return runCatching { TempUnit.valueOf(raw ?: TempUnit.CELSIUS.name) }
            .getOrDefault(TempUnit.CELSIUS)
    }

    fun saveRefreshIntervalMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_REFRESH_INTERVAL_MIN, minutes)
            .apply()
    }

    fun loadRefreshIntervalMinutes(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_REFRESH_INTERVAL_MIN, 30)
    }

    fun saveDevAnimationBarEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DEV_ANIM_BAR, enabled)
            .apply()
    }

    fun loadDevAnimationBarEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DEV_ANIM_BAR, false)
    }

    fun saveWidgetShowClock(context: Context, show: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WIDGET_SHOW_CLOCK, show)
            .apply()
    }

    fun loadWidgetShowClock(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_WIDGET_SHOW_CLOCK, true)
    }

    fun saveWidgetTextScale(context: Context, scale: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_WIDGET_TEXT_SCALE, scale)
            .apply()
    }

    fun loadWidgetTextScale(context: Context): Float {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_WIDGET_TEXT_SCALE, 1.0f)
    }

    fun saveWidgetBgAlpha(context: Context, alpha: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_WIDGET_BG_ALPHA, alpha)
            .apply()
    }

    fun loadWidgetBgAlpha(context: Context): Float {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_WIDGET_BG_ALPHA, 0f)
    }

    fun saveSeasonalDecorEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SEASONAL_DECOR, enabled)
            .apply()
    }

    fun loadSeasonalDecorEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SEASONAL_DECOR, true)
    }

    fun saveEnabledHolidayCategories(context: Context, categories: Set<HolidayCategory>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_HOLIDAY_CATEGORIES, categories.map { it.name }.toSet())
            .apply()
    }

    fun loadEnabledHolidayCategories(context: Context): Set<HolidayCategory> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_ENABLED_HOLIDAY_CATEGORIES)) {
            return HolidayCategory.entries.toSet()
        }
        val raw = prefs.getStringSet(KEY_ENABLED_HOLIDAY_CATEGORIES, null) ?: return HolidayCategory.entries.toSet()
        return raw.mapNotNull { name ->
            runCatching { HolidayCategory.valueOf(name) }.getOrNull()
        }.toSet()
    }

    fun saveWindUnit(context: Context, unit: WindUnit) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WIND_UNIT, unit.name)
            .apply()
    }

    fun loadWindUnit(context: Context): WindUnit {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WIND_UNIT, WindUnit.KMH.name)
        return runCatching { WindUnit.valueOf(raw ?: WindUnit.KMH.name) }
            .getOrDefault(WindUnit.KMH)
    }

    fun saveAlertNotificationsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ALERT_NOTIFICATIONS, enabled)
            .putBoolean(KEY_MAJOR_WARNINGS, enabled)
            .putBoolean(KEY_EVERYDAY_ALERTS, enabled)
            .apply()
    }

    fun loadAlertNotificationsEnabled(context: Context): Boolean {
        return loadMajorWarningsEnabled(context) || loadEverydayAlertsEnabled(context)
    }

    fun saveMajorWarningsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MAJOR_WARNINGS, enabled)
            .apply()
    }

    fun loadMajorWarningsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_MAJOR_WARNINGS)) {
            prefs.getBoolean(KEY_MAJOR_WARNINGS, false)
        } else {
            prefs.getBoolean(KEY_ALERT_NOTIFICATIONS, false)
        }
    }

    fun saveEverydayAlertsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_EVERYDAY_ALERTS, enabled)
            .apply()
    }

    fun loadEverydayAlertsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_EVERYDAY_ALERTS)) {
            prefs.getBoolean(KEY_EVERYDAY_ALERTS, false)
        } else {
            prefs.getBoolean(KEY_ALERT_NOTIFICATIONS, false)
        }
    }

    fun saveFullScreenWeatherEffects(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_FULL_SCREEN_WEATHER_FX, enabled)
            .apply()
    }

    fun loadFullScreenWeatherEffects(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_FULL_SCREEN_WEATHER_FX, false)
    }

    fun saveLastNotification(context: Context, key: String, timestampMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_NOTIF_KEY, key)
            .putLong(KEY_LAST_NOTIF_TIME, timestampMs)
            .apply()
    }

    fun loadLastNotification(context: Context): Pair<String, Long> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (prefs.getString(KEY_LAST_NOTIF_KEY, "").orEmpty()) to prefs.getLong(KEY_LAST_NOTIF_TIME, 0L)
    }
}
