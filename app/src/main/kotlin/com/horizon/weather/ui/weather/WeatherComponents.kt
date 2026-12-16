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
import androidx.compose.foundation.layout.fillMaxSize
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
import com.horizon.weather.model.formatVisibility
import com.horizon.weather.model.formatWind
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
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
    val summaryText = remember(snapshot, unit) { buildForecastSummary(snapshot, unit) }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(
                text = summaryText,
                color = Color.White,
                fontSize = 15.5.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.14f)),
            )
            Spacer(modifier = Modifier.height(12.dp))

            val scrollState = rememberScrollState()
            Box(modifier = Modifier.horizontalScroll(scrollState)) {
                Column {
                    // Row 1: Time + Weather icon + Rain % (or Sunset label)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        hourly.forEachIndexed { idx, point ->
                            val isSelected = selectedIdx == idx
                            Column(
                                modifier = Modifier
                                    .width(itemWidth)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { selectedIdx = if (isSelected) null else idx }
                                    .padding(vertical = 5.dp),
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
                                Spacer(modifier = Modifier.height(7.dp))
                                if (point.isSunset) {
                                    Text(
                                        text = "Sunset",
                                        color = Color(0xFFFFAB91),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                } else {
                                    val rainColor = when {
                                        point.precipChance >= 55 -> Color(0xFF4FC3F7)
                                        point.precipChance >= 25 -> Color(0xFF81D4FA)
                                        else -> Color.White.copy(alpha = 0.68f)
                                    }
                                    Box(
                                        modifier = if (point.precipChance >= 55) {
                                            Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFF4FC3F7).copy(alpha = 0.22f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        } else {
                                            Modifier
                                        },
                                    ) {
                                        Text(
                                            text = "☂ ${point.precipChance}%",
                                            color = rainColor,
                                            fontSize = 11.sp,
                                            fontWeight = if (point.precipChance >= 25) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Row 2: Smooth Bezier temperature curve (warm gold-to-white gradient)
                    val totalWidth = itemWidth * hourly.size
                    TemperatureCurveCanvas(
                        points = hourly,
                        curveColor = palette.curveColor,
                        modifier = Modifier
                            .width(totalWidth)
                            .height(34.dp),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Row 3: Crisp temperature values right under each dot
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        hourly.forEach { point ->
                            Box(
                                modifier = Modifier.width(itemWidth),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (point.isSunset) "" else "${point.tempC.formatTemp(unit)}°",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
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
                            .background(Color.Black.copy(alpha = 0.28f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${inspected.timeLabel}  •  ${inspected.condition.label}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val rainLabel = when {
                            inspected.precipMm >= 2.5f -> "Heavy rain"
                            inspected.precipMm >= 0.8f -> "Steady rain"
                            inspected.precipMm >= 0.1f -> "Light rain"
                            else -> "rain"
                        }
                        Text(
                            text = "Temp ${inspected.tempC.formatTemp(unit)}°  •  ${inspected.precipChance}% $rainLabel",
                            color = Color(0xFF81D4FA),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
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

private fun buildForecastSummary(snapshot: WeatherSnapshot, unit: TempUnit): String {
    val high = snapshot.highC.formatTemp(unit)
    val low = snapshot.lowC.formatTemp(unit)
    val next12 = snapshot.hourly.take(12)
    val firstRain = next12.firstOrNull { !it.isSunset && (it.precipChance >= 55 || it.precipMm >= 0.4f) }

    val lead = when {
        snapshot.alert != null -> "${snapshot.alert.title}."
        snapshot.condition == WeatherCondition.THUNDERSTORM -> "Thunderstorms expected."
        snapshot.condition == WeatherCondition.HAIL -> "Hail showers expected."
        snapshot.condition == WeatherCondition.SLEET -> "Sleet and icy showers expected."
        snapshot.condition == WeatherCondition.SNOWY -> "Snow flurries expected."
        snapshot.condition == WeatherCondition.HEAVY_SNOW -> "Heavy snow expected."
        firstRain != null && firstRain.timeLabel == "Now" -> "${snapshot.condition.label} right now."
        firstRain != null -> "${snapshot.condition.label}, with rain likely around ${firstRain.timeLabel}."
        snapshot.windGustsKmh >= 42 -> "${snapshot.condition.label} and breezy."
        else -> "${snapshot.condition.label}."
    }
    return "$lead Today's high $high${unit.symbol}, low $low${unit.symbol}."
}

@Composable
fun Hourly48ForecastDialog(
    snapshot: WeatherSnapshot,
    unit: TempUnit,
    windUnit: WindUnit = WindUnit.KMH,
    initialDayIndex: Int = 0,
    onDismiss: () -> Unit,
) {
    val availableDays = remember(snapshot.hourly) {
        val maxOff = snapshot.hourly.maxOfOrNull { it.dayOffset } ?: 1
        (0..maxOff.coerceIn(1, 6)).toList()
    }
    val today = remember { LocalDate.now() }
    val dayTabFmt = remember { DateTimeFormatter.ofPattern("EEE d", Locale.US) }
    var selectedDay by remember(initialDayIndex) { mutableStateOf(initialDayIndex.coerceIn(0, availableDays.last())) }
    var expandedIdx by remember { mutableStateOf<Int?>(null) }
    val filteredHours = remember(snapshot.hourly, selectedDay) {
        val byDay = snapshot.hourly.filter { !it.isSunset && it.dayOffset == selectedDay }
        if (byDay.isNotEmpty()) byDay else snapshot.hourly.filter { !it.isSunset }
    }
    val daySunrise = snapshot.daily.getOrNull(selectedDay)?.sunriseLabel?.ifBlank { snapshot.sunriseLabel } ?: snapshot.sunriseLabel
    val daySunset = snapshot.daily.getOrNull(selectedDay)?.sunsetLabel?.ifBlank { snapshot.sunsetLabel } ?: snapshot.sunsetLabel
    val firstLightLabel = remember(daySunrise) {
        runCatching {
            val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
            val sunrise = LocalTime.parse(daySunrise.trim().uppercase(Locale.US), fmt)
            sunrise.minusMinutes(38).format(fmt).lowercase()
        }.getOrNull()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF141E33),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 590.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Hourly Forecast",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${snapshot.locationName} • Tap any hour for details",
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

                Spacer(modifier = Modifier.height(8.dp))

                // Scrollable multi-day tabs (TODAY | TOMORROW | MON 14 | TUE 15 | ...)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    availableDays.forEach { dayOff ->
                        val active = selectedDay == dayOff
                        val title = when (dayOff) {
                            0 -> "TODAY"
                            1 -> "TOMORROW"
                            else -> today.plusDays(dayOff.toLong()).format(dayTabFmt).uppercase(Locale.US)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    selectedDay = dayOff
                                    expandedIdx = null
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title,
                                color = if (active) Color(0xFF07182E) else Color.White.copy(alpha = 0.82f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filteredHours.forEachIndexed { idx, point ->
                        val expanded = expandedIdx == idx
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = if (expanded) 0.12f else 0.06f))
                                .clickable { expandedIdx = if (expanded) null else idx }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = point.timeLabel,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.width(52.dp),
                                )
                                WeatherGlyph(
                                    condition = point.condition,
                                    isSunset = point.isSunset,
                                    size = 22.dp,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${point.tempC.formatTemp(unit)}°",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(42.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${point.windCompass} ${point.windKmh.formatWind(windUnit)}–${point.windGustsKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "☂ ${point.precipChance}% • ${point.condition.shortLabel}",
                                        color = Color(0xFFB3E5FC).copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                }
                                Text(
                                    text = if (expanded) "▲" else "▼",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                )
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(Color.White.copy(alpha = 0.12f)),
                                    )
                                    HourlyDetailPairRow(
                                        "Rain", "${point.precipChance}% (${String.format(Locale.getDefault(), "%.1f", point.precipMm)} mm)",
                                        "Humidity", "${point.humidity}%",
                                    )
                                    HourlyDetailPairRow(
                                        "Feels Like", "${point.feelsLikeC.formatTemp(unit)}°",
                                        "UV Index", String.format(Locale.US, "%.0f", point.uvIndex),
                                    )
                                    HourlyDetailPairRow(
                                        "Visibility", "${point.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel}",
                                        "Cloud cover", "${point.cloudCoverPct}%",
                                    )
                                    HourlyDetailPairRow(
                                        "Wind avg", "${point.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                                        "Wind gusts", "${point.windGustsKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                                    )
                                    HourlyDetailPairRow(
                                        "Dew Point", "${point.dewPointC.formatTemp(unit)}°",
                                        "Air Pressure", when {
                                            point.pressureHpa >= 1020 -> "High"
                                            point.pressureHpa <= 1002 -> "Low"
                                            else -> "Normal"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (firstLightLabel != null || daySunrise.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("🌅", fontSize = 18.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                if (firstLightLabel != null) {
                                    Text(
                                        text = "First light at $firstLightLabel",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                    )
                                }
                                Text(
                                    text = "Sunrise at $daySunrise • Sunset at $daySunset",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyDetailPairRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(leftLabel, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
            Text(leftValue, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(rightLabel, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
            Text(rightValue, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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

        val curveBrush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFFFD54F), Color(0xFFFFE082), Color(0xFFE3F2FD)),
        )
        // Subtle soft glow under the curve
        drawPath(
            path = path,
            color = curveColor.copy(alpha = 0.22f),
            style = Stroke(width = 7f, cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            brush = curveBrush,
            style = Stroke(width = 2.8f, cap = StrokeCap.Round),
        )

        coords.forEachIndexed { idx, pt ->
            if (!points.getOrNull(idx)?.isSunset.let { it == true }) {
                drawCircle(color = Color.White, radius = 4.6f, center = pt)
                drawCircle(color = curveColor, radius = 2.4f, center = pt)
            }
        }
    }
}

@Composable
fun PrecipitationCard(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val realHours = remember(snapshot.hourly) {
        snapshot.hourly.filter { !it.isSunrise && !it.isSunset }
    }
    val hours = realHours.take(6)
    val maxVal = (hours.maxOfOrNull { it.precipMm } ?: 0f).coerceAtLeast(1.0f)

    // Derive plain-English umbrella & rain start/end timing from live 15-min + hourly data
    val rainSummary = remember(snapshot, realHours) {
        val next12 = realHours.take(12)
        val totalNext6 = next12.take(6).sumOf { it.precipMm.toDouble() }.toFloat()
        val isRainingNow = snapshot.condition == WeatherCondition.DRIZZLE ||
            snapshot.condition == WeatherCondition.LIGHT_RAIN ||
            snapshot.condition == WeatherCondition.RAINY ||
            snapshot.condition == WeatherCondition.SLEET ||
            snapshot.condition == WeatherCondition.THUNDERSTORM ||
            snapshot.condition == WeatherCondition.HAIL ||
            (next12.firstOrNull()?.precipMm ?: 0f) >= 0.05f

        fun fmtTotal(mm: Float): String = when {
            mm <= 0.02f -> "0 mm"
            mm < 2f -> "<2 mm"
            else -> String.format(Locale.US, "%.1f mm", mm)
        }

        if (isRainingNow) {
            // Check 15-min timeline first for precise ending time (e.g. "+30m" -> "10:15 pm")
            val dryMinIdx = snapshot.minutelyRain.indexOfFirst { it.precipMm < 0.04f && it.label != "Now" }
            val endingText = when {
                dryMinIdx > 0 -> {
                    val minsAhead = dryMinIdx * 15L
                    val endTime = java.time.LocalTime.now().plusMinutes(minsAhead)
                        .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                        .lowercase()
                    "Rain ending around $endTime"
                }
                else -> {
                    val firstDryHour = next12.drop(1).firstOrNull { it.precipMm < 0.05f && it.precipChance < 30 }
                    if (firstDryHour != null) {
                        "Rain ending around ${firstDryHour.timeLabel}"
                    } else {
                        "Rain continuing for the next few hours"
                    }
                }
            }
            val headline = if (snapshot.condition == WeatherCondition.DRIZZLE) {
                "Light Drizzle Outside"
            } else {
                "Grab an Umbrella!"
            }
            Triple(headline, endingText, fmtTotal(totalNext6.coerceAtLeast(0.1f)))
        } else {
            val firstWetHour = next12.drop(1).firstOrNull { it.precipMm >= 0.10f || it.precipChance >= 50 }
            if (firstWetHour != null) {
                val spellTotal = next12.sumOf { it.precipMm.toDouble() }.toFloat().coerceAtLeast(0.1f)
                Triple("Pack an Umbrella", "Rain starting around ${firstWetHour.timeLabel}", fmtTotal(spellTotal))
            } else {
                Triple("Dry Skies Ahead", "No rain expected for the next 12 hours", "0 mm")
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Sleek Hourly Rainfall Bar Chart with droplet intensity guide lines
        GlassWeatherCard(palette = palette) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                // Top hour labels aligned over the bars (with left spacer matching droplet axis)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(34.dp))
                    hours.forEach { point ->
                        Text(
                            text = point.timeLabel,
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Chart area: left droplet intensity icons + horizontal guide lines + wide glowing bars
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                ) {
                    // Horizontal guide lines across the bar region
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 34.dp),
                    ) {
                        val lineColor = Color.White.copy(alpha = 0.14f)
                        listOf(0.22f, 0.62f, 1.0f).forEach { frac ->
                            val y = size.height * frac
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.2f,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        // Left Y-axis droplet intensity icons (2 drops = moderate/heavy, 1 drop = light)
                        Column(
                            modifier = Modifier
                                .width(34.dp)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.padding(top = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = "Heavier rain",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(11.dp),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = "Light rain",
                                tint = Color.White.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .padding(bottom = 14.dp)
                                    .size(12.dp),
                            )
                        }

                        // Wide translucent rain bars with bright top highlight cap
                        hours.forEach { point ->
                            val hasRain = point.precipMm > 0.005f
                            val ratio = if (hasRain) (point.precipMm / maxVal).coerceIn(0.10f, 0.96f) else 0f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (hasRain) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.76f)
                                            .fillMaxHeight(ratio)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.56f),
                                                        palette.precipBarTop.copy(alpha = 0.34f),
                                                        palette.precipBarBottom.copy(alpha = 0.14f),
                                                    )
                                                )
                                            ),
                                    ) {
                                        // Luminous top cap line
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(2.5.dp)
                                                .align(Alignment.TopCenter)
                                                .background(Color.White.copy(alpha = 0.90f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Bottom mm row aligned directly below each bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "mm",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        modifier = Modifier.width(34.dp),
                    )
                    hours.forEach { point ->
                        Text(
                            text = String.format(Locale.US, "%.2f", point.precipMm),
                            color = if (point.precipMm > 0.005f) Color.White else Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            fontWeight = if (point.precipMm > 0.005f) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 2. Plain-English Rain Timing & Umbrella Banner ("Grab an Umbrella! / Rain ending around ... / <2 mm")
        GlassWeatherCard(palette = palette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = palette.precipBarTop,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = rainSummary.first,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = rainSummary.second,
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = rainSummary.third,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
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
    onOpenDayHourly: (Int) -> Unit = {},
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
                            if (idx <= 6) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF39C4F0).copy(alpha = 0.16f))
                                        .clickable { onOpenDayHourly(idx) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "View hourly breakdown ›",
                                        color = Color(0xFF81D4FA),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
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
    frostOverride: Boolean = false,
    onToggleFrost: (() -> Unit)? = null,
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
            if (onToggleFrost != null) {
                SceneChip(
                    label = "❄ Frost",
                    selected = frostOverride,
                    onClick = onToggleFrost,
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
            WeatherCondition.PARTLY_CLOUDY -> {
                drawCircle(
                    color = Color(0xFFFFD54F),
                    radius = w * 0.20f,
                    center = Offset(w * 0.64f, h * 0.36f),
                )
                drawMiniCloud(w, h, Offset(w * 0.45f, h * 0.58f), Color.White)
            }
            WeatherCondition.MOSTLY_CLOUDY -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.56f), Color.White)
            }
            WeatherCondition.OVERCAST -> {
                drawMiniCloud(w, h, Offset(w * 0.58f, h * 0.44f), Color(0xFFC5D2DE))
                drawMiniCloud(w, h, Offset(w * 0.44f, h * 0.58f), Color(0xFFE3EBF2))
            }
            WeatherCondition.SLEET -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.44f), Color(0xFFE3EEF7))
                drawLine(Color(0xFF7CE8FF), Offset(w * 0.38f, h * 0.70f), Offset(w * 0.33f, h * 0.84f), w * 0.07f, StrokeCap.Round)
                drawCircle(Color.White, w * 0.055f, Offset(w * 0.54f, h * 0.78f))
                drawLine(Color(0xFF7CE8FF), Offset(w * 0.68f, h * 0.70f), Offset(w * 0.63f, h * 0.84f), w * 0.07f, StrokeCap.Round)
            }
            WeatherCondition.HAIL -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.42f), Color(0xFFD2DFED))
                drawCircle(Color(0xFFE1F5FE), w * 0.062f, Offset(w * 0.34f, h * 0.74f))
                drawCircle(Color.White, w * 0.068f, Offset(w * 0.52f, h * 0.84f))
                drawCircle(Color(0xFFE1F5FE), w * 0.062f, Offset(w * 0.68f, h * 0.74f))
            }
            WeatherCondition.HEAVY_SNOW -> {
                drawMiniCloud(w, h, Offset(w * 0.5f, h * 0.42f), Color.White)
                drawCircle(Color.White, w * 0.065f, Offset(w * 0.30f, h * 0.74f))
                drawCircle(Color.White, w * 0.065f, Offset(w * 0.46f, h * 0.84f))
                drawCircle(Color.White, w * 0.065f, Offset(w * 0.62f, h * 0.74f))
                drawCircle(Color.White, w * 0.060f, Offset(w * 0.74f, h * 0.84f))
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
