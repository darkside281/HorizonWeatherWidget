package com.horizon.weather.ui.weather

import android.annotation.SuppressLint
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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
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
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherAlert
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.formatTemp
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
                            text = "RainViewer animated precipitation • ${snapshot.locationName}",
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

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0A1D38))
                    .clickable(onClick = onOpenFullscreen),
            ) {
                if (isPreview) {
                    RadarPreviewPlaceholder(
                        locationName = snapshot.locationName,
                        accent = palette.precipBarTop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    RainViewerRadarWebView(
                        latitude = snapshot.latitude,
                        longitude = snapshot.longitude,
                        interactive = false,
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

                RainViewerRadarWebView(
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                    interactive = true,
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
private fun RainViewerRadarWebView(
    latitude: Double,
    longitude: Double,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val html = remember(latitude, longitude, interactive) {
        buildRadarHtml(latitude, longitude, interactive)
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setBackgroundColor(android.graphics.Color.parseColor("#0A1D38"))
                loadDataWithBaseURL("https://tilecache.rainviewer.com/", html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != "$latitude,$longitude,$interactive") {
                webView.tag = "$latitude,$longitude,$interactive"
                webView.loadDataWithBaseURL("https://tilecache.rainviewer.com/", html, "text/html", "UTF-8", null)
            }
        },
    )
}

private fun buildRadarHtml(lat: Double, lon: Double, interactive: Boolean): String = """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  html, body, #map { margin:0; padding:0; width:100%; height:100%; background:#0a1d38; font-family: sans-serif; }
  .hud { position:fixed; bottom:10px; left:10px; right:10px; z-index:999; display:flex; gap:8px; align-items:center;
         background:rgba(7,20,41,0.82); color:#fff; padding:8px 12px; border-radius:14px; border:1px solid rgba(255,255,255,0.2); font-size:12px; }
  .btn { background:#39c4f0; color:#071429; border:none; border-radius:10px; padding:5px 10px; font-weight:700; cursor:pointer; }
</style>
</head>
<body>
<div id="map"></div>
${if (interactive) """<div class="hud"><button class="btn" id="toggle">Pause</button><span id="stamp">Loading radar...</span></div>""" else ""}
<script>
  var map = L.map('map', { zoomControl: ${if (interactive) "true" else "false"}, attributionControl: false }).setView([$lat, $lon], 7);
  L.tileLayer('https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png', { maxZoom: 14 }).addTo(map);
  L.circleMarker([$lat, $lon], { radius: 6, color: '#ffffff', fillColor: '#39c4f0', fillOpacity: 1, weight: 2 }).addTo(map);

  var frames = [], layers = {}, idx = 0, playing = true, timer = null;
  fetch('https://api.rainviewer.com/public/weather-maps.json')
    .then(r => r.json())
    .then(data => {
      var host = data.host;
      frames = (data.radar.past || []).concat(data.radar.nowcast || []);
      if (!frames.length) return;
      function show(i) {
        Object.values(layers).forEach(l => l.setOpacity(0));
        var f = frames[i];
        if (!layers[f.path]) {
          layers[f.path] = L.tileLayer(host + f.path + '/256/{z}/{x}/{y}/2/1_1.png', { opacity: 0.72, zIndex: 10 }).addTo(map);
        }
        layers[f.path].setOpacity(0.72);
        var el = document.getElementById('stamp');
        if (el) el.textContent = new Date(f.time * 1000).toLocaleTimeString([], {hour:'2-digit', minute:'2-digit'});
      }
      show(frames.length - 1);
      timer = setInterval(() => { if (playing) { idx = (idx + 1) % frames.length; show(idx); } }, 650);
      var btn = document.getElementById('toggle');
      if (btn) btn.onclick = () => { playing = !playing; btn.textContent = playing ? 'Pause' : 'Play'; };
    }).catch(() => {
      var el = document.getElementById('stamp');
      if (el) el.textContent = 'Radar unavailable offline';
    });
</script>
</body>
</html>
""".trimIndent()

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
                value = "${snapshot.windKmh} km/h",
                detail = "${snapshot.windCompass} • Gusts ${snapshot.windGustsKmh} km/h",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            ExtraMetricTile(
                icon = Icons.Rounded.Compress,
                label = "Pressure",
                value = "${snapshot.pressureHpa} hPa",
                detail = when {
                    snapshot.pressureHpa >= 1020 -> "High & settled"
                    snapshot.pressureHpa <= 1002 -> "Low • Unsettled"
                    else -> "Normal steady"
                },
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExtraMetricTile(
                icon = Icons.Rounded.WaterDrop,
                label = "Humidity",
                value = "${snapshot.humidity}%",
                detail = if (snapshot.humidity > 72) "Humid air" else "Comfortable",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            ExtraMetricTile(
                icon = Icons.Rounded.WbSunny,
                label = "UV Index",
                value = String.format(Locale.US, "%.1f", snapshot.uvIndex),
                detail = when {
                    snapshot.uvIndex >= 6f -> "High • Use SPF"
                    snapshot.uvIndex >= 3f -> "Moderate"
                    else -> "Low"
                },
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
                label = "Visibility",
                value = "${snapshot.visibilityKm} km",
                detail = if (snapshot.visibilityKm >= 15) "Crystal clear" else "Reduced haze",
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
