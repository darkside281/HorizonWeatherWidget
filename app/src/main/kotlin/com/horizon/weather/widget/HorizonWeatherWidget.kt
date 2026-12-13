package com.horizon.weather.widget

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight as ComposeFontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize as glanceFillMaxSize
import androidx.glance.layout.fillMaxWidth as glanceFillMaxWidth
import androidx.glance.layout.height as glanceHeight
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.width as glanceWidth
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.horizon.weather.MainActivity
import com.horizon.weather.R
import com.horizon.weather.data.DemoWeatherFactory
import com.horizon.weather.data.OpenMeteoRepository
import com.horizon.weather.data.WeatherPreferences
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.formatTemp
import com.horizon.weather.ui.theme.HorizonWeatherTheme
import com.horizon.weather.ui.weather.IllustratedLandscapeCanvas
import com.horizon.weather.ui.weather.WeatherGlyph
import com.horizon.weather.ui.weather.toPalette

class HorizonWeatherWidget : GlanceAppWidget() {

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
                WidgetContent(snapshot = snapshot, unit = unit, scale = scale, rev = rev)
            }
        }
    }

    @Composable
    private fun WidgetContent(snapshot: WeatherSnapshot, unit: TempUnit, scale: Float, @Suppress("UNUSED_PARAMETER") rev: Long) {
        val size = LocalSize.current
        val isWide = size.width >= 260.dp
        val bgRes = snapshot.condition.toWidgetBackgroundRes()
        val white = ColorProvider(Color.White)
        val mutedWhite = ColorProvider(Color(0xD9FFFFFF))

        GlanceColumn(
            modifier = GlanceModifier
                .glanceFillMaxSize()
                .background(ImageProvider(bgRes))
                .clickable(actionStartActivity<MainActivity>())
                .glancePadding(16.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            GlanceRow(
                modifier = GlanceModifier.glanceFillMaxWidth(),
                verticalAlignment = Alignment.Vertical.Top,
            ) {
                GlanceColumn(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = snapshot.locationName,
                        style = TextStyle(color = white, fontSize = (15f * scale).sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Text(
                        text = snapshot.condition.label,
                        style = TextStyle(color = mutedWhite, fontSize = (12f * scale).sp),
                        maxLines = 1,
                    )
                }

                Text(
                    text = "↻",
                    style = TextStyle(color = white, fontSize = (16f * scale).sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier
                        .clickable(actionRunCallback<RefreshWidgetAction>())
                        .glancePadding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))

            GlanceRow(
                modifier = GlanceModifier.glanceFillMaxWidth(),
                verticalAlignment = Alignment.Vertical.Bottom,
            ) {
                Text(
                    text = "${snapshot.tempC.formatTemp(unit)}°",
                    style = TextStyle(color = white, fontSize = (38f * scale).sp, fontWeight = FontWeight.Bold),
                )
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(10.dp))
                GlanceColumn {
                    Text(
                        text = "↑${snapshot.highC.formatTemp(unit)}°  ↓${snapshot.lowC.formatTemp(unit)}°",
                        style = TextStyle(color = white, fontSize = (12f * scale).sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        text = "Feels ${snapshot.feelsLikeC.formatTemp(unit)}°",
                        style = TextStyle(color = mutedWhite, fontSize = (11f * scale).sp),
                    )
                }
            }

            if (isWide && snapshot.hourly.isNotEmpty()) {
                GlanceSpacer(modifier = GlanceModifier.glanceHeight(10.dp))
                GlanceRow(
                    modifier = GlanceModifier
                        .glanceFillMaxWidth()
                        .background(ImageProvider(R.drawable.widget_pill_glass))
                        .glancePadding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    snapshot.hourly.take(4).forEach { hour ->
                        GlanceColumn(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                        ) {
                            Text(
                                text = hour.timeLabel.replace(" ", ""),
                                style = TextStyle(color = mutedWhite, fontSize = 10.sp),
                                maxLines = 1,
                            )
                            Text(
                                text = if (hour.isSunset) "Sunset" else "${hour.tempC}°",
                                style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                            Text(
                                text = "${hour.precipChance}%",
                                style = TextStyle(color = ColorProvider(Color(0xFFB3E5FC)), fontSize = 10.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

class HorizonWeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HorizonWeatherWidget()
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val pinned = WeatherPreferences.loadWidgetLocation(context)
        val current = WeatherPreferences.loadWidgetSnapshot(context)
        val target = pinned ?: WeatherPreferences.loadLocations(context).firstOrNull {
            it.name.equals(current.locationName, ignoreCase = true)
        }
        if (target != null) {
            runCatching { OpenMeteoRepository().fetchForecast(target) }
                .onSuccess { fresh ->
                    if (pinned != null) {
                        WeatherPreferences.saveWidgetSnapshot(context, fresh)
                    } else {
                        WeatherPreferences.saveSnapshot(context, fresh)
                    }
                }
        }
        updateAllHorizonWidgets(context)
    }
}

private fun WeatherCondition.toWidgetBackgroundRes(): Int = when (this) {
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
 * Standard Compose preview of the Horizon Weather 4x2 home screen widget look.
 */
@Preview(name = "Home Widget (4x2)", showBackground = true, widthDp = 340, heightDp = 180)
@Composable
fun HorizonWeatherWidgetPreview() {
    val snapshot = DemoWeatherFactory.snapshotFor(WeatherCondition.MOSTLY_CLOUDY)
    val palette = snapshot.condition.toPalette()

    HorizonWeatherTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .clip(RoundedCornerShape(26.dp)),
        ) {
            IllustratedLandscapeCanvas(
                condition = snapshot.condition,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        androidx.compose.material3.Text(
                            text = snapshot.locationName,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = ComposeFontWeight.SemiBold,
                        )
                        androidx.compose.material3.Text(
                            text = snapshot.condition.label,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                        )
                    }
                    Row {
                        androidx.compose.material3.Text(
                            text = "${snapshot.tempC}°",
                            color = Color.White,
                            fontSize = 38.sp,
                            fontWeight = ComposeFontWeight.Light,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            androidx.compose.material3.Text(
                                text = "↑${snapshot.highC}° ↓${snapshot.lowC}°",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = ComposeFontWeight.Medium,
                            )
                            androidx.compose.material3.Text(
                                text = "Feels ${snapshot.feelsLikeC}°",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.cardSurface,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        snapshot.hourly.take(4).forEach { hr ->
                            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                androidx.compose.material3.Text(
                                    text = hr.timeLabel,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 10.sp,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                WeatherGlyph(condition = hr.condition, isSunset = hr.isSunset, size = 18.dp)
                                Spacer(modifier = Modifier.height(2.dp))
                                androidx.compose.material3.Text(
                                    text = if (hr.isSunset) "Sunset" else "${hr.tempC}°",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = ComposeFontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
