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
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.horizon.weather.MainActivity
import com.horizon.weather.R
import com.horizon.weather.data.WeatherPreferences
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.formatTemp
import com.horizon.weather.model.formatWind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val WIDGET_REVISION_KEY = longPreferencesKey("widget_revision")

suspend fun updateAllHorizonWidgets(context: Context) {
    val widgets: List<GlanceAppWidget> = listOf(
        HorizonWeatherWidget(),
        MinimalPillWidget(),
        RadarAlertsWidget(),
    )
    val manager = GlanceAppWidgetManager(context)
    val rev = System.currentTimeMillis()
    widgets.forEach { widget ->
        runCatching {
            val ids = manager.getGlanceIds(widget::class.java)
            ids.forEach { id ->
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[WIDGET_REVISION_KEY] = rev
                    }
                }
                widget.update(context, id)
            }
        }
    }
    runCatching { ClockWeatherWidgetReceiver.updateAll(context) }
    runCatching { TransparentForecastWidgetReceiver.updateAll(context) }
    runCatching { TransparentCompactWidgetReceiver.updateAll(context) }
    runCatching { MaterialPebbleWidgetReceiver.updateAll(context) }
    runCatching { FrostedGlassDashboardWidgetReceiver.updateAll(context) }
    runCatching { ProCompassWidgetReceiver.updateAll(context) }
    runCatching { ClassicSlateWidgetReceiver.updateAll(context) }
    runCatching { TabletTransparentWidgetReceiver.updateAll(context) }
    runCatching { TabletGlassWidgetReceiver.updateAll(context) }
}

internal fun widgetScrimResFor(alpha: Float): Int = when {
    alpha >= 0.70f -> R.drawable.bg_widget_scrim_75
    alpha >= 0.45f -> R.drawable.bg_widget_scrim_50
    alpha >= 0.15f -> R.drawable.bg_widget_scrim_25
    else -> android.R.color.transparent
}

private fun WeatherCondition.toIconRes(isDay: Boolean = true): Int = when (this) {
    WeatherCondition.SUNNY -> if (isDay) R.drawable.ic_wx_sunny else R.drawable.ic_wx_night
    WeatherCondition.PARTLY_CLOUDY, WeatherCondition.MOSTLY_CLOUDY, WeatherCondition.OVERCAST -> if (isDay) R.drawable.ic_wx_cloudy else R.drawable.ic_wx_cloudy_night
    WeatherCondition.GOLDEN_HOUR -> R.drawable.ic_wx_sunset
    WeatherCondition.DRIZZLE, WeatherCondition.LIGHT_RAIN, WeatherCondition.RAINY, WeatherCondition.SLEET -> R.drawable.ic_wx_rain
    WeatherCondition.THUNDERSTORM, WeatherCondition.HAIL -> R.drawable.ic_wx_storm
    WeatherCondition.SNOWY, WeatherCondition.HEAVY_SNOW -> R.drawable.ic_wx_snow
    WeatherCondition.FOGGY -> R.drawable.ic_wx_fog
    WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_wx_night
}

private fun WeatherCondition.toCardBgRes(): Int = when (this) {
    WeatherCondition.PARTLY_CLOUDY, WeatherCondition.MOSTLY_CLOUDY, WeatherCondition.OVERCAST -> R.drawable.widget_bg_cloudy
    WeatherCondition.SUNNY -> R.drawable.widget_bg_sunny
    WeatherCondition.GOLDEN_HOUR -> R.drawable.widget_bg_sunset
    WeatherCondition.DRIZZLE, WeatherCondition.LIGHT_RAIN, WeatherCondition.RAINY, WeatherCondition.SLEET -> R.drawable.widget_bg_rainy
    WeatherCondition.THUNDERSTORM, WeatherCondition.HAIL -> R.drawable.widget_bg_storm
    WeatherCondition.SNOWY, WeatherCondition.HEAVY_SNOW -> R.drawable.widget_bg_snowy
    WeatherCondition.FOGGY -> R.drawable.widget_bg_foggy
    WeatherCondition.CLEAR_NIGHT -> R.drawable.widget_bg_night
}

/**
 * Widget 2: Minimal Frosted Pill (4x1 / 2x2)
 */
class MinimalPillWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            val scale = WeatherPreferences.loadWidgetTextScale(ctx)
            GlanceTheme {
                MinimalPillContent(snapshot, unit, scale, rev)
            }
        }
    }

    @Composable
    private fun MinimalPillContent(snapshot: WeatherSnapshot, unit: TempUnit, scale: Float, @Suppress("UNUSED_PARAMETER") rev: Long) {
        val white = ColorProvider(Color.White)
        val muted = ColorProvider(Color(0xCCFFFFFF))
        val rainChance = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset }?.precipChance ?: 0

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_pill_frosted))
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(snapshot.condition.toIconRes(isDay = snapshot.isDay)),
                contentDescription = snapshot.condition.label,
                modifier = GlanceModifier.width((34f * scale).dp).height((34f * scale).dp),
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Text(
                text = "${snapshot.tempC.formatTemp(unit)}°",
                style = TextStyle(color = white, fontSize = (30f * scale).sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.width(12.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = snapshot.locationName,
                    style = TextStyle(color = white, fontSize = (14f * scale).sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = "↑${snapshot.highC.formatTemp(unit)}°  ↓${snapshot.lowC.formatTemp(unit)}°",
                    style = TextStyle(color = muted, fontSize = (11f * scale).sp),
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                Text(text = "💧", style = TextStyle(fontSize = (13f * scale).sp))
                Text(
                    text = "$rainChance%",
                    style = TextStyle(color = ColorProvider(Color(0xFFB3E5FC)), fontSize = (12f * scale).sp, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

class MinimalPillWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MinimalPillWidget()
}

/**
 * Widget 3: Editorial Clock + Weather (4x2) — Native AppWidgetProvider + TextClock
 * Live ticking clock that updates every minute and respects system 12/24h format & locale.
 */
class ClockWeatherWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildClockWeatherRemoteViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildClockWeatherRemoteViews(context))
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ClockWeatherWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildClockWeatherRemoteViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

private fun buildClockWeatherRemoteViews(context: Context): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val views = RemoteViews(context.packageName, R.layout.widget_clock_weather_live)

    val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        103,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.clock_wx_root, pendingIntent)

    views.setViewVisibility(R.id.clock_wx_time, if (showClock) View.VISIBLE else View.GONE)
    views.setViewVisibility(R.id.clock_wx_condition_alt, if (showClock) View.GONE else View.VISIBLE)
    views.setTextViewText(R.id.clock_wx_condition_alt, snapshot.condition.label)
    views.setTextViewText(R.id.clock_wx_location, snapshot.locationName)
    views.setTextViewText(R.id.clock_wx_temp, "${snapshot.tempC.formatTemp(unit)}°")
    views.setTextViewText(R.id.clock_wx_sunset, "Sunset ${snapshot.sunsetLabel}")
    views.setTextViewText(R.id.clock_wx_aqi, "${snapshot.aqiLabel} AQI")
    views.setInt(R.id.clock_wx_card, "setBackgroundResource", snapshot.condition.toCardBgRes())

    views.setTextViewTextSize(R.id.clock_wx_time, TypedValue.COMPLEX_UNIT_SP, 36f * scale)
    views.setTextViewTextSize(R.id.clock_wx_condition_alt, TypedValue.COMPLEX_UNIT_SP, 18f * scale)
    views.setTextViewTextSize(R.id.clock_wx_date, TypedValue.COMPLEX_UNIT_SP, 13f * scale)
    views.setTextViewTextSize(R.id.clock_wx_location, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    views.setTextViewTextSize(R.id.clock_wx_temp, TypedValue.COMPLEX_UNIT_SP, 30f * scale)
    views.setTextViewTextSize(R.id.clock_wx_sunset, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    views.setTextViewTextSize(R.id.clock_wx_aqi, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    return views
}

/**
 * Widget 4: Split Radar & Alerts (4x2)
 */
class RadarAlertsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            GlanceTheme {
                RadarAlertsContent(snapshot, unit, rev)
            }
        }
    }

    @Composable
    private fun RadarAlertsContent(snapshot: WeatherSnapshot, unit: TempUnit, @Suppress("UNUSED_PARAMETER") rev: Long) {
        val white = ColorProvider(Color.White)
        val muted = ColorProvider(Color(0xCCFFFFFF))

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_bg_radar_card))
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = "${snapshot.tempC.formatTemp(unit)}°",
                    style = TextStyle(color = white, fontSize = 32.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${snapshot.locationName} • ${snapshot.condition.shortLabel}",
                    style = TextStyle(color = muted, fontSize = 11.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))

                val badgeText = snapshot.alert?.severity?.label ?: "Pollen: ${snapshot.pollenLevel}"
                val badgeBg = if (snapshot.alert != null) R.drawable.widget_badge_alert else R.drawable.widget_badge_aqi
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(badgeBg))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (snapshot.alert != null) "⚠ $badgeText" else badgeText,
                        style = TextStyle(color = ColorProvider(Color(0xFF1A1400)), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = "💨 ${snapshot.windKmh} km/h ${snapshot.windCompass}  •  🌿 ${snapshot.pollen.grassLevel}",
                    style = TextStyle(color = muted, fontSize = 10.sp),
                    maxLines = 1,
                )
            }

            Spacer(modifier = GlanceModifier.width(10.dp))

            Image(
                provider = ImageProvider(R.drawable.widget_radar_tile),
                contentDescription = "Weather radar",
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .width(136.dp)
                    .fillMaxHeight(),
            )
        }
    }
}

class RadarAlertsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RadarAlertsWidget()
}

/**
 * Widget 5: Transparent Full-Info Forecast (4x3) — Native AppWidgetProvider + TextClock
 * Instant rendering on Pixel Launcher, truly transparent background, live ticking clock.
 */
class TransparentForecastWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildTransparentRemoteViews(context, includeDaily = true)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
        refreshWidgetIfStaleAsync(this, context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val views = buildTransparentRemoteViews(context, includeDaily = true)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TransparentForecastWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildTransparentRemoteViews(context, includeDaily = true)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

/**
 * Widget 6: Transparent Compact (4x2) — Native AppWidgetProvider + TextClock
 * Instant rendering on Pixel Launcher, truly transparent background, live ticking clock.
 */
class TransparentCompactWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildTransparentRemoteViews(context, includeDaily = false)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
        refreshWidgetIfStaleAsync(this, context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val views = buildTransparentRemoteViews(context, includeDaily = false)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TransparentCompactWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            val views = buildTransparentRemoteViews(context, includeDaily = false)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }
    }
}

private fun buildTransparentRemoteViews(context: Context, includeDaily: Boolean): RemoteViews {
    val snapshot = WeatherPreferences.loadWidgetSnapshot(context)
    val unit = WeatherPreferences.loadTempUnit(context)
    val windUnit = WeatherPreferences.loadWindUnit(context)
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val bgAlpha = WeatherPreferences.loadWidgetBgAlpha(context)
    val layoutId = if (includeDaily) {
        R.layout.widget_transparent_forecast_live
    } else {
        R.layout.widget_transparent_compact_live
    }
    val views = RemoteViews(context.packageName, layoutId)
    views.setInt(R.id.widget_root, "setBackgroundResource", widgetScrimResFor(bgAlpha))

    val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        if (includeDaily) 105 else 106,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

    // Tapping the weather icon triggers an immediate background refresh
    val refreshIntent = Intent(context, WidgetSystemEventsReceiver::class.java).apply {
        action = WidgetSystemEventsReceiver.ACTION_REFRESH_WIDGET
    }
    val refreshPendingIntent = PendingIntent.getBroadcast(
        context,
        if (includeDaily) 205 else 206,
        refreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.widget_icon, refreshPendingIntent)

    // Clock visibility & dynamic text sizing
    views.setViewVisibility(R.id.widget_clock, if (showClock) View.VISIBLE else View.GONE)
    views.setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_SP, 32f * scale)
    views.setTextViewTextSize(R.id.widget_location, TypedValue.COMPLEX_UNIT_SP, 13f * scale)
    views.setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_SP, 11f * scale)
    views.setTextViewTextSize(R.id.widget_condition, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    views.setTextViewTextSize(R.id.widget_wind, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    views.setTextViewTextSize(R.id.widget_rain, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    views.setTextViewTextSize(R.id.widget_temp, TypedValue.COMPLEX_UNIT_SP, 26f * scale)
    views.setTextViewTextSize(R.id.widget_sun, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    views.setTextViewTextSize(R.id.widget_feels, TypedValue.COMPLEX_UNIT_SP, 11f * scale)

    val locale = Locale.getDefault()
    val dateText = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
    val currentHour = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset }
    val rainChance = currentHour?.precipChance ?: 0
    val rainMm = currentHour?.precipMm ?: 0f

    views.setTextViewText(R.id.widget_location, "➤ ${snapshot.locationName}")
    views.setTextViewText(R.id.widget_date, dateText)
    views.setTextViewText(R.id.widget_condition, snapshot.condition.label)
    views.setTextViewText(
        R.id.widget_wind,
        "💨 ${snapshot.windCompass}\n${snapshot.windKmh.formatWind(windUnit)}–${snapshot.windGustsKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
    )
    views.setTextViewText(R.id.widget_rain, "☂ $rainChance%\n${String.format(locale, "%.1f mm", rainMm)}")
    views.setImageViewResource(R.id.widget_icon, snapshot.condition.toIconRes(isDay = snapshot.isDay))
    views.setTextViewText(R.id.widget_temp, "${snapshot.tempC.formatTemp(unit)}°")
    views.setTextViewText(R.id.widget_sun, "↑ ${snapshot.sunriseLabel}\n↓ ${snapshot.sunsetLabel}")
    views.setTextViewText(R.id.widget_feels, "Feels like ${snapshot.feelsLikeC.formatTemp(unit)}°")

    if (includeDaily) {
        val dayIds = listOf(
            listOf(R.id.d0_name, R.id.d0_icon, R.id.d0_high, R.id.d0_low),
            listOf(R.id.d1_name, R.id.d1_icon, R.id.d1_high, R.id.d1_low),
            listOf(R.id.d2_name, R.id.d2_icon, R.id.d2_high, R.id.d2_low),
            listOf(R.id.d3_name, R.id.d3_icon, R.id.d3_high, R.id.d3_low),
            listOf(R.id.d4_name, R.id.d4_icon, R.id.d4_high, R.id.d4_low),
            listOf(R.id.d5_name, R.id.d5_icon, R.id.d5_high, R.id.d5_low),
        )
        val todayShort = java.time.LocalDate.now().dayOfWeek.getDisplayName(
            java.time.format.TextStyle.SHORT,
            locale,
        ).uppercase(locale)
        snapshot.daily.take(6).forEachIndexed { idx, day ->
            val ids = dayIds[idx]
            val label = if (day.dayLabel.equals("Today", ignoreCase = true)) {
                todayShort
            } else {
                day.dayLabel.uppercase(locale).take(3)
            }
            views.setTextViewText(ids[0], label)
            views.setImageViewResource(ids[1], day.condition.toIconRes())
            views.setTextViewText(ids[2], "${day.highC.formatTemp(unit)}°")
            views.setTextViewText(ids[3], "${day.lowC.formatTemp(unit)}°")
            views.setTextViewTextSize(ids[0], TypedValue.COMPLEX_UNIT_SP, 10f * scale)
            views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, 12f * scale)
            views.setTextViewTextSize(ids[3], TypedValue.COMPLEX_UNIT_SP, 11f * scale)
        }
    }
    return views
}

internal fun refreshWidgetIfStaleAsync(receiver: AppWidgetProvider, context: Context) {
    val appCtx = context.applicationContext
    if (!WeatherPreferences.isSnapshotStale(appCtx)) return
    val pending = receiver.goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val ok = withTimeoutOrNull(8000L) {
                runCatching { WeatherBackgroundUpdater.refreshNow(appCtx) }.getOrDefault(false)
            } ?: false
            if (!ok) {
                WidgetRefreshScheduler.enqueueImmediateRefresh(appCtx, force = true)
            }
        } finally {
            pending.finish()
        }
    }
}
