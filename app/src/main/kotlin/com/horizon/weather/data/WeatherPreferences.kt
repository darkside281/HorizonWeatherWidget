package com.horizon.weather.data

import android.annotation.SuppressLint
import android.content.Context
import com.horizon.weather.model.DetailTileId
import com.horizon.weather.model.HolidayCategory
import com.horizon.weather.model.OutdoorTileId
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCardId
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class LocationMode {
    AUTOMATIC,
    MANUAL,
}

enum class BackupRestoreScope {
    EVERYTHING,
    LAYOUT_ONLY,
    SETTINGS_ONLY,
}

data class BackupPreview(
    val cityCount: Int,
    val cityNames: List<String>,
    val tempUnitLabel: String,
    val windUnitLabel: String,
    val hiddenCardCount: Int,
    val presetCount: Int,
    val morningSummaryEnabled: Boolean,
    val morningSummaryTimeLabel: String,
)

@Serializable
data class LayoutPreset(
    val id: String,
    val name: String,
    val cardOrder: List<String> = emptyList(),
    val hiddenCards: List<String> = emptyList(),
    val tabletLeftCards: List<String> = emptyList(),
    val tabletRightCards: List<String> = emptyList(),
    val detailTileOrder: List<String> = emptyList(),
    val hiddenDetailTiles: List<String> = emptyList(),
    val outdoorTileOrder: List<String> = emptyList(),
    val hiddenOutdoorTiles: List<String> = emptyList(),
)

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
    private const val KEY_CARD_ORDER = "home_card_order_csv"
    private const val KEY_HIDDEN_CARDS = "home_hidden_cards_csv"
    private const val KEY_LAYOUT_LOCKED = "home_layout_locked"
    private const val KEY_DETAIL_TILE_ORDER = "detail_tile_order_csv"
    private const val KEY_HIDDEN_DETAIL_TILES = "hidden_detail_tiles_csv"
    private const val KEY_OUTDOOR_TILE_ORDER = "outdoor_tile_order_csv"
    private const val KEY_HIDDEN_OUTDOOR_TILES = "hidden_outdoor_tiles_csv"
    private const val KEY_TABLET_LEFT_CARDS = "tablet_left_cards_csv"
    private const val KEY_TABLET_RIGHT_CARDS = "tablet_right_cards_csv"
    private const val KEY_LAYOUT_PRESETS = "layout_presets_json"
    private const val KEY_MORNING_SUMMARY_ENABLED = "morning_summary_enabled"
    private const val KEY_MORNING_SUMMARY_HOUR = "morning_summary_hour"
    private const val KEY_MORNING_SUMMARY_MINUTE = "morning_summary_minute"
    private const val KEY_LAST_MORNING_SUMMARY_DAY = "last_morning_summary_day"

    val defaultTabletLeftCards: List<WeatherCardId> = listOf(
        WeatherCardId.HOURLY_FORECAST,
        WeatherCardId.TODAYS_TEMP,
        WeatherCardId.HISTORICAL_DAY,
        WeatherCardId.OUTDOOR_COMFORT,
        WeatherCardId.WIND_FORECAST,
        WeatherCardId.PRECIPITATION,
        WeatherCardId.SUN_MOON,
    )

    val defaultTabletRightCards: List<WeatherCardId> = listOf(
        WeatherCardId.DAILY_FORECAST,
        WeatherCardId.WEEKEND_OUTLOOK,
        WeatherCardId.LIVE_RADAR,
        WeatherCardId.AIR_QUALITY,
        WeatherCardId.DETAIL_TILES,
    )
    private const val KEY_ENABLED_HOLIDAY_CATEGORIES = "enabled_holiday_categories"
    private const val KEY_ALERT_NOTIFICATIONS = "alert_notifications_enabled"
    private const val KEY_MAJOR_WARNINGS = "major_weather_warnings_enabled"
    private const val KEY_EVERYDAY_ALERTS = "everyday_weather_alerts_enabled"
    private const val KEY_LAST_NOTIF_KEY = "last_alert_notif_key"
    private const val KEY_LAST_NOTIF_TIME = "last_alert_notif_time"
    private const val KEY_LAST_REFRESH_MS = "last_refresh_timestamp_ms"

    private val json = Json { ignoreUnknownKeys = true }
    private val prettyJson = Json { ignoreUnknownKeys = true; prettyPrint = true }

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

    fun saveCardOrder(context: Context, order: List<WeatherCardId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CARD_ORDER, order.joinToString(",") { it.name })
            .apply()
    }

    fun loadCardOrder(context: Context): List<WeatherCardId> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CARD_ORDER, null)
            ?.takeIf { it.isNotBlank() }
            ?: return WeatherCardId.defaultOrder
        val parsed = raw.split(",").mapNotNull { token ->
            runCatching { WeatherCardId.valueOf(token.trim()) }.getOrNull()
        }.distinct()
        val missing = WeatherCardId.defaultOrder.filter { it !in parsed }
        return parsed + missing
    }

    fun saveHiddenCards(context: Context, hidden: Set<WeatherCardId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HIDDEN_CARDS, hidden.joinToString(",") { it.name })
            .apply()
    }

    fun loadHiddenCards(context: Context): Set<WeatherCardId> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HIDDEN_CARDS, null)
            ?: return emptySet()
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { token ->
            runCatching { WeatherCardId.valueOf(token.trim()) }.getOrNull()
        }.toSet()
    }

    fun saveLayoutLocked(context: Context, locked: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LAYOUT_LOCKED, locked)
            .apply()
    }

    fun loadLayoutLocked(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LAYOUT_LOCKED, true)
    }

    fun saveDetailTileOrder(context: Context, order: List<DetailTileId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DETAIL_TILE_ORDER, order.joinToString(",") { it.name })
            .apply()
    }

    fun loadDetailTileOrder(context: Context): List<DetailTileId> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DETAIL_TILE_ORDER, null)
            ?.takeIf { it.isNotBlank() }
            ?: return DetailTileId.defaultOrder
        val parsed = raw.split(",").mapNotNull { token ->
            runCatching { DetailTileId.valueOf(token.trim()) }.getOrNull()
        }.distinct()
        val missing = DetailTileId.defaultOrder.filter { it !in parsed }
        return parsed + missing
    }

    fun saveHiddenDetailTiles(context: Context, hidden: Set<DetailTileId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HIDDEN_DETAIL_TILES, hidden.joinToString(",") { it.name })
            .apply()
    }

    fun loadHiddenDetailTiles(context: Context): Set<DetailTileId> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HIDDEN_DETAIL_TILES, null)
            ?: return emptySet()
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { token ->
            runCatching { DetailTileId.valueOf(token.trim()) }.getOrNull()
        }.toSet()
    }

    fun saveTabletColumns(context: Context, left: List<WeatherCardId>, right: List<WeatherCardId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TABLET_LEFT_CARDS, left.joinToString(",") { it.name })
            .putString(KEY_TABLET_RIGHT_CARDS, right.joinToString(",") { it.name })
            .apply()
    }

    fun loadTabletColumns(context: Context): Pair<List<WeatherCardId>, List<WeatherCardId>> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawL = prefs.getString(KEY_TABLET_LEFT_CARDS, null)
        val rawR = prefs.getString(KEY_TABLET_RIGHT_CARDS, null)
        if (rawL == null && rawR == null) {
            return defaultTabletLeftCards to defaultTabletRightCards
        }
        val parsedL = rawL.orEmpty().split(",").mapNotNull { runCatching { WeatherCardId.valueOf(it.trim()) }.getOrNull() }.distinct()
        val parsedR = rawR.orEmpty().split(",").mapNotNull { runCatching { WeatherCardId.valueOf(it.trim()) }.getOrNull() }.distinct().filter { it !in parsedL }
        val allGrid = WeatherCardId.defaultOrder.filter { it != WeatherCardId.WEATHER_BRIEF }
        val missing = allGrid.filter { it !in parsedL && it !in parsedR }
        return parsedL to (parsedR + missing)
    }

    fun saveOutdoorTileOrder(context: Context, order: List<OutdoorTileId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OUTDOOR_TILE_ORDER, order.joinToString(",") { it.name })
            .apply()
    }

    fun loadOutdoorTileOrder(context: Context): List<OutdoorTileId> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OUTDOOR_TILE_ORDER, null)
            ?.takeIf { it.isNotBlank() }
            ?: return OutdoorTileId.defaultOrder
        val parsed = raw.split(",").mapNotNull { token ->
            runCatching { OutdoorTileId.valueOf(token.trim()) }.getOrNull()
        }.distinct()
        val missing = OutdoorTileId.defaultOrder.filter { it !in parsed }
        return parsed + missing
    }

    fun saveHiddenOutdoorTiles(context: Context, hidden: Set<OutdoorTileId>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HIDDEN_OUTDOOR_TILES, hidden.joinToString(",") { it.name })
            .apply()
    }

    fun loadHiddenOutdoorTiles(context: Context): Set<OutdoorTileId> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HIDDEN_OUTDOOR_TILES, null)
            ?: return emptySet()
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { token ->
            runCatching { OutdoorTileId.valueOf(token.trim()) }.getOrNull()
        }.toSet()
    }

    fun resetCardLayout(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CARD_ORDER)
            .remove(KEY_HIDDEN_CARDS)
            .remove(KEY_DETAIL_TILE_ORDER)
            .remove(KEY_HIDDEN_DETAIL_TILES)
            .remove(KEY_OUTDOOR_TILE_ORDER)
            .remove(KEY_HIDDEN_OUTDOOR_TILES)
            .remove(KEY_TABLET_LEFT_CARDS)
            .remove(KEY_TABLET_RIGHT_CARDS)
            .apply()
    }

    fun defaultBackupFilename(): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "horizon-weather-backup-$dateStr.json"
    }

    fun formatTime12h(hour: Int, minute: Int): String {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h12, minute, amPm)
    }

    fun loadLayoutPresets(context: Context): List<LayoutPreset> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAYOUT_PRESETS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<LayoutPreset>>(raw) }.getOrDefault(emptyList())
    }

    fun saveLayoutPresets(context: Context, presets: List<LayoutPreset>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT_PRESETS, json.encodeToString(presets))
            .apply()
    }

    fun saveCurrentAsLayoutPreset(context: Context, name: String): List<LayoutPreset> {
        val trimmed = name.trim().ifBlank { "Custom Layout" }
        val (tLeft, tRight) = loadTabletColumns(context)
        val existing = loadLayoutPresets(context)
        val existingMatch = existing.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        val preset = LayoutPreset(
            id = existingMatch?.id ?: UUID.randomUUID().toString(),
            name = trimmed,
            cardOrder = loadCardOrder(context).map { it.name },
            hiddenCards = loadHiddenCards(context).map { it.name },
            tabletLeftCards = tLeft.map { it.name },
            tabletRightCards = tRight.map { it.name },
            detailTileOrder = loadDetailTileOrder(context).map { it.name },
            hiddenDetailTiles = loadHiddenDetailTiles(context).map { it.name },
            outdoorTileOrder = loadOutdoorTileOrder(context).map { it.name },
            hiddenOutdoorTiles = loadHiddenOutdoorTiles(context).map { it.name },
        )
        val updated = if (existingMatch != null) {
            existing.map { if (it.id == existingMatch.id) preset else it }
        } else {
            existing + preset
        }
        saveLayoutPresets(context, updated)
        return updated
    }

    fun applyLayoutPreset(context: Context, presetId: String): Boolean {
        val preset = loadLayoutPresets(context).firstOrNull { it.id == presetId } ?: return false
        val order = preset.cardOrder.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }
        if (order.isNotEmpty()) saveCardOrder(context, order)
        saveHiddenCards(context, preset.hiddenCards.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }.toSet())
        val tLeft = preset.tabletLeftCards.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }
        val tRight = preset.tabletRightCards.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }
        if (tLeft.isNotEmpty() || tRight.isNotEmpty()) saveTabletColumns(context, tLeft, tRight)
        val dOrder = preset.detailTileOrder.mapNotNull { runCatching { DetailTileId.valueOf(it) }.getOrNull() }
        if (dOrder.isNotEmpty()) saveDetailTileOrder(context, dOrder)
        saveHiddenDetailTiles(context, preset.hiddenDetailTiles.mapNotNull { runCatching { DetailTileId.valueOf(it) }.getOrNull() }.toSet())
        val oOrder = preset.outdoorTileOrder.mapNotNull { runCatching { OutdoorTileId.valueOf(it) }.getOrNull() }
        if (oOrder.isNotEmpty()) saveOutdoorTileOrder(context, oOrder)
        saveHiddenOutdoorTiles(context, preset.hiddenOutdoorTiles.mapNotNull { runCatching { OutdoorTileId.valueOf(it) }.getOrNull() }.toSet())
        return true
    }

    fun deleteLayoutPreset(context: Context, presetId: String): List<LayoutPreset> {
        val updated = loadLayoutPresets(context).filterNot { it.id == presetId }
        saveLayoutPresets(context, updated)
        return updated
    }

    fun loadMorningSummaryEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MORNING_SUMMARY_ENABLED, false)
    }

    fun saveMorningSummaryEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MORNING_SUMMARY_ENABLED, enabled)
            .apply()
    }

    fun loadMorningSummaryHour(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_MORNING_SUMMARY_HOUR, 7)
            .coerceIn(0, 23)
    }

    fun loadMorningSummaryMinute(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_MORNING_SUMMARY_MINUTE, 30)
            .coerceIn(0, 59)
    }

    fun saveMorningSummaryTime(context: Context, hour: Int, minute: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MORNING_SUMMARY_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_MORNING_SUMMARY_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun loadLastMorningSummaryDay(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_MORNING_SUMMARY_DAY, "")
            .orEmpty()
    }

    fun saveLastMorningSummaryDay(context: Context, dayKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_MORNING_SUMMARY_DAY, dayKey)
            .apply()
    }

    fun resetAllSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedSnap = prefs.getString(KEY_LAST_SNAPSHOT, null)
        val cachedWidgetSnap = prefs.getString(KEY_WIDGET_SNAPSHOT, null)
        prefs.edit().clear().apply()
        if (cachedSnap != null || cachedWidgetSnap != null) {
            prefs.edit().apply {
                if (cachedSnap != null) putString(KEY_LAST_SNAPSHOT, cachedSnap)
                if (cachedWidgetSnap != null) putString(KEY_WIDGET_SNAPSHOT, cachedWidgetSnap)
            }.apply()
        }
    }

    fun exportSettingsBackupJson(context: Context): String {
        val (tabletLeft, tabletRight) = loadTabletColumns(context)
        val backup = SettingsBackupDto(
            locationMode = loadLocationMode(context).name,
            savedLocations = loadLocations(context),
            widgetLocation = loadWidgetLocation(context),
            tempUnit = loadTempUnit(context).name,
            windUnit = loadWindUnit(context).name,
            refreshIntervalMinutes = loadRefreshIntervalMinutes(context),
            widgetShowClock = loadWidgetShowClock(context),
            widgetTextScale = loadWidgetTextScale(context),
            widgetBgAlpha = loadWidgetBgAlpha(context),
            seasonalDecorEnabled = loadSeasonalDecorEnabled(context),
            enabledHolidayCategories = loadEnabledHolidayCategories(context).map { it.name },
            fullScreenWeatherEffects = loadFullScreenWeatherEffects(context),
            majorWarningsEnabled = loadMajorWarningsEnabled(context),
            everydayAlertsEnabled = loadEverydayAlertsEnabled(context),
            morningSummaryEnabled = loadMorningSummaryEnabled(context),
            morningSummaryHour = loadMorningSummaryHour(context),
            morningSummaryMinute = loadMorningSummaryMinute(context),
            cardOrder = loadCardOrder(context).map { it.name },
            hiddenCards = loadHiddenCards(context).map { it.name },
            tabletLeftCards = tabletLeft.map { it.name },
            tabletRightCards = tabletRight.map { it.name },
            detailTileOrder = loadDetailTileOrder(context).map { it.name },
            hiddenDetailTiles = loadHiddenDetailTiles(context).map { it.name },
            outdoorTileOrder = loadOutdoorTileOrder(context).map { it.name },
            hiddenOutdoorTiles = loadHiddenOutdoorTiles(context).map { it.name },
            layoutLocked = loadLayoutLocked(context),
            layoutPresets = loadLayoutPresets(context),
        )
        return prettyJson.encodeToString(backup)
    }

    fun inspectSettingsBackupJson(rawJson: String): Result<BackupPreview> = runCatching {
        val backup = json.decodeFromString<SettingsBackupDto>(rawJson)
        val tempLabel = if (backup.tempUnit == TempUnit.FAHRENHEIT.name) "°F" else "°C"
        val windLabel = if (backup.windUnit == WindUnit.MPH.name) "mph" else "km/h"
        BackupPreview(
            cityCount = backup.savedLocations.size,
            cityNames = backup.savedLocations.map { it.name },
            tempUnitLabel = tempLabel,
            windUnitLabel = windLabel,
            hiddenCardCount = backup.hiddenCards.size,
            presetCount = backup.layoutPresets.size,
            morningSummaryEnabled = backup.morningSummaryEnabled,
            morningSummaryTimeLabel = formatTime12h(backup.morningSummaryHour, backup.morningSummaryMinute),
        )
    }

    fun importSettingsBackupJson(
        context: Context,
        rawJson: String,
        scope: BackupRestoreScope = BackupRestoreScope.EVERYTHING,
    ): Result<Unit> = runCatching {
        val backup = json.decodeFromString<SettingsBackupDto>(rawJson)
        if (scope == BackupRestoreScope.EVERYTHING || scope == BackupRestoreScope.SETTINGS_ONLY) {
            runCatching { LocationMode.valueOf(backup.locationMode) }.getOrNull()?.let { saveLocationMode(context, it) }
            if (backup.savedLocations.isNotEmpty()) saveLocations(context, backup.savedLocations)
            saveWidgetLocation(context, backup.widgetLocation)
            runCatching { TempUnit.valueOf(backup.tempUnit) }.getOrNull()?.let { saveTempUnit(context, it) }
            runCatching { WindUnit.valueOf(backup.windUnit) }.getOrNull()?.let { saveWindUnit(context, it) }
            saveRefreshIntervalMinutes(context, backup.refreshIntervalMinutes)
            saveWidgetShowClock(context, backup.widgetShowClock)
            saveWidgetTextScale(context, backup.widgetTextScale)
            saveWidgetBgAlpha(context, backup.widgetBgAlpha)
            saveSeasonalDecorEnabled(context, backup.seasonalDecorEnabled)
            val cats = backup.enabledHolidayCategories.mapNotNull { runCatching { HolidayCategory.valueOf(it) }.getOrNull() }.toSet()
            saveEnabledHolidayCategories(context, cats)
            saveFullScreenWeatherEffects(context, backup.fullScreenWeatherEffects)
            saveMajorWarningsEnabled(context, backup.majorWarningsEnabled)
            saveEverydayAlertsEnabled(context, backup.everydayAlertsEnabled)
            saveMorningSummaryEnabled(context, backup.morningSummaryEnabled)
            saveMorningSummaryTime(context, backup.morningSummaryHour, backup.morningSummaryMinute)
        }

        if (scope == BackupRestoreScope.EVERYTHING || scope == BackupRestoreScope.LAYOUT_ONLY) {
            val order = backup.cardOrder.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }
            if (order.isNotEmpty()) saveCardOrder(context, order)
            saveHiddenCards(context, backup.hiddenCards.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }.toSet())

            val tLeft = backup.tabletLeftCards.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }
            val tRight = backup.tabletRightCards.mapNotNull { runCatching { WeatherCardId.valueOf(it) }.getOrNull() }
            if (tLeft.isNotEmpty() || tRight.isNotEmpty()) saveTabletColumns(context, tLeft, tRight)

            val dOrder = backup.detailTileOrder.mapNotNull { runCatching { DetailTileId.valueOf(it) }.getOrNull() }
            if (dOrder.isNotEmpty()) saveDetailTileOrder(context, dOrder)
            saveHiddenDetailTiles(context, backup.hiddenDetailTiles.mapNotNull { runCatching { DetailTileId.valueOf(it) }.getOrNull() }.toSet())

            val oOrder = backup.outdoorTileOrder.mapNotNull { runCatching { OutdoorTileId.valueOf(it) }.getOrNull() }
            if (oOrder.isNotEmpty()) saveOutdoorTileOrder(context, oOrder)
            saveHiddenOutdoorTiles(context, backup.hiddenOutdoorTiles.mapNotNull { runCatching { OutdoorTileId.valueOf(it) }.getOrNull() }.toSet())

            saveLayoutLocked(context, backup.layoutLocked)
            if (backup.layoutPresets.isNotEmpty()) saveLayoutPresets(context, backup.layoutPresets)
        }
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

@Serializable
private data class SettingsBackupDto(
    val formatVersion: Int = 1,
    val locationMode: String = LocationMode.AUTOMATIC.name,
    val savedLocations: List<SavedLocation> = emptyList(),
    val widgetLocation: SavedLocation? = null,
    val tempUnit: String = TempUnit.CELSIUS.name,
    val windUnit: String = WindUnit.KMH.name,
    val refreshIntervalMinutes: Int = 30,
    val widgetShowClock: Boolean = true,
    val widgetTextScale: Float = 1.0f,
    val widgetBgAlpha: Float = 0.0f,
    val seasonalDecorEnabled: Boolean = true,
    val enabledHolidayCategories: List<String> = emptyList(),
    val fullScreenWeatherEffects: Boolean = false,
    val majorWarningsEnabled: Boolean = false,
    val everydayAlertsEnabled: Boolean = false,
    val morningSummaryEnabled: Boolean = false,
    val morningSummaryHour: Int = 7,
    val morningSummaryMinute: Int = 30,
    val cardOrder: List<String> = emptyList(),
    val hiddenCards: List<String> = emptyList(),
    val tabletLeftCards: List<String> = emptyList(),
    val tabletRightCards: List<String> = emptyList(),
    val detailTileOrder: List<String> = emptyList(),
    val hiddenDetailTiles: List<String> = emptyList(),
    val outdoorTileOrder: List<String> = emptyList(),
    val hiddenOutdoorTiles: List<String> = emptyList(),
    val layoutLocked: Boolean = true,
    val layoutPresets: List<LayoutPreset> = emptyList(),
)
