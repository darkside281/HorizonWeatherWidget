package com.horizon.weather.widget

import android.content.Context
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
        TransparentForecastWidget(),
        TransparentCompactWidget(),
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
}

private fun WeatherCondition.toEmoji(): String = when (this) {
    WeatherCondition.SUNNY -> "☀️"
    WeatherCondition.MOSTLY_CLOUDY -> "⛅"
    WeatherCondition.GOLDEN_HOUR -> "🌇"
    WeatherCondition.RAINY -> "🌧️"
    WeatherCondition.THUNDERSTORM -> "⛈️"
    WeatherCondition.SNOWY -> "❄️"
    WeatherCondition.CLEAR_NIGHT -> "🌙"
}

private fun WeatherCondition.toCardBgRes(): Int = when (this) {
    WeatherCondition.MOSTLY_CLOUDY -> R.drawable.widget_bg_cloudy
    WeatherCondition.SUNNY -> R.drawable.widget_bg_sunny
    WeatherCondition.GOLDEN_HOUR -> R.drawable.widget_bg_sunset
    WeatherCondition.RAINY -> R.drawable.widget_bg_rainy
    WeatherCondition.THUNDERSTORM -> R.drawable.widget_bg_storm
    WeatherCondition.SNOWY -> R.drawable.widget_bg_snowy
    WeatherCondition.CLEAR_NIGHT -> R.drawable.widget_bg_night
}

/**
 * Widget 2: Minimal Frosted Pill (4x1 / 2x2)
 */
class MinimalPillWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            GlanceTheme {
                MinimalPillContent(snapshot, unit, rev)
            }
        }
    }

    @Composable
    private fun MinimalPillContent(snapshot: WeatherSnapshot, unit: TempUnit, @Suppress("UNUSED_PARAMETER") rev: Long) {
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
            Text(
                text = snapshot.condition.toEmoji(),
                style = TextStyle(fontSize = 26.sp),
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Text(
                text = "${snapshot.tempC.formatTemp(unit)}°",
                style = TextStyle(color = white, fontSize = 30.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.width(12.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = snapshot.locationName,
                    style = TextStyle(color = white, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = "↑${snapshot.highC.formatTemp(unit)}°  ↓${snapshot.lowC.formatTemp(unit)}°",
                    style = TextStyle(color = muted, fontSize = 11.sp),
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                Text(text = "💧", style = TextStyle(fontSize = 13.sp))
                Text(
                    text = "$rainChance%",
                    style = TextStyle(color = ColorProvider(Color(0xFFB3E5FC)), fontSize = 12.sp, fontWeight = FontWeight.Bold),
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
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            GlanceTheme {
                ClockWeatherContent(snapshot, unit, rev)
            }
        }
    }

    @Composable
    private fun ClockWeatherContent(snapshot: WeatherSnapshot, unit: TempUnit, @Suppress("UNUSED_PARAMETER") rev: Long) {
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
                Text(
                    text = timeText,
                    style = TextStyle(color = white, fontSize = 38.sp, fontWeight = FontWeight.Normal),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = dateText,
                    style = TextStyle(color = muted, fontSize = 13.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = snapshot.locationName,
                    style = TextStyle(color = ColorProvider(Color(0xFF90CAF9)), fontSize = 11.sp, fontWeight = FontWeight.Medium),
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
                    style = TextStyle(color = white, fontSize = 32.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Sunset ${snapshot.sunsetLabel}",
                    style = TextStyle(color = muted, fontSize = 10.sp),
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
                        style = TextStyle(color = ColorProvider(Color(0xFF0A2212)), fontSize = 10.sp, fontWeight = FontWeight.Bold),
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
 * Widget 5: Transparent Full-Info Forecast (4x3) — inspired by the user's transparent wallpaper screenshot
 */
class TransparentForecastWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            GlanceTheme {
                TransparentForecastContent(snapshot, unit, rev)
            }
        }
    }

    @Composable
    private fun TransparentForecastContent(snapshot: WeatherSnapshot, unit: TempUnit, @Suppress("UNUSED_PARAMETER") rev: Long) {
        val now = LocalDateTime.now()
        val timeText = now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        val dateText = now.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US))
        val white = ColorProvider(Color.White)
        val softWhite = ColorProvider(Color(0xE6FFFFFF))
        val highCoral = ColorProvider(Color(0xFFFF6B57))
        val lowBlue = ColorProvider(Color(0xFF58A6FF))
        val rainChance = snapshot.hourly.firstOrNull()?.precipChance ?: 0
        val rainMm = snapshot.hourly.firstOrNull()?.precipMm ?: 0f

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            // Top section: Clock + Location + Stats (Left) | Icon + Temp + Sun times (Right)
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.Top,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = timeText,
                        style = TextStyle(color = white, fontSize = 30.sp, fontWeight = FontWeight.Normal),
                        maxLines = 1,
                    )
                    val fullLoc = if (snapshot.region.isNotBlank()) "${snapshot.locationName}, ${snapshot.region}" else snapshot.locationName
                    Text(
                        text = "➤ $fullLoc",
                        style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                    Text(
                        text = dateText,
                        style = TextStyle(color = softWhite, fontSize = 11.sp),
                        maxLines = 1,
                    )
                    Text(
                        text = snapshot.condition.label,
                        style = TextStyle(color = softWhite, fontSize = 12.sp),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = "💨 ${snapshot.windCompass}",
                                style = TextStyle(color = softWhite, fontSize = 10.sp),
                                maxLines = 1,
                            )
                            Text(
                                text = "${snapshot.windKmh}–${snapshot.windGustsKmh} km/h",
                                style = TextStyle(color = softWhite, fontSize = 10.sp),
                                maxLines = 1,
                            )
                        }
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = "☂ $rainChance%",
                                style = TextStyle(color = ColorProvider(Color(0xFF81D4FA)), fontSize = 10.sp),
                                maxLines = 1,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f mm", rainMm),
                                style = TextStyle(color = softWhite, fontSize = 10.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Column(horizontalAlignment = Alignment.Horizontal.End) {
                    Text(
                        text = snapshot.condition.toEmoji(),
                        style = TextStyle(fontSize = 34.sp),
                    )
                    Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                        Text(
                            text = "${snapshot.tempC.formatTemp(unit)}°",
                            style = TextStyle(color = white, fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Column {
                            Text(
                                text = "↑ ${snapshot.sunriseLabel}",
                                style = TextStyle(color = ColorProvider(Color(0xFFFFE082)), fontSize = 10.sp),
                                maxLines = 1,
                            )
                            Text(
                                text = "↓ ${snapshot.sunsetLabel}",
                                style = TextStyle(color = ColorProvider(Color(0xFFFFAB91)), fontSize = 10.sp),
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = "Feels like ${snapshot.feelsLikeC.formatTemp(unit)}°",
                        style = TextStyle(color = softWhite, fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            // Bottom 6-day horizontal forecast strip (red highs, blue lows)
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                snapshot.daily.take(6).forEach { day ->
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                    ) {
                        Text(
                            text = day.dayLabel.uppercase(Locale.US).take(3),
                            style = TextStyle(color = softWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                        Text(
                            text = day.condition.toEmoji(),
                            style = TextStyle(fontSize = 18.sp),
                        )
                        Text(
                            text = "${day.highC.formatTemp(unit)}°",
                            style = TextStyle(color = highCoral, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                        Text(
                            text = "${day.lowC.formatTemp(unit)}°",
                            style = TextStyle(color = lowBlue, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class TransparentForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TransparentForecastWidget()
}

/**
 * Widget 6: Transparent Compact (4x2) — clean clock, location, date, condition, wind, rain, sun & feels like over wallpaper
 */
class TransparentCompactWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState<Preferences>()[WIDGET_REVISION_KEY] ?: 0L
            val ctx = LocalContext.current
            val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
            val unit = WeatherPreferences.loadTempUnit(ctx)
            GlanceTheme {
                TransparentCompactContent(snapshot, unit, rev)
            }
        }
    }

    @Composable
    private fun TransparentCompactContent(snapshot: WeatherSnapshot, unit: TempUnit, @Suppress("UNUSED_PARAMETER") rev: Long) {
        val now = LocalDateTime.now()
        val timeText = now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        val dateText = now.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US))
        val white = ColorProvider(Color.White)
        val softWhite = ColorProvider(Color(0xE6FFFFFF))
        val rainChance = snapshot.hourly.firstOrNull()?.precipChance ?: 0
        val rainMm = snapshot.hourly.firstOrNull()?.precipMm ?: 0f

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = timeText,
                    style = TextStyle(color = white, fontSize = 32.sp, fontWeight = FontWeight.Normal),
                    maxLines = 1,
                )
                val fullLoc = if (snapshot.region.isNotBlank()) "${snapshot.locationName}, ${snapshot.region}" else snapshot.locationName
                Text(
                    text = "➤ $fullLoc",
                    style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
                Text(
                    text = dateText,
                    style = TextStyle(color = softWhite, fontSize = 11.sp),
                    maxLines = 1,
                )
                Text(
                    text = snapshot.condition.label,
                    style = TextStyle(color = softWhite, fontSize = 12.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "💨 ${snapshot.windCompass}",
                            style = TextStyle(color = softWhite, fontSize = 10.sp),
                            maxLines = 1,
                        )
                        Text(
                            text = "${snapshot.windKmh}–${snapshot.windGustsKmh} km/h",
                            style = TextStyle(color = softWhite, fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "☂ $rainChance%",
                            style = TextStyle(color = ColorProvider(Color(0xFF81D4FA)), fontSize = 10.sp),
                            maxLines = 1,
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f mm", rainMm),
                            style = TextStyle(color = softWhite, fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Column(horizontalAlignment = Alignment.Horizontal.End) {
                Text(
                    text = snapshot.condition.toEmoji(),
                    style = TextStyle(fontSize = 36.sp),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text(
                        text = "${snapshot.tempC.formatTemp(unit)}°",
                        style = TextStyle(color = white, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column {
                        Text(
                            text = "↑ ${snapshot.sunriseLabel}",
                            style = TextStyle(color = ColorProvider(Color(0xFFFFE082)), fontSize = 10.sp),
                            maxLines = 1,
                        )
                        Text(
                            text = "↓ ${snapshot.sunsetLabel}",
                            style = TextStyle(color = ColorProvider(Color(0xFFFFAB91)), fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = "Feels like ${snapshot.feelsLikeC.formatTemp(unit)}°",
                    style = TextStyle(color = softWhite, fontSize = 11.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

class TransparentCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TransparentCompactWidget()
}
