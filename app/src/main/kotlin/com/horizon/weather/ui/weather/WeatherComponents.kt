package com.horizon.weather.ui.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizon.weather.model.DailyPoint
import com.horizon.weather.model.HourlyPoint
import com.horizon.weather.model.SeasonalEvent
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import com.horizon.weather.model.formatTemp
import com.horizon.weather.model.formatWind
import java.util.Locale

@Composable
fun GlassWeatherCard(
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        content()
    }
}

@Composable
fun HourlyForecastCard(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    unit: TempUnit,
    onOpen48Hour: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val itemWidth = 64.dp
    val hourly = snapshot.hourly.take(18)
    var selectedIdx by remember(snapshot.locationName) { mutableStateOf<Int?>(null) }
    val smartTip = remember(snapshot) { buildSmartWeatherTip(snapshot) }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(
                text = snapshot.headline,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = smartTip,
                color = Color(0xFFB3E5FC).copy(alpha = 0.88f),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 3.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            val scrollState = rememberScrollState()
            Box(modifier = Modifier.horizontalScroll(scrollState)) {
                Column {
                    // Row 1: Time + Weather icon + Temp / Sunset (tap any hour to inspect)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        hourly.forEachIndexed { idx, point ->
                            val isSelected = selectedIdx == idx
                            Column(
                                modifier = Modifier
                                    .width(itemWidth)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { selectedIdx = if (isSelected) null else idx }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = point.timeLabel,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                WeatherGlyph(
                                    condition = point.condition,
                                    isSunset = point.isSunset,
                                    size = 26.dp,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (point.isSunset) "Sunset" else "${point.tempC.formatTemp(unit)}°",
                                    color = Color.White,
                                    fontSize = if (point.isSunset) 13.sp else 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Row 2: Smooth Bezier temperature curve
                    val totalWidth = itemWidth * hourly.size
                    TemperatureCurveCanvas(
                        points = hourly,
                        curveColor = palette.curveColor,
                        modifier = Modifier
                            .width(totalWidth)
                            .height(42.dp),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Row 3: Precipitation probability
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        hourly.forEach { point ->
                            Row(
                                modifier = Modifier.width(itemWidth),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = Color(0xFFB3E5FC).copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp),
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${point.precipChance}%",
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }

            // Tap-to-inspect detail pill
            val inspected = selectedIdx?.let { hourly.getOrNull(it) }
            AnimatedVisibility(visible = inspected != null) {
                if (inspected != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.22f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${inspected.timeLabel}  •  ${inspected.condition.label}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${inspected.tempC.formatTemp(unit)}°  •  ${inspected.precipChance}% (${String.format(Locale.getDefault(), "%.1f", inspected.precipMm)} mm)",
                            color = Color(0xFFB3E5FC),
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpen48Hour)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "48-hour forecast",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open 48-hour forecast",
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun buildSmartWeatherTip(snapshot: WeatherSnapshot): String {
    val next12 = snapshot.hourly.take(12)
    val firstRain = next12.firstOrNull { !it.isSunset && (it.precipChance >= 55 || it.precipMm >= 0.4f) }
    return when {
        snapshot.alert != null -> snapshot.alert.title
        snapshot.condition == WeatherCondition.THUNDERSTORM -> "Stormy conditions — best to stay indoors"
        snapshot.condition == WeatherCondition.SNOWY -> "Snowy & cold — dress warmly in layers"
        firstRain != null && firstRain.timeLabel == "Now" -> "Rain right now — grab an umbrella"
        firstRain != null -> "Umbrella handy around ${firstRain.timeLabel} (${firstRain.precipChance}% rain)"
        snapshot.windGustsKmh >= 42 -> "Breezy gusts today — light windproof jacket helps"
        snapshot.feelsLikeC <= 4 -> "Chilly air (feels ${snapshot.feelsLikeC}°C) — wear a warm coat"
        snapshot.uvIndex >= 6f -> "High UV right now — sunglasses & SPF recommended"
        else -> "Dry & calm outlook for the next 12 hours"
    }
}

@Composable
fun Hourly48ForecastDialog(
    snapshot: WeatherSnapshot,
    unit: TempUnit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF141E33),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "48-Hour Forecast",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = snapshot.locationName,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    snapshot.hourly.forEach { point ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = point.timeLabel,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(56.dp),
                            )
                            WeatherGlyph(
                                condition = point.condition,
                                isSunset = point.isSunset,
                                size = 22.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (point.isSunset) "Sunset" else point.condition.shortLabel,
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${point.precipChance}% • ${String.format(Locale.getDefault(), "%.1f", point.precipMm)}mm",
                                color = Color(0xFFB3E5FC).copy(alpha = 0.85f),
                                fontSize = 11.sp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${point.tempC.formatTemp(unit)}°",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(36.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemperatureCurveCanvas(
    points: List<HourlyPoint>,
    curveColor: Color,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return
    val temps = points.map { it.tempC.toFloat() }
    val minT = temps.minOrNull() ?: 0f
    val maxT = temps.maxOrNull() ?: 1f
    val span = (maxT - minT).coerceAtLeast(3f)

    Canvas(modifier = modifier) {
        val stepX = size.width / points.size
        val topPad = 10f
        val bottomPad = 10f
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val coords = points.mapIndexed { idx, p ->
            val x = stepX * idx + stepX / 2f
            val norm = (p.tempC - minT) / span
            val y = size.height - bottomPad - norm * usableH
            Offset(x, y)
        }

        val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 0 until coords.lastIndex) {
                val p0 = coords[i]
                val p1 = coords[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        // Subtle soft glow under the curve
        drawPath(
            path = path,
            color = curveColor.copy(alpha = 0.25f),
            style = Stroke(width = 8f, cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = curveColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
        )

        coords.forEach { pt ->
            drawCircle(color = Color.White, radius = 5.5f, center = pt)
            drawCircle(color = curveColor, radius = 3.2f, center = pt)
        }
    }
}

@Composable
fun PrecipitationCard(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val hours = snapshot.hourly.take(6)
    val maxVal = (hours.maxOfOrNull { it.precipMm } ?: 0f).coerceAtLeast(1.2f)

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = palette.precipBarTop,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Precipitation",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "mm / hr",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                hours.forEach { point ->
                    val ratio = (point.precipMm / maxVal).coerceIn(0.06f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = point.timeLabel.replace(" ", ""),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .height(58.dp)
                                .width(22.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(ratio)
                                    .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(palette.precipBarTop, palette.precipBarBottom)
                                        )
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format("%.2f", point.precipMm),
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailyForecastCard(
    daily: List<DailyPoint>,
    palette: WeatherPalette,
    unit: TempUnit,
    windUnit: WindUnit = WindUnit.KMH,
    modifier: Modifier = Modifier,
) {
    val weekMin = daily.minOfOrNull { it.lowC } ?: 0
    val weekMax = daily.maxOfOrNull { it.highC } ?: 30
    val span = (weekMax - weekMin).coerceAtLeast(1).toFloat()
    var expandedIndex by remember { mutableStateOf<Int?>(null) }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${daily.size}-day forecast",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Tap day for details",
                    color = Color.White.copy(alpha = 0.52f),
                    fontSize = 10.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            daily.forEachIndexed { idx, day ->
                val isExpanded = expandedIndex == idx
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { expandedIndex = if (isExpanded) null else idx },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = day.dayLabel,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(46.dp),
                        )
                        WeatherGlyph(condition = day.condition, size = 20.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${day.precipChance}%",
                            color = Color(0xFFB3E5FC).copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            modifier = Modifier.width(30.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.width(68.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Air,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${day.windKmh.formatWind(windUnit)} ${day.windCompass}",
                                color = Color.White.copy(alpha = 0.80f),
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = "${day.lowC.formatTemp(unit)}°",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(30.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        // Temperature range bar
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            val startFrac = ((day.lowC - weekMin) / span).coerceIn(0f, 0.9f)
                            val endFrac = ((day.highC - weekMin) / span).coerceIn(startFrac + 0.1f, 1f)
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val sx = size.width * startFrac
                                val ex = size.width * endFrac
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        listOf(palette.precipBarTop, Color(0xFFFFD685))
                                    ),
                                    topLeft = Offset(sx, 0f),
                                    size = Size((ex - sx).coerceAtLeast(8f), size.height),
                                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${day.highC.formatTemp(unit)}°",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(30.dp),
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.20f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Rain ${String.format(Locale.getDefault(), "%.1f", day.precipMm)} mm (${day.precipChance}%)",
                                    color = Color(0xFFB3E5FC),
                                    fontSize = 11.sp,
                                )
                                Text(
                                    text = "Gusts ${day.windGustsKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "UV Peak ${String.format(Locale.getDefault(), "%.1f", day.uvMax)}",
                                    color = Color(0xFFFFE082),
                                    fontSize = 11.sp,
                                )
                                if (day.sunriseLabel.isNotBlank() && day.sunsetLabel.isNotBlank()) {
                                    Text(
                                        text = "↑ ${day.sunriseLabel}  •  ↓ ${day.sunsetLabel}",
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherMetricsGrid(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricTile(
                icon = Icons.Rounded.WaterDrop,
                label = "Humidity",
                value = "${snapshot.humidity}%",
                detail = if (snapshot.humidity > 70) "Humid air" else "Comfortable",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                icon = Icons.Rounded.Air,
                label = "Wind",
                value = "${snapshot.windKmh} km/h",
                detail = if (snapshot.windKmh > 20) "Breezy" else "Gentle breeze",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricTile(
                icon = Icons.Rounded.WbSunny,
                label = "UV Index",
                value = String.format("%.1f", snapshot.uvIndex),
                detail = when {
                    snapshot.uvIndex >= 6f -> "High"
                    snapshot.uvIndex >= 3f -> "Moderate"
                    else -> "Low"
                },
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                icon = Icons.Rounded.Visibility,
                label = "Visibility",
                value = "${snapshot.visibilityKm} km",
                detail = if (snapshot.visibilityKm >= 15) "Crystal clear" else "Hazy",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
fun DemoSceneSwitcherBar(
    isDemoMode: Boolean,
    activeCondition: WeatherCondition,
    isNight: Boolean = false,
    onToggleNight: (() -> Unit)? = null,
    seasonalOverride: SeasonalEvent? = null,
    onSelectSeasonal: ((SeasonalEvent?) -> Unit)? = null,
    windOverrideKmh: Int? = null,
    onSelectWind: ((Int?) -> Unit)? = null,
    onSelectLive: () -> Unit,
    onSelectDemo: (WeatherCondition) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SceneChip(
                label = "Live",
                selected = !isDemoMode,
                onClick = onSelectLive,
            )
            if (onToggleNight != null) {
                SceneChip(
                    label = if (isNight) "🌙 Night" else "☀ Day",
                    selected = isNight,
                    onClick = onToggleNight,
                )
            }
            WeatherCondition.entries.forEach { cond ->
                SceneChip(
                    label = cond.shortLabel,
                    selected = isDemoMode && activeCondition == cond,
                    onClick = { onSelectDemo(cond) },
                )
            }
        }
        if (onSelectSeasonal != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SceneChip(
                    label = "Auto Holiday",
                    selected = seasonalOverride == null,
                    onClick = { onSelectSeasonal(null) },
                )
                SeasonalEvent.entries.forEach { ev ->
                    SceneChip(
                        label = ev.label,
                        selected = seasonalOverride == ev,
                        onClick = { onSelectSeasonal(ev) },
                    )
                }
            }
        }
        if (onSelectWind != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    null to "Live Wind",
                    5 to "Calm",
                    24 to "Breezy",
                    42 to "Windy",
                    65 to "Gale",
                ).forEach { (kmh, label) ->
                    SceneChip(
                        label = label,
                        selected = windOverrideKmh == kmh,
                        onClick = { onSelectWind(kmh) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SceneChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) Color.White.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.24f),
        border = BorderStroke(
            1.dp,
            if (selected) Color.White else Color.White.copy(alpha = 0.28f),
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF0E294B) else Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun WeatherGlyph(
    condition: WeatherCondition,
    isSunset: Boolean = false,
    size: Dp = 24.dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        if (isSunset) {
            // Coral setting sun over horizon bar (nod to the reference screenshot)
            drawCircle(
                color = Color(0xFFFF7A6B),
                radius = w * 0.26f,
                center = Offset(w * 0.5f, h * 0.54f),
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.14f, h * 0.68f),
                end = Offset(w * 0.86f, h * 0.68f),
                strokeWidth = w * 0.09f,
                cap = StrokeCap.Round,
            )
            return@Canvas
        }

        when (condition) {
            WeatherCondition.SUNNY, WeatherCondition.GOLDEN_HOUR -> {
                drawCircle(
                    color = Color(0xFFFFD54F),
                    radius = w * 0.28f,
                    center = Offset(w * 0.5f, h * 0.5f),
                )
            }
            WeatherCondition.CLEAR_NIGHT -> {
                drawCircle(
                    color = Color(0xFFFFF3B0),
                    radius = w * 0.28f,
                    center = Offset(w * 0.52f, h * 0.5f),
                )
                drawCircle(
                    color = Color(0xFF1A2B52),
                    radius = w * 0.23f,
                    center = Offset(w * 0.64f, h * 0.42f),
                )
            }
            WeatherCondition.MOSTLY_CLOUDY -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.56f), Color.White)
            }
            WeatherCondition.DRIZZLE -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.44f), Color(0xFFE8F2FA))
                drawCircle(Color(0xFF9BE2FF), w * 0.048f, Offset(w * 0.34f, h * 0.74f))
                drawCircle(Color(0xFF9BE2FF), w * 0.048f, Offset(w * 0.50f, h * 0.80f))
                drawCircle(Color(0xFF9BE2FF), w * 0.048f, Offset(w * 0.66f, h * 0.74f))
            }
            WeatherCondition.LIGHT_RAIN -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.44f), Color.White)
                drawLine(Color(0xFF8CE2FF), Offset(w * 0.40f, h * 0.70f), Offset(w * 0.35f, h * 0.83f), w * 0.07f, StrokeCap.Round)
                drawLine(Color(0xFF8CE2FF), Offset(w * 0.62f, h * 0.70f), Offset(w * 0.57f, h * 0.83f), w * 0.07f, StrokeCap.Round)
            }
            WeatherCondition.RAINY -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.44f), Color.White)
                drawLine(Color(0xFF7CE8FF), Offset(w * 0.36f, h * 0.70f), Offset(w * 0.30f, h * 0.86f), w * 0.08f, StrokeCap.Round)
                drawLine(Color(0xFF7CE8FF), Offset(w * 0.54f, h * 0.70f), Offset(w * 0.48f, h * 0.86f), w * 0.08f, StrokeCap.Round)
                drawLine(Color(0xFF7CE8FF), Offset(w * 0.70f, h * 0.70f), Offset(w * 0.64f, h * 0.86f), w * 0.08f, StrokeCap.Round)
            }
            WeatherCondition.THUNDERSTORM -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.42f), Color(0xFFE3ECFA))
                val bolt = Path().apply {
                    moveTo(w * 0.54f, h * 0.56f)
                    lineTo(w * 0.40f, h * 0.74f)
                    lineTo(w * 0.52f, h * 0.74f)
                    lineTo(w * 0.44f, h * 0.92f)
                    lineTo(w * 0.64f, h * 0.68f)
                    lineTo(w * 0.52f, h * 0.68f)
                    close()
                }
                drawPath(bolt, color = Color(0xFFFFD54F))
            }
            WeatherCondition.SNOWY -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.44f), Color.White)
                drawCircle(Color.White, w * 0.06f, Offset(w * 0.34f, h * 0.78f))
                drawCircle(Color.White, w * 0.06f, Offset(w * 0.52f, h * 0.84f))
                drawCircle(Color.White, w * 0.06f, Offset(w * 0.68f, h * 0.78f))
            }
            WeatherCondition.FOGGY -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.40f), Color(0xFFE6F0F7))
                drawLine(Color(0xCCD6E8F5), Offset(w * 0.20f, h * 0.68f), Offset(w * 0.80f, h * 0.68f), w * 0.08f, StrokeCap.Round)
                drawLine(Color(0xA6D6E8F5), Offset(w * 0.28f, h * 0.82f), Offset(w * 0.72f, h * 0.82f), w * 0.08f, StrokeCap.Round)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniCloud(
    w: Float,
    h: Float,
    center: Offset,
    color: Color,
) {
    drawCircle(color, w * 0.19f, Offset(center.x - w * 0.16f, center.y + h * 0.04f))
    drawCircle(color, w * 0.24f, Offset(center.x + w * 0.02f, center.y - h * 0.06f))
    drawCircle(color, w * 0.17f, Offset(center.x + w * 0.22f, center.y + h * 0.05f))
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - w * 0.35f, center.y),
        size = Size(w * 0.74f, h * 0.23f),
        cornerRadius = CornerRadius(h * 0.12f, h * 0.12f),
    )
}
