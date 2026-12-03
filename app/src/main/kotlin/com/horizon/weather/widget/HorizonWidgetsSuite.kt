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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val WIDGET_REVISION_KEY = longPreferencesKey("widget_revision")

suspend fun updateAllHorizonWidgets(context: Context) {
    val widgets: List<GlanceAppWidget> = listOf(
        HorizonWeatherWidget(),
        MinimalPillWidget(),
        ClockWeatherWidget(),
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
    runCatching { TransparentForecastWidgetReceiver.updateAll(context) }
    runCatching { TransparentCompactWidgetReceiver.updateAll(context) }
}

private fun WeatherCondition.toIconRes(): Int = when (this) {
    WeatherCondition.SUNNY -> R.drawable.ic_wx_sunny
    WeatherCondition.MOSTLY_CLOUDY -> R.drawable.ic_wx_cloudy
    WeatherCondition.GOLDEN_HOUR -> R.drawable.ic_wx_sunset
    WeatherCondition.RAINY -> R.drawable.ic_wx_rain
    WeatherCondition.THUNDERSTORM -> R.drawable.ic_wx_storm
    WeatherCondition.SNOWY -> R.drawable.ic_wx_snow
    WeatherCondition.FOGGY -> R.drawable.ic_wx_fog
    WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_wx_night
}

private fun WeatherCondition.toCardBgRes(): Int = when (this) {
    WeatherCondition.MOSTLY_CLOUDY -> R.drawable.widget_bg_cloudy
    WeatherCondition.SUNNY -> R.drawable.widget_bg_sunny
    WeatherCondition.GOLDEN_HOUR -> R.drawable.widget_bg_sunset
    WeatherCondition.RAINY -> R.drawable.widget_bg_rainy
    WeatherCondition.THUNDERSTORM -> R.drawable.widget_bg_storm
    WeatherCondition.SNOWY -> R.drawable.widget_bg_snowy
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
        val rainChance = snapshot.hourly.firstOrNull()?.precipChance ?: 0

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_pill_frosted))
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(snapshot.condition.toIconRes()),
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
 * Widget 3: Editorial Clock + Weather (4x2)
 */
class ClockWeatherWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            val showClock = WeatherPreferences.loadWidgetShowClock(ctx)
            val scale = WeatherPreferences.loadWidgetTextScale(ctx)
            GlanceTheme {
                ClockWeatherContent(snapshot, unit, showClock, scale, rev)
            }
        }
    }

    @Composable
    private fun ClockWeatherContent(
        snapshot: WeatherSnapshot,
        unit: TempUnit,
        showClock: Boolean,
        scale: Float,
        @Suppress("UNUSED_PARAMETER") rev: Long,
    ) {
        val now = LocalDateTime.now()
        val timeText = now.format(DateTimeFormatter.ofPattern("h:mm", Locale.US))
        val dateText = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
        val white = ColorProvider(Color.White)
        val muted = ColorProvider(Color(0xCCFFFFFF))

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_bg_editorial))
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                if (showClock) {
                    Text(
                        text = timeText,
                        style = TextStyle(color = white, fontSize = (36f * scale).sp, fontWeight = FontWeight.Normal),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                } else {
                    Text(
                        text = snapshot.condition.label,
                        style = TextStyle(color = white, fontSize = (18f * scale).sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                }
                Text(
                    text = dateText,
                    style = TextStyle(color = muted, fontSize = (13f * scale).sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = snapshot.locationName,
                    style = TextStyle(color = ColorProvider(Color(0xFF90CAF9)), fontSize = (12f * scale).sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
            }

            Spacer(modifier = GlanceModifier.width(10.dp))

            Column(
                modifier = GlanceModifier
                    .width(126.dp)
                    .fillMaxHeight()
                    .background(ImageProvider(snapshot.condition.toCardBgRes()))
                    .padding(12.dp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = "${snapshot.tempC.formatTemp(unit)}°",
                    style = TextStyle(color = white, fontSize = (30f * scale).sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Sunset ${snapshot.sunsetLabel}",
                    style = TextStyle(color = muted, fontSize = (10f * scale).sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Box(
                    modifier = GlanceModifier
                        .background(ImageProvider(R.drawable.widget_badge_aqi))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${snapshot.aqiLabel} AQI",
                        style = TextStyle(color = ColorProvider(Color(0xFF0A2212)), fontSize = (10f * scale).sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

class ClockWeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClockWeatherWidget()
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
    val showClock = WeatherPreferences.loadWidgetShowClock(context)
    val scale = WeatherPreferences.loadWidgetTextScale(context)
    val layoutId = if (includeDaily) {
        R.layout.widget_transparent_forecast_live
    } else {
        R.layout.widget_transparent_compact_live
    }
    val views = RemoteViews(context.packageName, layoutId)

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

    val fullLoc = if (snapshot.region.isNotBlank()) "${snapshot.locationName}, ${snapshot.region}" else snapshot.locationName
    val dateText = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US))
    val rainChance = snapshot.hourly.firstOrNull()?.precipChance ?: 0
    val rainMm = snapshot.hourly.firstOrNull()?.precipMm ?: 0f

    views.setTextViewText(R.id.widget_location, "➤ $fullLoc")
    views.setTextViewText(R.id.widget_date, dateText)
    views.setTextViewText(R.id.widget_condition, snapshot.condition.label)
    views.setTextViewText(R.id.widget_wind, "💨 ${snapshot.windCompass}\n${snapshot.windKmh}–${snapshot.windGustsKmh} km/h")
    views.setTextViewText(R.id.widget_rain, "☂ $rainChance%\n${String.format(Locale.US, "%.1f mm", rainMm)}")
    views.setImageViewResource(R.id.widget_icon, snapshot.condition.toIconRes())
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
            Locale.US,
        ).uppercase(Locale.US)
        snapshot.daily.take(6).forEachIndexed { idx, day ->
            val ids = dayIds[idx]
            val label = if (day.dayLabel.equals("Today", ignoreCase = true)) {
                todayShort
            } else {
                day.dayLabel.uppercase(Locale.US).take(3)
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
