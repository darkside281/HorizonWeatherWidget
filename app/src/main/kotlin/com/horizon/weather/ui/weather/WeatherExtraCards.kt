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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.horizon.weather.model.AlertSeverity
import com.horizon.weather.model.DailyPoint
import com.horizon.weather.model.DetailTileId
import com.horizon.weather.model.OutdoorTileId
import com.horizon.weather.model.MinutelyRainPoint
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherAlert
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import com.horizon.weather.model.computeMoonPhaseForDate
import com.horizon.weather.model.formatTemp
import com.horizon.weather.model.formatVisibility
import com.horizon.weather.model.formatWind
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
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

            val lifecycleOwner = LocalLifecycleOwner.current
            var isAppInFocus by remember(lifecycleOwner) {
                mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> isAppInFocus = true
                        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isAppInFocus = false
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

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
                if (isPreview || !isAppInFocus) {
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

    val lifecycleOwner = LocalLifecycleOwner.current
    val webViewHolder = remember { arrayOfNulls<WebView>(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewHolder[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    wv.resumeTimers()
                    wv.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    wv.onPause()
                    wv.pauseTimers()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewHolder[0]?.apply {
                onPause()
                pauseTimers()
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewHolder[0] = null
        }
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
                webViewHolder[0] = this
            }
        },
        update = { webView ->
            webViewHolder[0] = webView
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

            // Plain-English pollutant rows (no lab acronyms or µg/m³ units)
            PollutantStatusRow(
                label = "Fine dust & smoke",
                level = when {
                    snapshot.pm25 <= 10f -> "Very low" to Color(0xFF4CD97B)
                    snapshot.pm25 <= 20f -> "Low" to Color(0xFF9BE15D)
                    snapshot.pm25 <= 35f -> "Moderate" to Color(0xFFFFD54F)
                    else -> "High" to Color(0xFFFF5252)
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            PollutantStatusRow(
                label = "Coarse dust & grit",
                level = when {
                    snapshot.pm10 <= 20f -> "Very low" to Color(0xFF4CD97B)
                    snapshot.pm10 <= 40f -> "Low" to Color(0xFF9BE15D)
                    snapshot.pm10 <= 60f -> "Moderate" to Color(0xFFFFD54F)
                    else -> "High" to Color(0xFFFF5252)
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            PollutantStatusRow(
                label = "Traffic & exhaust fumes",
                level = when {
                    snapshot.no2 <= 40f -> "Very low" to Color(0xFF4CD97B)
                    snapshot.no2 <= 90f -> "Low" to Color(0xFF9BE15D)
                    snapshot.no2 <= 140f -> "Moderate" to Color(0xFFFFD54F)
                    else -> "High" to Color(0xFFFF5252)
                },
            )

            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.12f)),
            )
            Spacer(modifier = Modifier.height(12.dp))

            var showPollenDialog by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showPollenDialog = true }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pollen • ${snapshot.pollenLevel}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Hourly & advice",
                        color = Color(0xFF81D4FA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open pollen forecast",
                        tint = Color(0xFF81D4FA),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tree, Grass, and Weed Pollen Breakdown (tap to open detailed pollen sheet)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showPollenDialog = true },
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

            if (showPollenDialog) {
                PollenDetailDialog(
                    snapshot = snapshot,
                    onDismiss = { showPollenDialog = false },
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
                text = when (level) {
                    "None" -> "All clear"
                    "Low" -> "Very mild"
                    "Moderate" -> "Take care"
                    else -> "Stay indoors"
                },
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
fun WeatherBriefCard(
    snapshot: WeatherSnapshot,
    unit: TempUnit,
    windUnit: WindUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    val brief = remember(snapshot, unit, windUnit) {
        val hourNow = LocalTime.now().hour
        val partOfDay = when (hourNow) {
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..20 -> "evening"
            else -> "night"
        }
        val tempWord = when {
            snapshot.tempC <= 2 -> "Cold"
            snapshot.tempC <= 8 -> "Chilly"
            snapshot.tempC <= 14 -> "Cool"
            snapshot.tempC <= 21 -> "Mild"
            snapshot.tempC <= 27 -> "Warm"
            else -> "Hot"
        }
        val skyWord = when (snapshot.condition) {
            WeatherCondition.SUNNY -> "sunny"
            WeatherCondition.PARTLY_CLOUDY -> "partly cloudy"
            WeatherCondition.CLEAR_NIGHT -> "clear"
            WeatherCondition.GOLDEN_HOUR -> "bright"
            WeatherCondition.MOSTLY_CLOUDY -> "cloudy"
            WeatherCondition.OVERCAST -> "overcast"
            WeatherCondition.FOGGY -> "foggy"
            WeatherCondition.DRIZZLE -> "drizzly"
            WeatherCondition.LIGHT_RAIN -> "showery"
            WeatherCondition.RAINY -> "rainy"
            WeatherCondition.SLEET -> "icy and sleety"
            WeatherCondition.THUNDERSTORM -> "stormy"
            WeatherCondition.HAIL -> "stormy with hail"
            WeatherCondition.SNOWY -> "snowy"
            WeatherCondition.HEAVY_SNOW -> "snowy and wintry"
        }

        val next12 = snapshot.hourly.filter { !it.isSunset }.take(12)
        val rainPeak = next12.maxByOrNull { it.precipChance }
        val totalRainMm = next12.sumOf { it.precipMm.toDouble() }.toFloat()
        val isWetNow = snapshot.condition == WeatherCondition.RAINY ||
            snapshot.condition == WeatherCondition.LIGHT_RAIN ||
            snapshot.condition == WeatherCondition.DRIZZLE ||
            snapshot.condition == WeatherCondition.SLEET ||
            snapshot.condition == WeatherCondition.THUNDERSTORM ||
            snapshot.condition == WeatherCondition.HAIL

        val leadSentence = when {
            isWetNow -> "$tempWord and $skyWord $partOfDay — keep a waterproof coat or umbrella handy."
            rainPeak != null && rainPeak.precipChance >= 55 ->
                "$tempWord and $skyWord $partOfDay with rain likely around ${rainPeak.timeLabel}."
            rainPeak != null && rainPeak.precipChance >= 25 ->
                "$tempWord and $skyWord $partOfDay with a slight chance of rain around ${rainPeak.timeLabel}, unlikely to amount to much."
            snapshot.windGustsKmh >= 42 ->
                "$tempWord, breezy and $skyWord $partOfDay with dry skies ahead."
            else ->
                "$tempWord and $skyWord $partOfDay with dry, settled conditions ahead."
        }

        val minNext = (next12.minOfOrNull { it.tempC } ?: snapshot.lowC).formatTemp(unit)
        val maxNext = (next12.maxOfOrNull { it.tempC } ?: snapshot.highC).formatTemp(unit)
        val feelsDisplay = snapshot.feelsLikeC.formatTemp(unit)

        val bullet1 = "${snapshot.condition.label} at the moment, feeling like $feelsDisplay${unit.symbol}."
        val bullet2 = if (minNext == maxNext) {
            "$tempWord for the rest of today around $minNext${unit.symbol}."
        } else {
            "$tempWord for the rest of today with temperatures between $minNext${unit.symbol} – $maxNext${unit.symbol}."
        }
        val bullet3 = when {
            rainPeak != null && rainPeak.precipChance >= 25 -> {
                val amountPhrase = when {
                    totalRainMm >= 6f -> "Steady rainfall is expected."
                    totalRainMm >= 1.5f -> "Light to moderate rainfall is expected."
                    totalRainMm >= 0.2f -> "Only light rainfall is expected."
                    else -> "Little to no measurable rain expected."
                }
                "${rainPeak.precipChance}% chance of rain around ${rainPeak.timeLabel}. $amountPhrase"
            }
            else -> "Dry skies expected for the next 12 hours — no umbrella needed."
        }
        val aqiPhrase = when {
            snapshot.aqiEuropean <= 20 -> "Clean air with very low pollution at the moment."
            snapshot.aqiEuropean <= 40 -> "Low air pollution at the moment."
            snapshot.aqiEuropean <= 60 -> "Moderate air pollution right now."
            else -> "Elevated air pollution — sensitive groups take care."
        }
        val bullet4 = if (snapshot.lowC <= 1) {
            "Overnight low near ${snapshot.lowC.formatTemp(unit)}${unit.symbol} — watch for morning frost. $aqiPhrase"
        } else {
            "Air quality: $aqiPhrase"
        }

        leadSentence to listOf(bullet1, bullet2, bullet3, bullet4)
    }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF81D4FA),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Weather brief",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse brief" else "Expand brief",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = brief.first,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
            )

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    brief.second.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "•",
                                color = Color(0xFF81D4FA),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            Text(
                                text = line,
                                color = Color.White.copy(alpha = 0.84f),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodaysTemperatureCard(
    snapshot: WeatherSnapshot,
    unit: TempUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val diffC = snapshot.yesterdayTempDiffC ?: return
    val diffAbs = if (unit == TempUnit.FAHRENHEIT) {
        abs((diffC * 9.0 / 5.0).toInt())
    } else {
        abs(diffC)
    }
    val headline = when {
        diffAbs <= 1 && diffC >= 0 -> "About the same as yesterday"
        diffC > 1 -> "Warmer than yesterday"
        diffC < -1 -> "Cooler than yesterday"
        else -> "About the same as yesterday"
    }
    val deltaText = when {
        diffC > 0 -> "${diffAbs}°↑"
        diffC < 0 -> "${diffAbs}°↓"
        else -> "0°"
    }
    val deltaTint = when {
        diffC > 0 -> Color(0xFFFFD54F)
        diffC < 0 -> Color(0xFF81D4FA)
        else -> Color.White
    }

    GlassWeatherCard(palette = palette, modifier = modifier) {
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
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Today's Temperature",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = headline,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = deltaText,
                color = deltaTint,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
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
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.US) }
    val sunStats = remember(snapshot.sunriseLabel, snapshot.sunsetLabel, snapshot.isDay) {
        runCatching {
            val sr = LocalTime.parse(snapshot.sunriseLabel.trim().uppercase(Locale.US), timeFmt)
            val ss = LocalTime.parse(snapshot.sunsetLabel.trim().uppercase(Locale.US), timeFmt)
            val now = LocalTime.now()
            val dayMins = Duration.between(sr, ss).toMinutes().coerceAtLeast(1)
            val nightMins = (24 * 60L - dayMins).coerceAtLeast(1)
            fun fmtDur(mins: Long): String = "${mins / 60}h ${String.format(Locale.US, "%02d", mins % 60)}m"
            val isCurrentlyDay = !now.isBefore(sr) && now.isBefore(ss)
            if (isCurrentlyDay) {
                val rem = Duration.between(now, ss).toMinutes().coerceAtLeast(0)
                Triple("Daylight duration", fmtDur(dayMins), "Daylight remaining" to fmtDur(rem))
            } else {
                val rem = if (now.isBefore(sr)) {
                    Duration.between(now, sr).toMinutes()
                } else {
                    (24 * 60L - Duration.between(sr, now).toMinutes())
                }.coerceAtLeast(0)
                Triple("Night duration", fmtDur(nightMins), "Night remaining" to fmtDur(rem))
            }
        }.getOrNull()
    }

    val lunarMeta = remember(snapshot.sunriseLabel, snapshot.sunsetLabel) {
        val today = LocalDate.now()
        val knownNewMoon = LocalDate.of(2000, 1, 6)
        val synodic = 29.53058867
        val daysSince = ChronoUnit.DAYS.between(knownNewMoon, today).toDouble()
        val ageDays = (((daysSince % synodic) + synodic) % synodic)
        val ageInt = ageDays.toInt().coerceIn(0, 29)
        // Approximate moonrise/moonset: each lunar day lags the sun by ~49 minutes
        val lagMins = (ageDays * 48.8).toLong()
        val sr = runCatching { LocalTime.parse(snapshot.sunriseLabel.trim().uppercase(Locale.US), timeFmt) }.getOrDefault(LocalTime.of(7, 30))
        val ss = runCatching { LocalTime.parse(snapshot.sunsetLabel.trim().uppercase(Locale.US), timeFmt) }.getOrDefault(LocalTime.of(16, 30))
        val moonrise = sr.plusMinutes(lagMins)
        val moonset = ss.plusMinutes(lagMins)
        val now = LocalTime.now()
        val moonSpanMins = Duration.between(moonrise, moonset).toMinutes().let { if (it <= 0) it + 24 * 60 else it }.coerceAtLeast(1)
        val sinceRise = Duration.between(moonrise, now).toMinutes().let { if (it < 0) it + 24 * 60 else it }
        val moonProg = (sinceRise.toFloat() / moonSpanMins.toFloat()).coerceIn(0f, 1f)
        val isMoonUp = sinceRise in 0..moonSpanMins
        val minsSinceSet = (sinceRise - moonSpanMins).coerceAtLeast(0)
        val minsUntilRise = (24 * 60L - sinceRise).coerceAtLeast(0)
        val parkAtRise = !isMoonUp && minsUntilRise < minsSinceSet
        val riseStr = moonrise.format(timeFmt).lowercase()
        val setStr = moonset.format(timeFmt).lowercase()
        Triple(
            ageInt,
            riseStr to setStr,
            Triple(isMoonUp, moonProg, parkAtRise),
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Full-Width Sun & Daylight/Night Duration Card
        GlassWeatherCard(palette = palette) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                if (sunStats != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = sunStats.first,
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 11.sp,
                            )
                            Text(
                                text = sunStats.second,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = sunStats.third.first,
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 11.sp,
                            )
                            Text(
                                text = sunStats.third.second,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.12f)),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                ) {
                    val padX = 24f
                    val startX = padX
                    val endX = size.width - padX
                    val baseY = size.height - 8f
                    val peakY = 12f
                    val prog = snapshot.daylightProgress.coerceIn(0f, 1f)

                    // Full subtle silver-white solar arc
                    val fullArc = Path().apply {
                        moveTo(startX, baseY)
                        quadraticTo(size.width / 2f, peakY - (baseY - peakY) * 0.45f, endX, baseY)
                    }
                    drawPath(
                        path = fullArc,
                        color = Color.White.copy(alpha = 0.28f),
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                    )

                    // Golden elapsed portion of the arc up to daylightProgress
                    val ctrlX = size.width / 2f
                    val ctrlY = peakY - (baseY - peakY) * 0.45f
                    fun quadPt(t: Float): Offset {
                        val u = 1f - t
                        val x = u * u * startX + 2f * u * t * ctrlX + t * t * endX
                        val y = u * u * baseY + 2f * u * t * ctrlY + t * t * baseY
                        return Offset(x, y)
                    }
                    if (prog > 0.01f) {
                        val steps = 28
                        val litArc = Path().apply {
                            val p0 = quadPt(0f)
                            moveTo(p0.x, p0.y)
                            for (s in 1..steps) {
                                val pt = quadPt(prog * (s.toFloat() / steps))
                                lineTo(pt.x, pt.y)
                            }
                        }
                        drawPath(
                            path = litArc,
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0x66FFD54F), Color(0xFFFFCA28)),
                                startX = startX,
                                endX = endX,
                            ),
                            style = Stroke(width = 3.8f, cap = StrokeCap.Round),
                        )
                    }

                    // Glowing sun marker riding the arc
                    val sunPt = quadPt(prog)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x88FFD54F), Color.Transparent),
                            center = sunPt,
                            radius = 18f,
                        ),
                        radius = 18f,
                        center = sunPt,
                    )
                    drawCircle(color = Color(0xFFFFD54F), radius = 8.5f, center = sunPt)
                    drawCircle(color = Color(0xFFFFF8E1), radius = 4.2f, center = sunPt)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "☀ Sunrise",
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 11.sp,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = snapshot.sunriseLabel,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "🌇 Sunset",
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 11.sp,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = snapshot.sunsetLabel,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // 2. Full-Width Moon Phase + Age + Moonrise/Moonset Arc Card (tap to open 28-day Lunar Calendar)
        var showLunarCalendar by remember { mutableStateOf(false) }
        GlassWeatherCard(
            palette = palette,
            modifier = Modifier
                .clip(RoundedCornerShape(26.dp))
                .clickable { showLunarCalendar = true },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(modifier = Modifier.size(48.dp)) {
                        val r = size.minDimension / 2f - 2f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val illum = (snapshot.moonIllumination.coerceIn(0, 100) / 100f)
                        val isWaning = snapshot.moonPhaseName.contains("Waning", ignoreCase = true) ||
                            snapshot.moonPhaseName.contains("Last", ignoreCase = true)

                        val moonRect = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
                        val moonClip = Path().apply { addOval(moonRect) }
                        val darkDisc = Color(0xFF2B3A4E)
                        val litDisc = Color(0xFFE8EEF5)

                        clipPath(moonClip) {
                            drawCircle(color = darkDisc, radius = r, center = c)
                            when {
                                illum >= 0.96f -> drawCircle(color = litDisc, radius = r, center = c)
                                illum <= 0.04f -> drawCircle(
                                    color = Color.White.copy(alpha = 0.35f),
                                    radius = r - 1f,
                                    center = c,
                                    style = Stroke(width = 1.6f),
                                )
                                else -> {
                                    val rx = (r * abs(1f - 2f * illum)).coerceAtLeast(0.5f)
                                    val ovalTopLeft = Offset(c.x - rx, c.y - r)
                                    val ovalSize = Size(rx * 2f, r * 2f)
                                    if (!isWaning) {
                                        drawArc(litDisc, -90f, 180f, true, Offset(moonRect.left, moonRect.top), moonRect.size)
                                        drawOval(if (illum < 0.5f) darkDisc else litDisc, ovalTopLeft, ovalSize)
                                    } else {
                                        drawArc(litDisc, 90f, 180f, true, Offset(moonRect.left, moonRect.top), moonRect.size)
                                        drawOval(if (illum < 0.5f) darkDisc else litDisc, ovalTopLeft, ovalSize)
                                    }
                                }
                            }
                            val maria = Color(0xFF7B8FA6).copy(alpha = 0.20f)
                            drawCircle(maria, r * 0.22f, Offset(c.x - r * 0.20f, c.y - r * 0.16f))
                            drawCircle(maria, r * 0.15f, Offset(c.x + r * 0.24f, c.y + r * 0.18f))
                            drawCircle(maria, r * 0.11f, Offset(c.x + r * 0.06f, c.y - r * 0.36f))
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.moonPhaseName,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Age: ${lunarMeta.first} ${if (lunarMeta.first == 1) "day" else "days"}",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Illumination",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                        )
                        Text(
                            text = "${snapshot.moonIllumination}%",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open lunar calendar",
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Dashed Moon Arc with Moonrise & Moonset times
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padX = 24f
                        val startX = padX
                        val endX = size.width - padX
                        val baseY = size.height - 8f
                        val peakY = 10f
                        val ctrlX = size.width / 2f
                        val ctrlY = peakY - (baseY - peakY) * 0.45f

                        val moonArc = Path().apply {
                            moveTo(startX, baseY)
                            quadraticTo(ctrlX, ctrlY, endX, baseY)
                        }
                        drawPath(
                            path = moonArc,
                            color = Color(0xFFFFF176).copy(alpha = if (lunarMeta.third.first) 0.55f else 0.28f),
                            style = Stroke(
                                width = 2.6f,
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                            ),
                        )
                        if (lunarMeta.third.first) {
                            val t = lunarMeta.third.second
                            val u = 1f - t
                            val mx = u * u * startX + 2f * u * t * ctrlX + t * t * endX
                            val my = u * u * baseY + 2f * u * t * ctrlY + t * t * baseY
                            drawCircle(Color(0x66FFF176), radius = 12f, center = Offset(mx, my))
                            drawCircle(Color(0xFFFFF59D), radius = 6.5f, center = Offset(mx, my))
                        } else {
                            // Soft dimmed moon marker parked at Moonrise (left) or Moonset (right)
                            val parked = Offset(if (lunarMeta.third.third) startX else endX, baseY)
                            drawCircle(Color(0x33FFF176), radius = 10f, center = parked)
                            drawCircle(Color(0xB3DCE6F2), radius = 5.5f, center = parked)
                        }
                    }
                    if (!lunarMeta.third.first) {
                        Text(
                            text = if (lunarMeta.third.third) {
                                "Rises at ${lunarMeta.second.first}"
                            } else {
                                "Set at ${lunarMeta.second.second}"
                            },
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🌙 Moonrise", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                        Text(lunarMeta.second.first, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "Lunar calendar ›",
                        color = Color(0xFF81D4FA),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🌑 Moonset", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                        Text(lunarMeta.second.second, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (showLunarCalendar) {
            LunarCalendarDialog(onDismiss = { showLunarCalendar = false })
        }
    }
}

@Composable
fun ExpandedMetricsGrid(
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    unit: TempUnit,
    windUnit: WindUnit = WindUnit.KMH,
    tileOrder: List<DetailTileId> = DetailTileId.defaultOrder,
    hiddenTiles: Set<DetailTileId> = emptySet(),
    modifier: Modifier = Modifier,
) {
    val visibleTiles = tileOrder.filter { it !in hiddenTiles }
    if (visibleTiles.isEmpty()) return

    val pressurePlain = when (snapshot.pressureTrend) {
        "Rising" -> "Improving weather"
        "Falling" -> "Rain or clouds likely"
        else -> when {
            snapshot.pressureHpa >= 1020 -> "Calm & settled"
            snapshot.pressureHpa <= 1002 -> "Unsettled weather"
            else -> "Steady conditions"
        }
    }
    val visPlain = when {
        snapshot.visibilityKm >= 15 -> "Crystal clear view"
        snapshot.visibilityKm >= 8 -> "Good visibility"
        snapshot.visibilityKm >= 3 -> "Hazy in distance"
        else -> "Foggy — drive carefully"
    }

    @Composable
    fun RenderDetailTile(tile: DetailTileId, tileModifier: Modifier) {
        when (tile) {
            DetailTileId.UV_INDEX -> UvMeterTile(
                uvIndex = snapshot.uvIndex,
                safetyAdvice = snapshot.uvSafetyAdvice,
                palette = palette,
                modifier = tileModifier,
            )
            DetailTileId.HUMIDITY -> HumidityBarTile(
                humidity = snapshot.humidity,
                palette = palette,
                modifier = tileModifier,
            )
            DetailTileId.WIND -> WindCompassTile(
                windKmh = snapshot.windKmh,
                windGustsKmh = snapshot.windGustsKmh,
                windDirectionDeg = snapshot.windDirectionDeg,
                windUnit = windUnit,
                palette = palette,
                modifier = tileModifier,
            )
            DetailTileId.DEW_POINT -> DewPointTile(
                dewPointC = snapshot.dewPointC,
                unit = unit,
                palette = palette,
                modifier = tileModifier,
            )
            DetailTileId.PRESSURE -> PressureDialTile(
                pressureHpa = snapshot.pressureHpa,
                trendLabel = pressurePlain,
                palette = palette,
                modifier = tileModifier,
            )
            DetailTileId.VISIBILITY -> ExtraMetricTile(
                icon = Icons.Rounded.Visibility,
                label = "Visibility",
                subtitle = visPlain,
                value = "${snapshot.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel}",
                detail = "${snapshot.cloudCoverPct}% cloud cover",
                palette = palette,
                modifier = tileModifier,
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        visibleTiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RenderDetailTile(pair[0], Modifier.weight(1f))
                if (pair.size == 2) {
                    RenderDetailTile(pair[1], Modifier.weight(1f))
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun UvMeterTile(
    uvIndex: Float,
    safetyAdvice: String,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val uvInt = uvIndex.toInt().coerceIn(0, 11)
    val levelLabel = when {
        uvIndex >= 8f -> "Very High"
        uvIndex >= 6f -> "High"
        uvIndex >= 3f -> "Moderate"
        else -> "Low"
    }
    val plainAdvice = when {
        safetyAdvice.isNotBlank() && uvIndex >= 3f -> safetyAdvice
        uvIndex >= 8f -> "Avoid midday sun • SPF 50+"
        uvIndex >= 6f -> "Sunscreen & shade advised"
        uvIndex >= 3f -> "Wear SPF 30+ outside"
        else -> "Safe — no SPF needed"
    }
    val badgeColor = when {
        uvIndex >= 8f -> Color(0xFFAB47BC)
        uvIndex >= 6f -> Color(0xFFFF7043)
        uvIndex >= 3f -> Color(0xFFFFB300)
        else -> Color(0xFF66BB6A)
    }

    GlassWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "UV index",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = plainAdvice,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    lineHeight = 15.sp,
                )
            }

            Column {
                Text(
                    text = levelLabel,
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Full-spectrum UV rainbow bar with circled numeric badge
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val fraction = (uvIndex / 11f).coerceIn(0.06f, 0.94f)
                    val badgeSize = 22.dp
                    val travel = (maxWidth - badgeSize).coerceAtLeast(0.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF4CAF50),
                                        Color(0xFFFFEB3B),
                                        Color(0xFFFF9800),
                                        Color(0xFFF44336),
                                        Color(0xFFAB47BC),
                                    )
                                )
                            ),
                    )
                    Surface(
                        shape = CircleShape,
                        color = badgeColor,
                        border = BorderStroke(2.dp, Color.White),
                        modifier = Modifier
                            .offset(x = travel * fraction)
                            .size(badgeSize),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$uvInt",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HumidityBarTile(
    humidity: Int,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val clamped = humidity.coerceIn(0, 100)
    val plainFeel = when {
        clamped < 35 -> "Dry air"
        clamped <= 65 -> "Feels comfortable"
        clamped <= 80 -> "Slightly damp"
        else -> "Very damp & sticky"
    }

    GlassWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Humidity",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = plainFeel,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    lineHeight = 15.sp,
                )
            }

            Column {
                Text(
                    text = "$clamped%",
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((clamped / 100f).coerceIn(0.08f, 1f))
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFE1F5FE), Color(0xFF4FC3F7))
                                    )
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WindCompassTile(
    windKmh: Int,
    windGustsKmh: Int,
    windDirectionDeg: Int,
    windUnit: WindUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val plainFeel = when {
        windKmh < 10 -> "Calm & still"
        windKmh < 22 -> "Light breeze"
        windKmh < 38 -> "It's breezy"
        windKmh < 55 -> "Windy outside"
        else -> "Very strong gusts"
    }

    GlassWeatherCard(palette = palette, modifier = modifier.height(194.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Wind",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = plainFeel,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier.size(82.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val ringR = size.minDimension / 2f - 5f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.24f),
                        radius = ringR,
                        center = c,
                        style = Stroke(width = 7f),
                    )
                    // Cardinal tick marks (Red North marker at top)
                    val cardinals = listOf(0.0, 90.0, 180.0, 270.0)
                    cardinals.forEachIndexed { idx, deg ->
                        val rad = Math.toRadians(deg - 90.0)
                        val p1 = Offset(c.x + (cos(rad) * (ringR - 4f)).toFloat(), c.y + (sin(rad) * (ringR - 4f)).toFloat())
                        val p2 = Offset(c.x + (cos(rad) * (ringR + 4f)).toFloat(), c.y + (sin(rad) * (ringR + 4f)).toFloat())
                        drawLine(
                            color = if (idx == 0) Color(0xFFFF5252) else Color.White.copy(alpha = 0.70f),
                            start = p1,
                            end = p2,
                            strokeWidth = if (idx == 0) 3.2f else 2.0f,
                            cap = StrokeCap.Round,
                        )
                    }
                    // Directional pointer triangle pointing where wind is blowing toward (+180°)
                    val rad = Math.toRadians(((windDirectionDeg + 180) % 360).toDouble() - 90.0)
                    val tipR = ringR - 6f
                    val baseR = ringR - 15f
                    val tip = Offset(c.x + (cos(rad) * tipR).toFloat(), c.y + (sin(rad) * tipR).toFloat())
                    val leftAng = rad - 0.19
                    val rightAng = rad + 0.19
                    val pL = Offset(c.x + (cos(leftAng) * baseR).toFloat(), c.y + (sin(leftAng) * baseR).toFloat())
                    val pR = Offset(c.x + (cos(rightAng) * baseR).toFloat(), c.y + (sin(rightAng) * baseR).toFloat())
                    val arrow = Path().apply {
                        moveTo(tip.x, tip.y)
                        lineTo(pL.x, pL.y)
                        lineTo(pR.x, pR.y)
                        close()
                    }
                    drawPath(arrow, color = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${windKmh.formatWind(windUnit)}",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = windUnit.speedLabel,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                    )
                }
            }

            Text(
                text = "Gusts ${windGustsKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DewPointTile(
    dewPointC: Int,
    unit: TempUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val plainFeel = when {
        dewPointC <= 9 -> "Crisp & fresh air"
        dewPointC <= 15 -> "Comfortable air"
        dewPointC <= 19 -> "Noticeable humidity"
        else -> "Sticky & muggy"
    }
    val subNote = when {
        dewPointC <= 9 -> "Light, dry feel outside"
        dewPointC <= 15 -> "Pleasant for most people"
        dewPointC <= 19 -> "Air feels slightly heavy"
        else -> "Humid & warm feel"
    }

    GlassWeatherCard(palette = palette, modifier = modifier.height(194.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Dew point",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = plainFeel,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    lineHeight = 16.sp,
                )
            }

            Column {
                Text(
                    text = "${dewPointC.formatTemp(unit)}°",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subNote,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExtraMetricTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    value: String,
    detail: String,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    GlassWeatherCard(palette = palette, modifier = modifier.height(168.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
            Column {
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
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
}

@Composable
private fun PressureDialTile(
    pressureHpa: Int,
    trendLabel: String,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    GlassWeatherCard(palette = palette, modifier = modifier.height(168.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Compress,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pressure",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier.size(76.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension / 2f - 2f
                    val innerR = outerR - 8f
                    val ticks = 28
                    // 240-degree sweep from 150° to 390°
                    val startDeg = 150.0
                    val sweepDeg = 240.0
                    val norm = ((pressureHpa - 965f) / 80f).coerceIn(0f, 1f)
                    val activeTick = (norm * (ticks - 1)).toInt()

                    for (i in 0 until ticks) {
                        val deg = startDeg + (i.toDouble() / (ticks - 1)) * sweepDeg
                        val rad = Math.toRadians(deg)
                        val isPointer = i == activeTick
                        val rIn = if (isPointer) innerR - 4f else innerR
                        val start = Offset(c.x + (cos(rad) * rIn).toFloat(), c.y + (sin(rad) * rIn).toFloat())
                        val end = Offset(c.x + (cos(rad) * outerR).toFloat(), c.y + (sin(rad) * outerR).toFloat())
                        drawLine(
                            color = if (isPointer) Color(0xFF4FC3F7) else Color.White.copy(alpha = if (i <= activeTick) 0.55f else 0.22f),
                            start = start,
                            end = end,
                            strokeWidth = if (isPointer) 3.4f else 1.7f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$pressureHpa",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = when {
                            pressureHpa >= 1020 -> "High"
                            pressureHpa <= 1002 -> "Low"
                            else -> "Normal"
                        },
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                    )
                }
            }
            Text(
                text = trendLabel,
                color = Color.White.copy(alpha = 0.72f),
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
    tileOrder: List<OutdoorTileId> = OutdoorTileId.defaultOrder,
    hiddenTiles: Set<OutdoorTileId> = emptySet(),
    modifier: Modifier = Modifier,
) {
    val visibleAll = tileOrder.filter { it !in hiddenTiles }
    if (visibleAll.isEmpty()) return
    val isWet = snapshot.condition == WeatherCondition.DRIZZLE ||
        snapshot.condition == WeatherCondition.LIGHT_RAIN ||
        snapshot.condition == WeatherCondition.RAINY ||
        snapshot.condition == WeatherCondition.SLEET ||
        snapshot.condition == WeatherCondition.THUNDERSTORM ||
        snapshot.condition == WeatherCondition.HAIL ||
        snapshot.condition == WeatherCondition.SNOWY ||
        snapshot.condition == WeatherCondition.HEAVY_SNOW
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
        snapshot.condition == WeatherCondition.SLEET ||
            snapshot.condition == WeatherCondition.HEAVY_SNOW ||
            snapshot.condition == WeatherCondition.HAIL ||
            (snapshot.tempC <= 0 && isWet) -> ActivityRating(
            "Driving", "Poor", Color(0xFFFF6E6E),
            "Icy roads — drive with care", Icons.Rounded.DirectionsCar,
        )
        snapshot.condition == WeatherCondition.FOGGY || snapshot.visibilityKm <= 4 || snapshot.condition == WeatherCondition.THUNDERSTORM -> ActivityRating(
            "Driving", "Poor", Color(0xFFFF6E6E),
            "Low ${snapshot.visibilityKm.formatVisibility(windUnit)} ${windUnit.distLabel} visibility", Icons.Rounded.DirectionsCar,
        )
        snapshot.tempC <= 0 || (snapshot.tempC <= 1 && snapshot.humidity >= 80) -> ActivityRating(
            "Driving", "Caution", Color(0xFFFFD54F),
            "Watch for frost & icy patches", Icons.Rounded.DirectionsCar,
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

    val next12 = snapshot.hourly.filter { !it.isSunset }.take(12)
    val likelyRainHour = next12.firstOrNull { it.precipChance >= 55 || it.precipMm >= 0.4f }
    val possibleRainHour = next12.firstOrNull { it.precipChance in 30..54 }
    val tooWindyForUmbrella = snapshot.windGustsKmh >= 42
    val (umbrellaBadge, umbrellaColor, umbrellaDetail) = when {
        isWet || (likelyRainHour != null && likelyRainHour.timeLabel == "Now") -> Triple(
            if (tooWindyForUmbrella) "Wear a coat" else "Take one",
            Color(0xFF4FC3F7),
            if (tooWindyForUmbrella) "Rain & strong gusts — waterproof coat is better" else "Raining right now — take an umbrella",
        )
        likelyRainHour != null -> Triple(
            if (tooWindyForUmbrella) "Coat advised" else "Take one",
            Color(0xFF4FC3F7),
            if (tooWindyForUmbrella) {
                "Windy rain around ${likelyRainHour.timeLabel} — bring a waterproof coat"
            } else {
                "Rain likely around ${likelyRainHour.timeLabel} (${likelyRainHour.precipChance}%)"
            },
        )
        possibleRainHour != null -> Triple(
            "Just in case",
            Color(0xFFFFD54F),
            "Light showers possible around ${possibleRainHour.timeLabel} (${possibleRainHour.precipChance}%)",
        )
        else -> Triple(
            "Not needed",
            Color(0xFF69F0AE),
            "Leave it at home — dry skies ahead",
        )
    }

    val showUmbrella = OutdoorTileId.UMBRELLA in visibleAll
    val activityMap = mapOf(
        OutdoorTileId.STARGAZING to stargazing,
        OutdoorTileId.RUNNING to running,
        OutdoorTileId.LAUNDRY to laundry,
        OutdoorTileId.DRIVING to driving,
    )
    val orderedActivities = visibleAll
        .filter { it != OutdoorTileId.UMBRELLA }
        .mapNotNull { activityMap[it] }

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Outdoor & Comfort",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )

            if (showUmbrella) {
                Spacer(modifier = Modifier.height(12.dp))
                // Dedicated plain-English Umbrella check for the day
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Umbrella,
                            contentDescription = null,
                            tint = umbrellaColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Umbrella",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = umbrellaDetail,
                                color = Color.White.copy(alpha = 0.76f),
                                fontSize = 11.sp,
                                maxLines = 2,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(umbrellaColor.copy(alpha = 0.22f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = umbrellaBadge,
                            color = umbrellaColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            orderedActivities.chunked(2).forEachIndexed { rowIdx, pair ->
                Spacer(modifier = Modifier.height(if (!showUmbrella && rowIdx == 0) 12.dp else 10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActivityMiniTile(pair[0], Modifier.weight(1f))
                    if (pair.size == 2) {
                        ActivityMiniTile(pair[1], Modifier.weight(1f))
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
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

@Composable
private fun PollutantStatusRow(
    label: String,
    level: Pair<String, Color>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(level.second),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 12.sp,
            )
        }
        Text(
            text = level.first,
            color = level.second,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun WindForecastCard(
    snapshot: WeatherSnapshot,
    windUnit: WindUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val speedDisplay = snapshot.windKmh.formatWind(windUnit)
    val gustDisplay = snapshot.windGustsKmh.formatWind(windUnit)
    val unitStr = windUnit.speedLabel

    // 7-segment Beaufort-style visual scale: Calm -> Hurricane force
    val segmentIndex = when {
        snapshot.windKmh < 8 -> 0
        snapshot.windKmh < 19 -> 1
        snapshot.windKmh < 32 -> 2
        snapshot.windKmh < 48 -> 3
        snapshot.windKmh < 68 -> 4
        snapshot.windKmh < 95 -> 5
        else -> 6
    }
    val segmentColors = listOf(
        Color(0xFF8BC34A),
        Color(0xFFCDDC39),
        Color(0xFFFFCA28),
        Color(0xFFFF9800),
        Color(0xFFFF5722),
        Color(0xFFE53935),
        Color(0xFF9C27B0),
    )

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Wind: next hour",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when {
                        snapshot.windKmh < 10 -> "Calm"
                        snapshot.windKmh < 22 -> "Light breeze"
                        snapshot.windKmh < 38 -> "Breezy"
                        snapshot.windKmh < 58 -> "Windy"
                        else -> "Very strong"
                    },
                    color = Color(0xFFB3E5FC),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val blowingDeg = (snapshot.windDirectionDeg + 180) % 360
                    val blowingCompass = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[((blowingDeg + 22.5) / 45.0).toInt() % 8]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Blowing", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, modifier = Modifier.width(82.dp))
                        Text(blowingCompass, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Speed", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, modifier = Modifier.width(82.dp))
                        Text("$speedDisplay $unitStr", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Max gusts", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, modifier = Modifier.width(82.dp))
                        Text("$gustDisplay $unitStr", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // N / E / S / W Compass Ring with inner speed circle & directional arrow
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension / 2f - 10f
                        val innerR = outerR * 0.56f

                        // 4 quadrant arcs leaving gaps for N / E / S / W letters
                        val arcTopLeft = Offset(c.x - outerR, c.y - outerR)
                        val arcSize = Size(outerR * 2f, outerR * 2f)
                        listOf(-72f, 18f, 108f, 198f).forEach { startAngle ->
                            drawArc(
                                color = Color.White.copy(alpha = 0.35f),
                                startAngle = startAngle,
                                sweepAngle = 54f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = 2.6f, cap = StrokeCap.Round),
                            )
                        }

                        // Inner circle around speed
                        drawCircle(
                            color = Color.White.copy(alpha = 0.32f),
                            radius = innerR,
                            center = c,
                            style = Stroke(width = 2.4f),
                        )

                        // Bright lime-yellow directional arrow pointing where wind is blowing toward (+180°)
                        val rad = Math.toRadians(((snapshot.windDirectionDeg + 180) % 360).toDouble() - 90.0)
                        val tipR = outerR - 3f
                        val baseR = innerR + 6f
                        val tip = Offset(c.x + (cos(rad) * tipR).toFloat(), c.y + (sin(rad) * tipR).toFloat())
                        val pL = Offset(c.x + (cos(rad - 0.22) * baseR).toFloat(), c.y + (sin(rad - 0.22) * baseR).toFloat())
                        val pR = Offset(c.x + (cos(rad + 0.22) * baseR).toFloat(), c.y + (sin(rad + 0.22) * baseR).toFloat())
                        val arrow = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(pL.x, pL.y)
                            lineTo(pR.x, pR.y)
                            close()
                        }
                        drawPath(arrow, color = Color(0xFFC6FF00))
                    }

                    Text("N", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopCenter))
                    Text("S", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomCenter))
                    Text("W", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterStart))
                    Text("E", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterEnd))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$speedDisplay",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = unitStr,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Pointer arrow above active segment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                segmentColors.indices.forEach { idx ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (idx == segmentIndex) {
                            Text("▼", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                segmentColors.forEach { segColor ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(segColor),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Calm", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                Text("Hurricane force", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun HistoricalDayCard(
    snapshot: WeatherSnapshot,
    unit: TempUnit,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val year = snapshot.lastYearYear ?: return
    val low = snapshot.lastYearLowC ?: return
    val high = snapshot.lastYearHighC ?: return

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "On This Day in $year",
                        color = Color.White.copy(alpha = 0.74f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Historical temperatures",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Low", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                    Text(
                        text = "${low.formatTemp(unit)}°",
                        color = Color(0xFF81D4FA),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("High", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                    Text(
                        text = "${high.formatTemp(unit)}°",
                        color = Color(0xFFFFAB70),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun PollenDetailDialog(
    snapshot: WeatherSnapshot,
    onDismiss: () -> Unit,
) {
    var selectedDay by remember { mutableStateOf(0) }
    val day2Label = remember {
        LocalDate.now().plusDays(2).format(DateTimeFormatter.ofPattern("EEE d", Locale.US)).uppercase(Locale.US)
    }
    val dayTabs = listOf("TODAY", "TOMORROW", day2Label)
    val dayPoints = remember(snapshot.hourlyPollen, selectedDay) {
        snapshot.hourlyPollen.filter { it.dayOffset == selectedDay }
    }
    val maxGrains = maxOf(snapshot.pollen.treeGrains, snapshot.pollen.grassGrains, snapshot.pollen.weedGrains)
    val severityFrac = (maxGrains / 120f).coerceIn(0.04f, 0.96f)
    val advice = when {
        maxGrains <= 0 -> "No pollen detected right now — comfortable outdoors for hay fever sufferers."
        maxGrains <= 15 -> "Low pollen levels — most people with hay fever should feel fine."
        maxGrains <= 50 -> "Moderate pollen — consider sunglasses or antihistamines if sensitive."
        else -> "High pollen levels — keep windows closed and rinse off after time outdoors."
    }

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
                        Text("Pollen Forecast", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(snapshot.locationName, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Today / Tomorrow / Day 3 tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    dayTabs.forEachIndexed { idx, title ->
                        val active = selectedDay == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) Color(0xFF39C4F0) else Color.Transparent)
                                .clickable { selectedDay = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title,
                                color = if (active) Color(0xFF07182E) else Color.White.copy(alpha = 0.80f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Overall pollen severity gauge + plain hay-fever advice
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.07f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Overall Pollen: ${snapshot.pollenLevel}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val knobSize = 16.dp
                            val travel = (maxWidth - knobSize).coerceAtLeast(0.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFFCFD8DC), Color(0xFF81C784), Color(0xFFFFD54F), Color(0xFFFF7043), Color(0xFFE53935))
                                        )
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = travel * severityFrac)
                                    .size(knobSize)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = advice,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (dayPoints.isEmpty()) {
                        Text(
                            text = "Pull to refresh on the main screen to load hourly pollen data.",
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp,
                        )
                    } else {
                        dayPoints.forEach { pt ->
                            val dominant = when {
                                pt.grassGrains >= pt.treeGrains && pt.grassGrains >= pt.weedGrains && pt.grassGrains > 0 ->
                                    "Grass" to pt.grassGrains
                                pt.treeGrains >= pt.weedGrains && pt.treeGrains > 0 ->
                                    "Tree" to pt.treeGrains
                                pt.weedGrains > 0 ->
                                    "Weed" to pt.weedGrains
                                else -> "None" to 0
                            }
                            val levelStr = when {
                                dominant.second <= 0 -> "None"
                                dominant.second <= 15 -> "Low"
                                dominant.second <= 50 -> "Moderate"
                                else -> "High"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(pt.timeLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(56.dp))
                                Text(levelStr, color = if (dominant.second > 50) Color(0xFFFF8A65) else Color(0xFFB3E5FC), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (dominant.second <= 0) "All clear" else "${dominant.first} pollen",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp,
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
fun LunarCalendarDialog(
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    val days = remember(today) { (0L until 28L).map { today.plusDays(it) } }
    // Pad the first week so Sunday = col 0 .. Saturday = col 6
    val leadingBlanks = remember(today) { today.dayOfWeek.value % 7 }
    val cells = remember(days, leadingBlanks) { List<LocalDate?>(leadingBlanks) { null } + days }
    val weeks = remember(cells) { cells.chunked(7) }

    val nextFullMoon = remember(days) {
        days.firstOrNull { computeMoonPhaseForDate(it).first == "Full Moon" }
    }
    val nextNewMoon = remember(days) {
        days.firstOrNull { computeMoonPhaseForDate(it).first == "New Moon" }
    }
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale.US) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF141E33),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Lunar Calendar", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Next 28 days of moon phases", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Day of week headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { d ->
                        Text(
                            text = d,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                weeks.forEach { week ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                    ) {
                        for (col in 0 until 7) {
                            val date = week.getOrNull(col)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (date != null) {
                                    val (phaseName, illumPct) = computeMoonPhaseForDate(date)
                                    val isToday = date == today
                                    Text(
                                        text = "${date.dayOfMonth}",
                                        color = if (isToday) Color(0xFF4FC3F7) else Color.White.copy(alpha = 0.88f),
                                        fontSize = 12.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Canvas(modifier = Modifier.size(26.dp)) {
                                        val r = size.minDimension / 2f - 1f
                                        val c = Offset(size.width / 2f, size.height / 2f)
                                        val illum = (illumPct.coerceIn(0, 100) / 100f)
                                        val isWaning = phaseName.contains("Waning", ignoreCase = true) ||
                                            phaseName.contains("Last", ignoreCase = true)
                                        val rect = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
                                        val clip = Path().apply { addOval(rect) }
                                        val dark = Color(0xFF3A4D6E)
                                        val lit = Color(0xFFEAF2FC)
                                        clipPath(clip) {
                                            drawCircle(dark, r, c)
                                            when {
                                                illum >= 0.96f -> drawCircle(lit, r, c)
                                                illum <= 0.04f -> drawCircle(Color.White.copy(alpha = 0.25f), r - 0.5f, c, style = Stroke(1f))
                                                else -> {
                                                    val rx = (r * abs(1f - 2f * illum)).coerceAtLeast(0.5f)
                                                    val ovalTL = Offset(c.x - rx, c.y - r)
                                                    val ovalSz = Size(rx * 2f, r * 2f)
                                                    if (!isWaning) {
                                                        drawArc(lit, -90f, 180f, true, Offset(rect.left, rect.top), rect.size)
                                                        drawOval(if (illum < 0.5f) dark else lit, ovalTL, ovalSz)
                                                    } else {
                                                        drawArc(lit, 90f, 180f, true, Offset(rect.left, rect.top), rect.size)
                                                        drawOval(if (illum < 0.5f) dark else lit, ovalTL, ovalSz)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (nextFullMoon != null) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "🌕 Full Moon: ${nextFullMoon.format(shortDateFmt)}",
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                    if (nextNewMoon != null) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "🌑 New Moon: ${nextNewMoon.format(shortDateFmt)}",
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeekendOutlookCard(
    daily: List<DailyPoint>,
    palette: WeatherPalette,
    unit: TempUnit,
    windUnit: WindUnit = WindUnit.KMH,
    onOpenDayHourly: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val weekendData = remember(daily, today) {
        if (daily.size < 2) return@remember null
        val dow = today.dayOfWeek
        val (title, offsets) = when (dow) {
            java.time.DayOfWeek.MONDAY -> "This Weekend" to listOf(4, 5, 6)
            java.time.DayOfWeek.TUESDAY -> "This Weekend" to listOf(3, 4, 5)
            java.time.DayOfWeek.WEDNESDAY -> "This Weekend" to listOf(2, 3, 4)
            java.time.DayOfWeek.THURSDAY -> "This Weekend" to listOf(1, 2, 3)
            java.time.DayOfWeek.FRIDAY -> "This Weekend" to listOf(0, 1, 2)
            java.time.DayOfWeek.SATURDAY -> "This Weekend" to listOf(0, 1)
            java.time.DayOfWeek.SUNDAY -> "Next Weekend" to listOf(5, 6, 7)
        }
        val items = offsets.mapNotNull { idx ->
            val point = daily.getOrNull(idx) ?: return@mapNotNull null
            val date = today.plusDays(idx.toLong())
            val fullName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
            val shortName = if (idx == 0) "Today" else date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US)
            Triple(idx, date to (shortName to fullName), point)
        }
        if (items.isEmpty()) return@remember null

        // Score each weekend day so we can highlight the nicest day in plain English
        fun dayScore(p: DailyPoint): Int {
            var score = 100 - p.precipChance
            when (p.condition) {
                WeatherCondition.SUNNY, WeatherCondition.GOLDEN_HOUR -> score += 28
                WeatherCondition.PARTLY_CLOUDY -> score += 18
                WeatherCondition.MOSTLY_CLOUDY -> score += 6
                WeatherCondition.DRIZZLE, WeatherCondition.LIGHT_RAIN -> score -= 18
                WeatherCondition.RAINY, WeatherCondition.SLEET -> score -= 32
                WeatherCondition.THUNDERSTORM, WeatherCondition.HAIL, WeatherCondition.HEAVY_SNOW -> score -= 45
                else -> Unit
            }
            if (p.windKmh >= 35) score -= 12
            return score
        }

        val scored = items.map { it to dayScore(it.third) }
        val best = scored.maxByOrNull { it.second }!!
        val worst = scored.minByOrNull { it.second }!!
        val bestIdx = if (items.size > 1 && (best.second - worst.second) >= 14) best.first.first else null

        val allDry = items.all { it.third.precipChance < 30 }
        val allWet = items.all { it.third.precipChance >= 50 }
        val minLow = items.minOf { it.third.lowC }
        val bestDayName = best.first.second.second.second
        val worstDayName = worst.first.second.second.second

        val verdict = when {
            allDry -> {
                val sunnyDays = items.any { it.third.condition == WeatherCondition.SUNNY || it.third.condition == WeatherCondition.PARTLY_CLOUDY }
                val base = if (sunnyDays) {
                    "Dry and bright weekend — $bestDayName looks the nicest at ${best.first.third.highC.formatTemp(unit)}${unit.symbol}."
                } else {
                    "Dry and settled weekend — highs around ${best.first.third.highC.formatTemp(unit)}${unit.symbol}."
                }
                if (minLow <= 1) "$base Chilly nights with frost possible." else base
            }
            allWet -> "Unsettled weekend with rain likely — keep a waterproof handy."
            bestIdx != null && worst.first.third.precipChance >= 45 ->
                "$bestDayName is the pick of the weekend — drier and brighter; rain likely $worstDayName."
            bestIdx != null ->
                "$bestDayName looks the best day of the weekend (high ${best.first.third.highC.formatTemp(unit)}${unit.symbol})."
            else -> "Mixed conditions across the weekend — highs near ${best.first.third.highC.formatTemp(unit)}${unit.symbol}."
        }

        val dateFmt = DateTimeFormatter.ofPattern("d MMM", Locale.US)
        val rangeLabel = if (items.size >= 2) {
            "${items.first().second.first.format(dateFmt)} – ${items.last().second.first.format(dateFmt)}"
        } else {
            items.first().second.first.format(dateFmt)
        }

        Triple(title to rangeLabel, verdict, bestIdx to items)
    } ?: return

    val (title, rangeLabel) = weekendData.first
    val verdict = weekendData.second
    val (bestIdx, items) = weekendData.third

    GlassWeatherCard(palette = palette, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = rangeLabel,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = verdict,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { (dayIdx, meta, day) ->
                    val shortName = meta.second.first
                    val isBest = dayIdx == bestIdx
                    val canOpenHourly = dayIdx in 0..6
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isBest) Color(0x2269F0AE) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isBest) Color(0x6669F0AE) else Color.White.copy(alpha = 0.14f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = canOpenHourly) { onOpenDayHourly(dayIdx) },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = shortName,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                if (isBest) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Best",
                                        color = Color(0xFF69F0AE),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            WeatherGlyph(
                                condition = day.condition,
                                size = 26.dp,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${day.highC.formatTemp(unit)}° / ${day.lowC.formatTemp(unit)}°",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "☂ ${day.precipChance}%",
                                color = if (day.precipChance >= 40) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                fontWeight = if (day.precipChance >= 40) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                            )
                            Text(
                                text = "${day.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
