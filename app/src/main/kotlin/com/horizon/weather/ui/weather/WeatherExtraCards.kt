package com.horizon.weather.ui.weather

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.horizon.weather.model.AlertSeverity
import com.horizon.weather.model.MinutelyRainPoint
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherAlert
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import com.horizon.weather.model.formatTemp
import com.horizon.weather.model.formatVisibility
import com.horizon.weather.model.formatWind
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SevereWeatherAlertCard(
    alert: WeatherAlert,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(true) }
    val accent = when (alert.severity) {
        AlertSeverity.YELLOW -> Color(0xFFFFD54F)
        AlertSeverity.AMBER -> Color(0xFFFF9800)
        AlertSeverity.RED -> Color(0xFFFF5252)
    }
    val bgColor = accent.copy(alpha = 0.22f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(22.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.72f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = alert.severity.label,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = alert.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${alert.severity.label}  •  ${alert.validUntil}",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Text(
                    text = alert.description,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
fun InteractiveRadarCard(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    onOpenFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    var selectedLayer by remember { mutableStateOf("radar") }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = palette.precipBarTop,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Live Weather Radar",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Interactive live map • ${snapshot.locationName}",
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 11.sp,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenFullscreen),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand radar",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Expand",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Layer switcher pills (Radar / Rain / Wind / Clouds / Temp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "radar" to "Radar",
                    "rain" to "Rain",
                    "wind" to "Wind",
                    "clouds" to "Clouds",
                    "temp" to "Temp",
                ).forEach { (key, label) ->
                    val active = selectedLayer == key
                    Surface(
                        shape = CircleShape,
                        color = if (active) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { selectedLayer = key },
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color(0xFF07182E) else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0A1D38)),
            ) {
                if (isPreview) {
                    RadarPreviewPlaceholder(
                        locationName = snapshot.locationName,
                        accent = palette.precipBarTop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LiveRadarWebView(
                        latitude = snapshot.latitude,
                        longitude = snapshot.longitude,
                        overlay = selectedLayer,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RadarPreviewPlaceholder(
    locationName: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF143561), Color(0xFF091830)),
                    center = center,
                    radius = size.maxDimension * 0.7f,
                )
            )
            // Radar rings
            listOf(0.22f, 0.42f, 0.65f).forEach { r ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = size.minDimension * r,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
            }
            // Stylized rain cell blobs
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.36f, size.height * 0.42f),
                    radius = size.minDimension * 0.38f,
                ),
                radius = size.minDimension * 0.38f,
                center = Offset(size.width * 0.36f, size.height * 0.42f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4CAF50).copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.64f, size.height * 0.55f),
                    radius = size.minDimension * 0.32f,
                ),
                radius = size.minDimension * 0.32f,
                center = Offset(size.width * 0.64f, size.height * 0.55f),
            )
            // Center pin
            drawCircle(color = Color.White, radius = 6f, center = center)
            drawCircle(color = accent, radius = 3.5f, center = center)
        }
        Text(
            text = "$locationName • Animated Radar",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        )
    }
}

@Composable
fun FullscreenRadarDialog(
    snapshot: WeatherSnapshot,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color(0xFF071429),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${snapshot.locationName} Radar",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Animated precipitation & satellite layers",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close radar", tint = Color.White)
                    }
                }

                LiveRadarWebView(
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                    overlay = "radar",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveRadarWebView(
    latitude: Double,
    longitude: Double,
    overlay: String,
    modifier: Modifier = Modifier,
) {
    val product = if (overlay == "radar") "radar" else "ecmwf"
    val radarUrl = remember(latitude, longitude, overlay) {
        "https://embed.windy.com/embed2.html" +
            "?lat=$latitude&lon=$longitude" +
            "&detailLat=$latitude&detailLon=$longitude" +
            "&zoom=7&level=surface" +
            "&overlay=$overlay&product=$product" +
            "&menu=&message=true&marker=true&calendar=now" +
            "&type=map&location=coordinates&metricWind=km%2Fh&metricTemp=%C2%B0C&radarRange=-1"
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setBackgroundColor(android.graphics.Color.parseColor("#0A1D38"))
                tag = radarUrl
                loadUrl(radarUrl)
            }
        },
        update = { webView ->
            if (webView.tag != radarUrl) {
                webView.tag = radarUrl
                webView.loadUrl(radarUrl)
            }
        },
    )
}

@Composable
fun AirQualityPollenCard(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val aqiColor = when {
        snapshot.aqiEuropean <= 20 -> Color(0xFF4CD97B)
        snapshot.aqiEuropean <= 40 -> Color(0xFF9BE15D)
        snapshot.aqiEuropean <= 60 -> Color(0xFFFFD54F)
        snapshot.aqiEuropean <= 80 -> Color(0xFFFF9800)
        else -> Color(0xFFFF5252)
    }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Eco,
                        contentDescription = null,
                        tint = aqiColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Air Quality & Pollen",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = aqiColor.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, aqiColor.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = "AQI ${snapshot.aqiEuropean} • ${snapshot.aqiLabel}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // AQI Spectrum bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
            ) {
                val frac = (snapshot.aqiEuropean / 100f).coerceIn(0.05f, 0.98f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFF4CD97B),
                                Color(0xFFFFD54F),
                                Color(0xFFFF9800),
                                Color(0xFFFF5252),
                            )
                        ),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = size.height * 0.75f,
                        center = Offset(size.width * frac, size.height / 2f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("PM2.5", color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp)
                    Text(
                        text = "${String.format(Locale.US, "%.1f", snapshot.pm25)} µg/m³",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Overall Pollen", color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp)
                    Text(
                        text = snapshot.pollenLevel,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tree, Grass, and Weed Pollen Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PollenCategoryTile(
                    label = "Tree",
                    level = snapshot.pollen.treeLevel,
                    grains = snapshot.pollen.treeGrains,
                    modifier = Modifier.weight(1f),
                )
                PollenCategoryTile(
                    label = "Grass",
                    level = snapshot.pollen.grassLevel,
                    grains = snapshot.pollen.grassGrains,
                    modifier = Modifier.weight(1f),
                )
                PollenCategoryTile(
                    label = "Weed",
                    level = snapshot.pollen.weedLevel,
                    grains = snapshot.pollen.weedGrains,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PollenCategoryTile(
    label: String,
    level: String,
    grains: Int,
    modifier: Modifier = Modifier,
) {
    val barColor = when (level) {
        "None", "Low" -> Color(0xFF4CD97B)
        "Moderate" -> Color(0xFFFFD54F)
        "High" -> Color(0xFFFF9800)
        else -> Color(0xFFFF5252)
    }
    val fillFraction = when (level) {
        "None" -> 0.08f
        "Low" -> 0.28f
        "Moderate" -> 0.56f
        "High" -> 0.82f
        else -> 1.0f
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = level,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFraction)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(barColor),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$grains gr/m³",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
fun SunMoonCard(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Sun & Moon",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Solar Arc
                Column(modifier = Modifier.weight(1.35f)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp),
                    ) {
                        val pad = 12f
                        val arcW = size.width - pad * 2
                        val arcH = size.height - 14f
                        val horizonY = size.height - 8f

                        // Horizon dashed line
                        drawLine(
                            color = Color.White.copy(alpha = 0.25f),
                            start = Offset(pad, horizonY),
                            end = Offset(size.width - pad, horizonY),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                        )

                        // Semicircle path
                        drawArc(
                            color = Color(0xFFFFD54F).copy(alpha = 0.35f),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(pad, horizonY - arcH),
                            size = Size(arcW, arcH * 2f),
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round),
                        )

                        // Progress arc
                        val sweep = 180f * snapshot.daylightProgress.coerceIn(0f, 1f)
                        drawArc(
                            color = Color(0xFFFFD54F),
                            startAngle = 180f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(pad, horizonY - arcH),
                            size = Size(arcW, arcH * 2f),
                            style = Stroke(width = 4f, cap = StrokeCap.Round),
                        )

                        // Sun dot on arc
                        val angleRad = PI * (1.0 - snapshot.daylightProgress.coerceIn(0f, 1f))
                        val cx = pad + arcW / 2f + (arcW / 2f) * cos(angleRad).toFloat()
                        val cy = horizonY - arcH * sin(angleRad).toFloat()
                        drawCircle(color = Color(0x66FFD54F), radius = 12f, center = Offset(cx, cy))
                        drawCircle(color = Color(0xFFFFF59D), radius = 6.5f, center = Offset(cx, cy))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "↑ ${snapshot.sunriseLabel}",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                        )
                        Text(
                            text = "↓ ${snapshot.sunsetLabel}",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                        )
                    }
                }

                // Moon Phase block
                Column(
                    modifier = Modifier.weight(0.85f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(modifier = Modifier.size(44.dp)) {
                        val r = size.minDimension / 2f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(color = Color(0xFF1A2D4F), radius = r, center = c)
                        val litRatio = snapshot.moonIllumination / 100f
                        drawCircle(
                            color = Color(0xFFFFF4C2),
                            radius = r * (0.45f + 0.55f * litRatio).coerceIn(0.35f, 1f),
                            center = Offset(c.x - r * (1f - litRatio) * 0.25f, c.y),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = snapshot.moonPhaseName,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${snapshot.moonIllumination}% lit",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun ExpandedMetricsGrid(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    unit: TempUnit,
    windUnit: WindUnit = WindUnit.KMH,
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
            ExtraMetricTile(
                icon = Icons.Rounded.Air,
                label = "Wind & Gusts",
                value = "${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                detail = "${snapshot.windCompass} • Gusts ${snapshot.windGustsKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            val pressureArrow = when (snapshot.pressureTrend) {
                "Rising" -> "↑ Rising • Clearing"
                "Falling" -> "↓ Falling • Unsettled"
                else -> when {
                    snapshot.pressureHpa >= 1020 -> "→ Steady • Settled"
                    snapshot.pressureHpa <= 1002 -> "→ Steady • Low"
                    else -> "→ Steady • Normal"
                }
            }
            ExtraMetricTile(
                icon = Icons.Rounded.Compress,
                label = "Pressure",
                value = "${snapshot.pressureHpa} hPa",
                detail = pressureArrow,
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val dewComfort = when {
                snapshot.dewPointC <= 9 -> "Crisp"
                snapshot.dewPointC <= 15 -> "Comfy"
                snapshot.dewPointC <= 19 -> "Humid"
                else -> "Muggy"
            }
            ExtraMetricTile(
                icon = Icons.Rounded.WaterDrop,
                label = "Humidity & Dew",
                value = "${snapshot.humidity}%",
                detail = "Dew ${snapshot.dewPointC.formatTemp(unit)}° • $dewComfort",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            val uvDetail = when {
                snapshot.uvSafetyAdvice.isNotBlank() && snapshot.uvPeakLabel.isNotBlank() ->
                    "${snapshot.uvSafetyAdvice} (${snapshot.uvPeakLabel})"
                snapshot.uvSafetyAdvice.isNotBlank() -> snapshot.uvSafetyAdvice
                snapshot.uvIndex >= 6f -> "High • SPF 50+"
                snapshot.uvIndex >= 3f -> "Moderate • SPF 30+"
                else -> "Low • No SPF needed"
            }
            ExtraMetricTile(
                icon = Icons.Rounded.WbSunny,
                label = "UV & Sun Safety",
                value = String.format(Locale.US, "%.1f", snapshot.uvIndex),
                detail = uvDetail,
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExtraMetricTile(
                icon = Icons.Rounded.Visibility,
                label = "Visibility & Sky",
                value = "${snapshot.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel}",
                detail = "${snapshot.cloudCoverPct}% cloud cover",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            ExtraMetricTile(
                icon = Icons.Rounded.Thermostat,
                label = "Feels Like",
                value = "${snapshot.feelsLikeC.formatTemp(unit)}°",
                detail = "Actual ${snapshot.tempC.formatTemp(unit)}° • ${snapshot.windCompass} ${snapshot.windDirectionDeg}°",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ExtraMetricTile(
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
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun NextHourRainCard(
    points: List<MinutelyRainPoint>,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val maxMm = (points.maxOfOrNull { it.precipMm } ?: 0f).coerceAtLeast(0.5f)
    val firstRainIdx = points.indexOfFirst { it.precipMm >= 0.05f }
    val headline = when {
        firstRainIdx == 0 -> {
            val clearIdx = points.indexOfFirst { it.precipMm < 0.05f }
            if (clearIdx > 0) "Rain easing in ~${clearIdx * 15} min" else "Steady rain for the next hour"
        }
        firstRainIdx > 0 -> "Rain starting in ~${firstRainIdx * 15} min"
        else -> "Dry for the next hour"
    }
    val peakMm = points.maxOfOrNull { it.precipMm } ?: 0f
    val intensityLabel = when {
        peakMm >= 2.5f -> "Heavy"
        peakMm >= 0.8f -> "Moderate"
        else -> "Light"
    }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = Color(0xFF4FC3F7),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = headline,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF4FC3F7).copy(alpha = 0.22f),
                ) {
                    Text(
                        text = "$intensityLabel • 15m",
                        color = Color(0xFFB3E5FC),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                points.forEach { pt ->
                    val frac = (pt.precipMm / maxMm).coerceIn(0f, 1f)
                    val barColor = when {
                        pt.precipMm >= 2.5f -> Color(0xFF29B6F6)
                        pt.precipMm >= 0.6f -> Color(0xFF4FC3F7)
                        pt.precipMm >= 0.05f -> Color(0xFF81D4FA)
                        else -> Color.White.copy(alpha = 0.16f)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (pt.precipMm >= 0.05f) String.format(Locale.getDefault(), "%.1f", pt.precipMm) else "—",
                            color = Color.White.copy(alpha = if (pt.precipMm >= 0.05f) 0.90f else 0.45f),
                            fontSize = 10.sp,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((46f * frac.coerceAtLeast(if (pt.precipMm >= 0.05f) 0.18f else 0.08f)).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(barColor),
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = pt.label,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontWeight = if (pt.label == "Now") FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

private data class ActivityRating(
    val title: String,
    val badge: String,
    val badgeColor: Color,
    val detail: String,
    val icon: ImageVector,
)

@Composable
fun OutdoorActivityCard(
    snapshot: WeatherSnapshot,
    windUnit: WindUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val isWet = snapshot.condition == WeatherCondition.DRIZZLE ||
        snapshot.condition == WeatherCondition.LIGHT_RAIN ||
        snapshot.condition == WeatherCondition.RAINY ||
        snapshot.condition == WeatherCondition.THUNDERSTORM ||
        snapshot.condition == WeatherCondition.SNOWY
    val isClearSky = snapshot.condition == WeatherCondition.SUNNY ||
        snapshot.condition == WeatherCondition.CLEAR_NIGHT ||
        snapshot.condition == WeatherCondition.GOLDEN_HOUR

    val stargazing = when {
        isWet || snapshot.condition == WeatherCondition.FOGGY -> ActivityRating(
            "Stargazing", "Poor", Color(0xFFFF6E6E),
            "Obscured sky conditions", Icons.Rounded.AutoAwesome,
        )
        isClearSky && snapshot.moonIllumination <= 45 -> ActivityRating(
            "Stargazing", "Great", Color(0xFF69F0AE),
            "Clear sky • ${snapshot.moonIllumination}% moon", Icons.Rounded.AutoAwesome,
        )
        isClearSky -> ActivityRating(
            "Stargazing", "Good", Color(0xFF4FC3F7),
            "Clear • bright ${snapshot.moonIllumination}% moon", Icons.Rounded.AutoAwesome,
        )
        else -> ActivityRating(
            "Stargazing", "Fair", Color(0xFFFFD54F),
            "Patchy cloud cover", Icons.Rounded.AutoAwesome,
        )
    }

    val running = when {
        snapshot.condition == WeatherCondition.THUNDERSTORM || snapshot.windGustsKmh >= 55 -> ActivityRating(
            "Running", "Poor", Color(0xFFFF6E6E),
            "Severe gusts or storm", Icons.AutoMirrored.Rounded.DirectionsRun,
        )
        isWet || snapshot.tempC <= 1 || snapshot.tempC >= 30 || snapshot.windKmh >= 35 -> ActivityRating(
            "Running", "Fair", Color(0xFFFFD54F),
            if (isWet) "Wet & slick underfoot" else "Dress for ${snapshot.tempC}°C", Icons.AutoMirrored.Rounded.DirectionsRun,
        )
        else -> ActivityRating(
            "Running", "Great", Color(0xFF69F0AE),
            "Comfortable air & breeze", Icons.AutoMirrored.Rounded.DirectionsRun,
        )
    }

    val laundry = when {
        isWet || snapshot.humidity >= 85 -> ActivityRating(
            "Laundry", "Poor", Color(0xFFFF6E6E),
            if (isWet) "Active precipitation" else "High ${snapshot.humidity}% humidity", Icons.Rounded.Checkroom,
        )
        snapshot.condition == WeatherCondition.SUNNY && snapshot.humidity <= 65 -> ActivityRating(
            "Laundry", "Great", Color(0xFF69F0AE),
            "Fast sun & breeze drying", Icons.Rounded.Checkroom,
        )
        else -> ActivityRating(
            "Laundry", "Fair", Color(0xFFFFD54F),
            "${snapshot.humidity}% humidity • ${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}", Icons.Rounded.Checkroom,
        )
    }

    val driving = when {
        snapshot.condition == WeatherCondition.FOGGY || snapshot.visibilityKm <= 4 || snapshot.condition == WeatherCondition.THUNDERSTORM -> ActivityRating(
            "Driving", "Poor", Color(0xFFFF6E6E),
            "Low ${snapshot.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel} visibility", Icons.Rounded.DirectionsCar,
        )
        isWet || snapshot.windGustsKmh >= 48 -> ActivityRating(
            "Driving", "Fair", Color(0xFFFFD54F),
            if (isWet) "Wet roads — allow braking" else "Strong crosswind gusts", Icons.Rounded.DirectionsCar,
        )
        else -> ActivityRating(
            "Driving", "Great", Color(0xFF69F0AE),
            "Clear ${snapshot.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel} visibility", Icons.Rounded.DirectionsCar,
        )
    }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Outdoor & Comfort",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActivityMiniTile(stargazing, Modifier.weight(1f))
                ActivityMiniTile(running, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActivityMiniTile(laundry, Modifier.weight(1f))
                ActivityMiniTile(driving, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActivityMiniTile(
    rating: ActivityRating,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = rating.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = rating.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(rating.badgeColor.copy(alpha = 0.22f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = rating.badge,
                    color = rating.badgeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = rating.detail,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}
