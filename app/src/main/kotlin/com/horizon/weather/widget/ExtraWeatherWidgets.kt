package com.horizon.weather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.horizon.weather.MainActivity
import com.horizon.weather.R
import com.horizon.weather.data.WeatherPreferences
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.formatTemp
import com.horizon.weather.model.formatVisibility
import com.horizon.weather.model.formatWind
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Widget 7: Material You Organic Pebble (2x2)
 * Adapts to Android 12+ wallpaper colors with bold temperature & crisp weather icon.
 */
class MaterialPebbleWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            val minH = appWidgetManager.getAppWidgetOptions(id)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            appWidgetManager.updateAppWidget(id, buildMaterialPebbleViews(context, minH))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val minH = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
        appWidgetManager.updateAppWidget(appWidgetId, buildMaterialPebbleViews(context, minH))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, MaterialPebbleWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            ids.forEach { id ->
                val minH = mgr.getAppWidgetOptions(id)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                mgr.updateAppWidget(id, buildMaterialPebbleViews(context, minH))
            }
        }
    }
}

/**
 * Widget 8: Frosted Glass Full Dashboard (4x4)
 * Sun/daylight pill, rain chance pill, humidity/wind row, and 7-day vertical capsules.
 */
class FrostedGlassDashboardWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildFrostedDashboardViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildFrostedDashboardViews(context))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, FrostedGlassDashboardWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildFrostedDashboardViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

/**
 * Widget 9: Dark Translucent Pro Dashboard (4x3)
 * Live clock, center wind compass dial, pressure/visibility/humidity telemetry & 4-day strip.
 */
class ProCompassWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildProCompassViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildProCompassViews(context))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ProCompassWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildProCompassViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

/**
 * Widget 10: Classic Slate Clock & 5-Day Forecast (4x2)
 * Translucent blue-slate glass card with big center icon, live clock, wind & 5-day strip.
 */
class ClassicSlateWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildClassicSlateViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildClassicSlateViews(context))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ClassicSlateWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildClassicSlateViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

private fun launchAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun WeatherCondition.toExtraIconRes(isDay: Boolean = true): Int = when (this) {
    WeatherCondition.SUNNY -> if (isDay) R.drawable.ic_wx_sunny else R.drawable.ic_wx_night
    WeatherCondition.PARTLY_CLOUDY, WeatherCondition.MOSTLY_CLOUDY, WeatherCondition.OVERCAST -> if (isDay) R.drawable.ic_wx_cloudy else R.drawable.ic_wx_cloudy_night
    WeatherCondition.GOLDEN_HOUR -> R.drawable.ic_wx_sunset
    WeatherCondition.DRIZZLE, WeatherCondition.LIGHT_RAIN, WeatherCondition.RAINY, WeatherCondition.SLEET -> R.drawable.ic_wx_rain
    WeatherCondition.THUNDERSTORM, WeatherCondition.HAIL -> R.drawable.ic_wx_storm
    WeatherCondition.SNOWY, WeatherCondition.HEAVY_SNOW -> R.drawable.ic_wx_snow
    WeatherCondition.FOGGY -> R.drawable.ic_wx_fog
    WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_wx_night
}

private fun buildMaterialPebbleViews(context: Context, minHeightDp: Int = 110): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val views = RemoteViews(context.packageName, R.layout.widget_material_pebble)

    val baseTempSp = if (minHeightDp < 95) 34f else 52f
    views.setOnClickPendingIntent(R.id.pebble_root, launchAppPendingIntent(context, 107))
    views.setTextViewText(R.id.pebble_temp, "${snapshot.tempC.formatTemp(unit)}°")
    views.setTextViewTextSize(R.id.pebble_temp, TypedValue.COMPLEX_UNIT_SP, baseTempSp * scale)
    views.setImageViewResource(R.id.pebble_icon, snapshot.condition.toExtraIconRes(isDay = snapshot.isDay))
    return views
}

private fun buildFrostedDashboardViews(context: Context): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val views = RemoteViews(context.packageName, R.layout.widget_frosted_dashboard)

    views.setOnClickPendingIntent(R.id.frosted_root, launchAppPendingIntent(context, 108))
    views.setViewVisibility(R.id.frosted_clock, if (showClock) View.VISIBLE else View.GONE)

    views.setImageViewResource(R.id.frosted_icon, snapshot.condition.toExtraIconRes(isDay = snapshot.isDay))
    views.setTextViewText(
        R.id.frosted_condition_temp,
        "${snapshot.condition.shortLabel} ${snapshot.tempC.formatTemp(unit)}${unit.symbol}",
    )
    views.setTextViewText(R.id.frosted_location, snapshot.locationName)

    val daylight = computeDaylightLabel(snapshot.sunriseLabel, snapshot.sunsetLabel)
    val sunPillText = if (daylight != null) {
        "↑ ${snapshot.sunriseLabel}  •  $daylight  •  ↓ ${snapshot.sunsetLabel}"
    } else {
        "↑ ${snapshot.sunriseLabel}  •  ↓ ${snapshot.sunsetLabel}"
    }
    views.setTextViewText(R.id.frosted_sun_pill, sunPillText)

    val rainChance = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset }?.precipChance ?: 0
    views.setTextViewText(R.id.frosted_rain_pill, "Rain $rainChance%")
    views.setTextViewText(R.id.frosted_humidity, "Humidity ${snapshot.humidity}%")
    views.setTextViewText(R.id.frosted_wind, "Wind ${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}")

    views.setTextViewTextSize(R.id.frosted_condition_temp, TypedValue.COMPLEX_UNIT_SP, 18f * scale)
    views.setTextViewTextSize(R.id.frosted_location, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    views.setTextViewTextSize(R.id.frosted_sun_pill, TypedValue.COMPLEX_UNIT_SP, 10.5f * scale)
    views.setTextViewTextSize(R.id.frosted_rain_pill, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    views.setTextViewTextSize(R.id.frosted_humidity, TypedValue.COMPLEX_UNIT_SP, 11f * scale)
    views.setTextViewTextSize(R.id.frosted_wind, TypedValue.COMPLEX_UNIT_SP, 11f * scale)

    val dayIds = listOf(
        listOf(R.id.fd0_name, R.id.fd0_icon, R.id.fd0_hi, R.id.fd0_lo),
        listOf(R.id.fd1_name, R.id.fd1_icon, R.id.fd1_hi, R.id.fd1_lo),
        listOf(R.id.fd2_name, R.id.fd2_icon, R.id.fd2_hi, R.id.fd2_lo),
        listOf(R.id.fd3_name, R.id.fd3_icon, R.id.fd3_hi, R.id.fd3_lo),
        listOf(R.id.fd4_name, R.id.fd4_icon, R.id.fd4_hi, R.id.fd4_lo),
        listOf(R.id.fd5_name, R.id.fd5_icon, R.id.fd5_hi, R.id.fd5_lo),
        listOf(R.id.fd6_name, R.id.fd6_icon, R.id.fd6_hi, R.id.fd6_lo),
    )
    snapshot.daily.take(7).forEachIndexed { idx, day ->
        val ids = dayIds[idx]
        val label = if (idx == 0) "Today" else day.dayLabel.take(3)
        views.setTextViewText(ids[0], label)
        views.setImageViewResource(ids[1], day.condition.toExtraIconRes())
        views.setTextViewText(ids[2], "${day.highC.formatTemp(unit)}°")
        views.setTextViewText(ids[3], "${day.lowC.formatTemp(unit)}°")
        views.setTextViewTextSize(ids[0], TypedValue.COMPLEX_UNIT_SP, 9f * scale)
        views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, 10f * scale)
        views.setTextViewTextSize(ids[3], TypedValue.COMPLEX_UNIT_SP, 9f * scale)
    }
    return views
}

private fun buildProCompassViews(context: Context): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val views = RemoteViews(context.packageName, R.layout.widget_pro_compass)

    views.setOnClickPendingIntent(R.id.pro_root, launchAppPendingIntent(context, 109))
    views.setViewVisibility(R.id.pro_clock, if (showClock) View.VISIBLE else View.GONE)

    views.setTextViewText(R.id.pro_temp, "${snapshot.tempC.formatTemp(unit)}${unit.symbol}")
    views.setImageViewResource(R.id.pro_icon, snapshot.condition.toExtraIconRes(isDay = snapshot.isDay))
    views.setTextViewText(R.id.pro_condition, snapshot.condition.shortLabel)
    views.setTextViewText(R.id.pro_feels, "Feels like ${snapshot.feelsLikeC.formatTemp(unit)}°")
    views.setTextViewText(
        R.id.pro_minmax,
        "Min ${snapshot.lowC.formatTemp(unit)}°  |  Max ${snapshot.highC.formatTemp(unit)}°",
    )
    views.setTextViewText(R.id.pro_location, snapshot.locationName)

    val rainChance = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset }?.precipChance ?: 0
    views.setTextViewText(R.id.pro_precip_pct, "$rainChance%")
    views.setTextViewText(R.id.pro_pressure, "${snapshot.pressureHpa} hPa")
    views.setTextViewText(R.id.pro_wind_dir, snapshot.windCompass)
    views.setTextViewText(R.id.pro_wind_spd, "${snapshot.windKmh.formatWind(windUnit)}")
    views.setTextViewText(R.id.pro_wind_unit, windUnit.speedLabel)
    views.setTextViewText(R.id.pro_humidity, "${snapshot.humidity}%")
    views.setTextViewText(R.id.pro_visibility, "${snapshot.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel}")

    views.setTextViewTextSize(R.id.pro_temp, TypedValue.COMPLEX_UNIT_SP, 30f * scale)
    views.setTextViewTextSize(R.id.pro_clock, TypedValue.COMPLEX_UNIT_SP, 26f * scale)
    views.setTextViewTextSize(R.id.pro_condition, TypedValue.COMPLEX_UNIT_SP, 13f * scale)
    views.setTextViewTextSize(R.id.pro_location, TypedValue.COMPLEX_UNIT_SP, 12f * scale)

    val dayIds = listOf(
        listOf(R.id.pd0_icon, R.id.pd0_name, R.id.pd0_temps),
        listOf(R.id.pd1_icon, R.id.pd1_name, R.id.pd1_temps),
        listOf(R.id.pd2_icon, R.id.pd2_name, R.id.pd2_temps),
        listOf(R.id.pd3_icon, R.id.pd3_name, R.id.pd3_temps),
    )
    snapshot.daily.take(4).forEachIndexed { idx, day ->
        val ids = dayIds[idx]
        val label = if (idx == 0) "TODAY" else day.dayLabel.take(3)
        views.setImageViewResource(ids[0], day.condition.toExtraIconRes())
        views.setTextViewText(ids[1], label)
        views.setTextViewText(ids[2], "${day.lowC.formatTemp(unit)}° | ${day.highC.formatTemp(unit)}°")
        views.setTextViewTextSize(ids[1], TypedValue.COMPLEX_UNIT_SP, 9f * scale)
        views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    }
    return views
}

private fun buildClassicSlateViews(context: Context): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val views = RemoteViews(context.packageName, R.layout.widget_classic_slate)

    views.setOnClickPendingIntent(R.id.slate_root, launchAppPendingIntent(context, 110))
    views.setViewVisibility(R.id.slate_clock, if (showClock) View.VISIBLE else View.GONE)

    views.setTextViewText(R.id.slate_location, "${snapshot.locationName} ›")
    views.setTextViewText(R.id.slate_temp, "${snapshot.tempC.formatTemp(unit)}${unit.symbol}")
    views.setTextViewText(
        R.id.slate_cond_range,
        "${snapshot.condition.shortLabel} ${snapshot.lowC.formatTemp(unit)}°/${snapshot.highC.formatTemp(unit)}°",
    )
    views.setTextViewText(R.id.slate_wind, "Wind: ${snapshot.windCompass}, ${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}")
    views.setImageViewResource(R.id.slate_icon, snapshot.condition.toExtraIconRes(isDay = snapshot.isDay))

    views.setTextViewTextSize(R.id.slate_location, TypedValue.COMPLEX_UNIT_SP, 13f * scale)
    views.setTextViewTextSize(R.id.slate_temp, TypedValue.COMPLEX_UNIT_SP, 26f * scale)
    views.setTextViewTextSize(R.id.slate_clock, TypedValue.COMPLEX_UNIT_SP, 28f * scale)

    val dayIds = listOf(
        listOf(R.id.sd0_name, R.id.sd0_icon, R.id.sd0_range),
        listOf(R.id.sd1_name, R.id.sd1_icon, R.id.sd1_range),
        listOf(R.id.sd2_name, R.id.sd2_icon, R.id.sd2_range),
        listOf(R.id.sd3_name, R.id.sd3_icon, R.id.sd3_range),
        listOf(R.id.sd4_name, R.id.sd4_icon, R.id.sd4_range),
    )
    snapshot.daily.take(5).forEachIndexed { idx, day ->
        val ids = dayIds[idx]
        val label = if (idx == 0) "Today" else "${day.dayLabel.take(3)}."
        views.setTextViewText(ids[0], label)
        views.setImageViewResource(ids[1], day.condition.toExtraIconRes())
        views.setTextViewText(ids[2], "${day.lowC.formatTemp(unit)}°/${day.highC.formatTemp(unit)}°")
        views.setTextViewTextSize(ids[0], TypedValue.COMPLEX_UNIT_SP, 10f * scale)
        views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    }
    return views
}

private fun computeDaylightLabel(sunrise: String, sunset: String): String? = runCatching {
    val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    val start = LocalTime.parse(sunrise.trim().uppercase(Locale.US), fmt)
    val end = LocalTime.parse(sunset.trim().uppercase(Locale.US), fmt)
    val mins = Duration.between(start, end).toMinutes()
    if (mins <= 0) null else "${mins / 60}h ${mins % 60}m"
}.getOrNull()

/**
 * Widget 11: Tablet Transparent Wide (8x2)
 * Balanced 3-column horizontal layout built for wide 10-column tablet grids (no empty middle gap).
 */
class TabletTransparentWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildTabletTransparentViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildTabletTransparentViews(context))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TabletTransparentWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildTabletTransparentViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

/**
 * Widget 12: Tablet Glass Dashboard (8x3)
 * Wide frosted hero + sun/telemetry pills + spacious 7-day vertical capsules for tablets.
 */
class TabletGlassWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildTabletGlassViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildTabletGlassViews(context))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TabletGlassWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildTabletGlassViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

private fun buildTabletTransparentViews(context: Context): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val bgAlpha = WeatherPreferences.loadWidgetBgAlpha(context)
    val views = RemoteViews(context.packageName, R.layout.widget_tablet_transparent)

    views.setInt(R.id.tab_trans_root, "setBackgroundResource", widgetScrimResFor(bgAlpha))

    views.setOnClickPendingIntent(R.id.tab_trans_root, launchAppPendingIntent(context, 111))
    views.setViewVisibility(R.id.tab_trans_clock, if (showClock) View.VISIBLE else View.GONE)

    val locale = Locale.getDefault()
    val shortDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM", locale))
    val rainChance = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset }?.precipChance ?: 0

    views.setTextViewText(R.id.tab_trans_location, "➤ ${snapshot.locationName}")
    views.setTextViewText(R.id.tab_trans_date_cond, "$shortDate  •  ${snapshot.condition.label}")
    views.setImageViewResource(R.id.tab_trans_icon, snapshot.condition.toExtraIconRes(isDay = snapshot.isDay))
    views.setTextViewText(R.id.tab_trans_temp, "${snapshot.tempC.formatTemp(unit)}°")
    views.setTextViewText(
        R.id.tab_trans_details,
        "Feels ${snapshot.feelsLikeC.formatTemp(unit)}°  •  Wind ${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel} ${snapshot.windCompass}  •  Rain $rainChance%",
    )
    views.setTextViewText(R.id.tab_trans_sun, "↑ ${snapshot.sunriseLabel}   ↓ ${snapshot.sunsetLabel}")

    views.setTextViewTextSize(R.id.tab_trans_clock, TypedValue.COMPLEX_UNIT_SP, 44f * scale)
    views.setTextViewTextSize(R.id.tab_trans_location, TypedValue.COMPLEX_UNIT_SP, 16f * scale)
    views.setTextViewTextSize(R.id.tab_trans_date_cond, TypedValue.COMPLEX_UNIT_SP, 13f * scale)
    views.setTextViewTextSize(R.id.tab_trans_temp, TypedValue.COMPLEX_UNIT_SP, 44f * scale)
    views.setTextViewTextSize(R.id.tab_trans_details, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    views.setTextViewTextSize(R.id.tab_trans_sun, TypedValue.COMPLEX_UNIT_SP, 12f * scale)

    val dayIds = listOf(
        listOf(R.id.ttd0_name, R.id.ttd0_icon, R.id.ttd0_hi, R.id.ttd0_lo),
        listOf(R.id.ttd1_name, R.id.ttd1_icon, R.id.ttd1_hi, R.id.ttd1_lo),
        listOf(R.id.ttd2_name, R.id.ttd2_icon, R.id.ttd2_hi, R.id.ttd2_lo),
        listOf(R.id.ttd3_name, R.id.ttd3_icon, R.id.ttd3_hi, R.id.ttd3_lo),
        listOf(R.id.ttd4_name, R.id.ttd4_icon, R.id.ttd4_hi, R.id.ttd4_lo),
    )
    val todayShort = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.SHORT, locale).uppercase(locale)
    snapshot.daily.take(5).forEachIndexed { idx, day ->
        val ids = dayIds[idx]
        val label = if (day.dayLabel.equals("Today", ignoreCase = true)) todayShort else day.dayLabel.uppercase(locale).take(3)
        views.setTextViewText(ids[0], label)
        views.setImageViewResource(ids[1], day.condition.toExtraIconRes())
        views.setTextViewText(ids[2], "${day.highC.formatTemp(unit)}°")
        views.setTextViewText(ids[3], "${day.lowC.formatTemp(unit)}°")
        views.setTextViewTextSize(ids[0], TypedValue.COMPLEX_UNIT_SP, 11f * scale)
        views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, 13f * scale)
        views.setTextViewTextSize(ids[3], TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    }
    return views
}

private fun buildTabletGlassViews(context: Context): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val views = RemoteViews(context.packageName, R.layout.widget_tablet_glass)

    views.setOnClickPendingIntent(R.id.tab_glass_root, launchAppPendingIntent(context, 112))
    views.setViewVisibility(R.id.tab_glass_clock, if (showClock) View.VISIBLE else View.GONE)

    views.setImageViewResource(R.id.tab_glass_icon, snapshot.condition.toExtraIconRes(isDay = snapshot.isDay))
    views.setTextViewText(
        R.id.tab_glass_temp_cond,
        "${snapshot.tempC.formatTemp(unit)}${unit.symbol}  ${snapshot.condition.label}",
    )
    views.setTextViewText(R.id.tab_glass_location, snapshot.locationName)

    val daylight = computeDaylightLabel(snapshot.sunriseLabel, snapshot.sunsetLabel)
    val sunPillText = if (daylight != null) {
        "↑ ${snapshot.sunriseLabel}  •  $daylight  •  ↓ ${snapshot.sunsetLabel}"
    } else {
        "↑ ${snapshot.sunriseLabel}  •  ↓ ${snapshot.sunsetLabel}"
    }
    views.setTextViewText(R.id.tab_glass_sun_pill, sunPillText)

    val rainChance = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset }?.precipChance ?: 0
    views.setTextViewText(R.id.tab_glass_rain, "$rainChance%")
    views.setTextViewText(R.id.tab_glass_wind, "${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel} ${snapshot.windCompass}")
    views.setTextViewText(R.id.tab_glass_humidity, "${snapshot.humidity}%")
    views.setTextViewText(R.id.tab_glass_pressure, "${snapshot.pressureHpa}")

    views.setTextViewTextSize(R.id.tab_glass_temp_cond, TypedValue.COMPLEX_UNIT_SP, 24f * scale)
    views.setTextViewTextSize(R.id.tab_glass_location, TypedValue.COMPLEX_UNIT_SP, 13f * scale)
    views.setTextViewTextSize(R.id.tab_glass_sun_pill, TypedValue.COMPLEX_UNIT_SP, 12f * scale)

    val dayIds = listOf(
        listOf(R.id.tgd0_name, R.id.tgd0_icon, R.id.tgd0_hi, R.id.tgd0_lo),
        listOf(R.id.tgd1_name, R.id.tgd1_icon, R.id.tgd1_hi, R.id.tgd1_lo),
        listOf(R.id.tgd2_name, R.id.tgd2_icon, R.id.tgd2_hi, R.id.tgd2_lo),
        listOf(R.id.tgd3_name, R.id.tgd3_icon, R.id.tgd3_hi, R.id.tgd3_lo),
        listOf(R.id.tgd4_name, R.id.tgd4_icon, R.id.tgd4_hi, R.id.tgd4_lo),
        listOf(R.id.tgd5_name, R.id.tgd5_icon, R.id.tgd5_hi, R.id.tgd5_lo),
        listOf(R.id.tgd6_name, R.id.tgd6_icon, R.id.tgd6_hi, R.id.tgd6_lo),
    )
    snapshot.daily.take(7).forEachIndexed { idx, day ->
        val ids = dayIds[idx]
        val label = if (idx == 0) "Today" else day.dayLabel.take(3)
        views.setTextViewText(ids[0], label)
        views.setImageViewResource(ids[1], day.condition.toExtraIconRes())
        views.setTextViewText(ids[2], "${day.highC.formatTemp(unit)}°")
        views.setTextViewText(ids[3], "${day.lowC.formatTemp(unit)}°")
        views.setTextViewTextSize(ids[0], TypedValue.COMPLEX_UNIT_SP, 12f * scale)
        views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, 14f * scale)
        views.setTextViewTextSize(ids[3], TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    }
    return views
}
