package com.horizon.weather.ui.weather

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalTime
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import com.horizon.weather.model.SeasonalEvent
import com.horizon.weather.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

@Composable
fun IllustratedLandscapeCanvas(
    condition: WeatherCondition,
    palette: WeatherPalette,
    isDay: Boolean = true,
    daylightProgress: Float = 0.68f,
    moonPhaseName: String = "Waxing Crescent",
    moonIllumination: Int = 35,
    windKmh: Int = 10,
    windDirectionDeg: Int = 225,
    tempC: Int = 12,
    skipPrecipitationOverlay: Boolean = false,
    scrollProgressProvider: () -> Float = { 0f },
    seasonalEvent: SeasonalEvent = SeasonalEvent.NONE,
    sceneTapNormalized: Offset? = null,
    sceneTapId: Int = 0,
    modifier: Modifier = Modifier,
) {
    var cabinLightOverride by remember { mutableStateOf<Boolean?>(null) }
    var lastTapKind by remember { mutableStateOf(0) } // 1 = sky, 2 = river, 3 = cabin
    var lastTapPoint by remember { mutableStateOf(Offset(0.5f, 0.3f)) }
    val tapEffectProgress = remember { Animatable(1f) }

    LaunchedEffect(sceneTapId) {
        val tap = sceneTapNormalized ?: return@LaunchedEffect
        if (sceneTapId <= 0) return@LaunchedEffect
        lastTapPoint = tap
        val nearCabin = tap.x in 0.62f..0.92f && tap.y in 0.60f..0.84f
        val inRiver = isPointInRiver(tap.x, tap.y)
        val inSky = isPointInSky(tap.x, tap.y)
        when {
            nearCabin -> {
                val defaultLit = !isDay ||
                    condition == WeatherCondition.CLEAR_NIGHT ||
                    condition == WeatherCondition.GOLDEN_HOUR ||
                    condition == WeatherCondition.THUNDERSTORM ||
                    condition == WeatherCondition.DRIZZLE ||
                    condition == WeatherCondition.LIGHT_RAIN ||
                    condition == WeatherCondition.RAINY ||
                    condition == WeatherCondition.SNOWY ||
                    condition == WeatherCondition.FOGGY
                cabinLightOverride = !(cabinLightOverride ?: defaultLit)
                lastTapKind = 3
            }
            inRiver -> {
                lastTapKind = 2
            }
            inSky -> {
                lastTapKind = 1
            }
            else -> {
                lastTapKind = 0
                return@LaunchedEffect
            }
        }
        tapEffectProgress.snapTo(0f)
        tapEffectProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1050, easing = LinearEasing),
        )
    }

    val nightArcProgress = remember {
        val now = LocalTime.now()
        val hFloat = now.hour + now.minute / 60f
        val raw = if (hFloat >= 18f) (hFloat - 18f) / 12f else (hFloat + 6f) / 12f
        raw.coerceIn(0.10f, 0.90f)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isAppResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isAppResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val infinite = rememberInfiniteTransition(label = "weatherScene")
    val driftState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 38000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cloudDrift",
    )
    val particlePhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particles",
    )
    val smokePhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "chimneySmoke",
    )
    val twinkleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "twinkle",
    )
    val stormClockState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stormClock",
    )

    Canvas(modifier = modifier) {
        val p = scrollProgressProvider().coerceIn(0f, 1f)
        // Skip reading animation states & GPU work when covered by the scroll backdrop
        if (p >= 0.99f) return@Canvas
        val drift = if (isAppResumed) driftState.value else 0.25f
        val particlePhase = if (isAppResumed) particlePhaseState.value else 0f
        val smokePhase = if (isAppResumed) smokePhaseState.value else 0f
        val twinkle = if (isAppResumed) twinkleState.value else 0.5f
        val stormClock = if (isAppResumed) stormClockState.value else 0f
        val w = size.width
        val h = size.height
        // Reference unit keeps cabin, sun, moon, clouds & trees crisp on wide tablets (identical to w on phones)
        val u = minOf(w, h * 0.85f)
        val isWideScreen = w > h * 1.05f
        val effectiveNight = !isDay || condition == WeatherCondition.CLEAR_NIGHT
        val isHeavySnow = condition == WeatherCondition.HEAVY_SNOW
        val isSnowy = condition == WeatherCondition.SNOWY || isHeavySnow
        val isDrizzle = condition == WeatherCondition.DRIZZLE
        val isLightRain = condition == WeatherCondition.LIGHT_RAIN
        val isSleet = condition == WeatherCondition.SLEET
        val isHail = condition == WeatherCondition.HAIL
        val isFrosty = (tempC <= 0 || isSleet) && !isSnowy
        val isRainy = isDrizzle || isLightRain || isSleet || isHail || condition == WeatherCondition.RAINY || condition == WeatherCondition.THUNDERSTORM

        // 1. Multi-stop atmospheric sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to palette.skyTop,
                0.52f to palette.skyMid,
                0.82f to palette.skyHorizon,
                1.0f to palette.lowerBackdropTop,
            ),
            size = size,
        )

        // 2. Celestial elements (stars, aurora, moon, sun, sunbeams, golden saddle sun, storm lightning)
        if (effectiveNight && condition != WeatherCondition.GOLDEN_HOUR && condition != WeatherCondition.SUNNY) {
            if (condition == WeatherCondition.CLEAR_NIGHT || condition == WeatherCondition.SNOWY) {
                val monthNow = java.time.LocalDate.now().monthValue
                if (isSnowy || monthNow == 12 || monthNow == 1 || monthNow == 2) {
                    drawWinterAurora(w, h, drift, twinkle)
                }
            }
            val starAlphaMult = when (condition) {
                WeatherCondition.CLEAR_NIGHT -> 1.0f
                WeatherCondition.PARTLY_CLOUDY -> 0.78f
                WeatherCondition.MOSTLY_CLOUDY, WeatherCondition.SNOWY -> 0.55f
                WeatherCondition.OVERCAST, WeatherCondition.HEAVY_SNOW -> 0.14f
                WeatherCondition.FOGGY, WeatherCondition.DRIZZLE, WeatherCondition.LIGHT_RAIN, WeatherCondition.RAINY, WeatherCondition.SLEET -> 0.25f
                else -> 0.15f
            }
            drawStarfield(w, h * 0.56f, twinkle, starAlphaMult)
            if (condition != WeatherCondition.THUNDERSTORM && condition != WeatherCondition.HAIL && condition != WeatherCondition.OVERCAST) {
                val moonX = if (condition == WeatherCondition.FOGGY) {
                    w * 0.56f
                } else {
                    w * (0.16f + nightArcProgress * 0.68f)
                }
                val moonY = if (condition == WeatherCondition.FOGGY) {
                    h * 0.22f
                } else {
                    h * (0.37f - sin(nightArcProgress * PI).toFloat() * 0.20f)
                }
                drawLiveMoonPhase(
                    center = Offset(moonX, moonY),
                    radius = u * 0.062f,
                    skyColor = palette.skyTop,
                    phaseName = moonPhaseName,
                    illuminationPct = moonIllumination,
                )
            }
        }

        var activeLightningIntensity = 0f
        when (condition) {
            WeatherCondition.SUNNY -> {
                val sunProg = daylightProgress.coerceIn(0.06f, 0.94f)
                val sunCenter = Offset(
                    x = w * (0.14f + sunProg * 0.72f),
                    y = h * (0.40f - sin(sunProg * PI).toFloat() * 0.23f),
                )
                drawSunbeams(sunCenter, w, h)
                drawSunWithHalo(sunCenter, u * 0.080f, palette.celestialGlow)
                drawGlidingBirds(w, h, drift)
            }
            WeatherCondition.GOLDEN_HOUR -> {
                val sunsetX = w * (0.44f + daylightProgress.coerceIn(0f, 1f) * 0.12f)
                val sunsetCenter = Offset(sunsetX, h * 0.55f)
                drawSunbeams(sunsetCenter, w, h)
                drawSunWithHalo(sunsetCenter, u * 0.105f, palette.celestialGlow)
                drawGlidingBirds(w, h, drift)
            }
            WeatherCondition.PARTLY_CLOUDY -> {
                if (!effectiveNight) {
                    val sunProg = daylightProgress.coerceIn(0.06f, 0.94f)
                    val sunCenter = Offset(
                        x = w * (0.14f + sunProg * 0.72f),
                        y = h * (0.40f - sin(sunProg * PI).toFloat() * 0.23f),
                    )
                    drawSunWithHalo(sunCenter, u * 0.072f, palette.celestialGlow)
                }
            }
            WeatherCondition.THUNDERSTORM -> {
                activeLightningIntensity = drawRandomLightning(w, h, stormClock, palette.celestialGlow)
            }
            else -> Unit
        }

        // 2b. Seasonal sky-level effects (Night-only fireworks, sky lanterns, rainbow, bats, Eid crescent shimmer)
        when (seasonalEvent) {
            SeasonalEvent.BONFIRE_NIGHT -> if (effectiveNight) drawFireworks(w, h, stormClock, champagneGoldOnly = false)
            SeasonalEvent.DIWALI -> if (effectiveNight) drawFireworks(w, h, stormClock, champagneGoldOnly = false)
            SeasonalEvent.NEW_YEARS -> {
                if (effectiveNight) drawFireworks(w, h, stormClock, champagneGoldOnly = true)
                drawSkyLanterns(w, h, smokePhase)
            }
            SeasonalEvent.LUNAR_NEW_YEAR -> {
                if (effectiveNight) drawFireworks(w, h, stormClock, champagneGoldOnly = false)
                drawSkyLanterns(w, h, smokePhase)
            }
            SeasonalEvent.EID -> drawEidSkyShimmer(w, h, twinkle, isNight = effectiveNight)
            SeasonalEvent.ST_PATRICKS -> drawValleyRainbow(w, h)
            SeasonalEvent.HALLOWEEN -> drawHalloweenBats(w, h, drift, isNight = effectiveNight)
            else -> Unit
        }

        // 2c. Interactive sky tap effect (drawn BEHIND mountains so it never overlaps peaks)
        val tapP = tapEffectProgress.value
        if (tapP < 0.99f && lastTapKind == 1) {
            val tapPos = Offset(w * lastTapPoint.x, h * lastTapPoint.y)
            val isFireworkHoliday = seasonalEvent == SeasonalEvent.BONFIRE_NIGHT ||
                seasonalEvent == SeasonalEvent.NEW_YEARS ||
                seasonalEvent == SeasonalEvent.DIWALI ||
                seasonalEvent == SeasonalEvent.LUNAR_NEW_YEAR
            when {
                effectiveNight && isFireworkHoliday -> drawInteractiveFireworkBurst(tapPos, w * 0.14f, tapP)
                effectiveNight -> drawInteractiveShootingStar(tapPos, w, h, tapP)
                else -> drawInteractiveBirdFlock(tapPos, w, h, tapP)
            }
        }

        // 3. Soft drifting painterly clouds (seamlessly looping, subtle scroll parallax)
        if (condition != WeatherCondition.CLEAR_NIGHT) {
            translate(top = -p * h * 0.02f) {
                val cloudAlpha = when {
                    effectiveNight && condition == WeatherCondition.OVERCAST -> 0.68f
                    effectiveNight && condition == WeatherCondition.MOSTLY_CLOUDY -> 0.54f
                    effectiveNight && condition == WeatherCondition.PARTLY_CLOUDY -> 0.40f
                    effectiveNight -> 0.36f
                    condition == WeatherCondition.SUNNY -> 0.24f
                    condition == WeatherCondition.PARTLY_CLOUDY -> 0.58f
                    condition == WeatherCondition.GOLDEN_HOUR -> 0.30f
                    condition == WeatherCondition.MOSTLY_CLOUDY -> 0.72f
                    condition == WeatherCondition.OVERCAST -> 0.84f
                    condition == WeatherCondition.THUNDERSTORM || isHail -> 0.60f
                    else -> 0.48f
                }
                val cloudColor = when {
                    effectiveNight && condition == WeatherCondition.FOGGY -> Color(0xFF6B8096)
                    effectiveNight && condition == WeatherCondition.OVERCAST -> Color(0xFF334459)
                    effectiveNight && condition == WeatherCondition.MOSTLY_CLOUDY -> Color(0xFF395074)
                    effectiveNight -> Color(0xFF2C4166)
                    condition == WeatherCondition.GOLDEN_HOUR -> Color(0xFFFFD8B0)
                    condition == WeatherCondition.THUNDERSTORM || isHail -> Color(0xFF3A4C70)
                    condition == WeatherCondition.OVERCAST -> Color(0xFFD5DFE6)
                    condition == WeatherCondition.MOSTLY_CLOUDY -> Color(0xFFF0F5FA)
                    condition == WeatherCondition.DRIZZLE -> Color(0xFFD6E3EE)
                    condition == WeatherCondition.LIGHT_RAIN || isSleet -> Color(0xFFCEE0EE)
                    condition == WeatherCondition.RAINY -> Color(0xFFC5D7E8)
                    else -> Color.White
                }
                val cloudSpan = w * 1.6f
                val cloudOffset = w * 0.30f

                if (condition == WeatherCondition.MOSTLY_CLOUDY || condition == WeatherCondition.OVERCAST) {
                    val isOvercast = condition == WeatherCondition.OVERCAST
                    // Soft atmospheric overcast veil across the upper sky
                    val veilColor = when {
                        effectiveNight && isOvercast -> Color(0xFF1A2433)
                        effectiveNight -> Color(0xFF1F304D)
                        isOvercast -> Color(0xFFB4C2CC)
                        else -> Color(0xFFD9E6F2)
                    }
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                veilColor.copy(alpha = if (isOvercast) 0.52f else if (effectiveNight) 0.24f else 0.22f),
                                veilColor.copy(alpha = if (isOvercast) 0.30f else if (effectiveNight) 0.12f else 0.10f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = h * if (isOvercast) 0.56f else 0.46f,
                        ),
                        size = Size(w, h * if (isOvercast) 0.56f else 0.46f),
                    )

                    // Back high-altitude cloud deck (wider, softer, cooler-shaded)
                    val backColor = when {
                        effectiveNight && isOvercast -> Color(0xFF233042)
                        effectiveNight -> Color(0xFF273B5B)
                        isOvercast -> Color(0xFFA9B7C2)
                        else -> Color(0xFFC7D8E8)
                    }
                    val backSpan = w * 1.85f
                    val backOffset = w * 0.42f
                    val backClouds = listOf(
                        Triple(0.08f, 0.11f, 0.38f),
                        Triple(0.46f, 0.16f, 0.42f),
                        Triple(0.84f, 0.10f, 0.36f),
                        Triple(1.22f, 0.22f, 0.40f),
                        Triple(1.56f, 0.15f, 0.37f),
                    )
                    backClouds.forEach { (xFrac, yFrac, scaleFrac) ->
                        drawCloudCluster(
                            centerX = ((w * xFrac + drift * backSpan) % backSpan) - backOffset,
                            centerY = h * yFrac,
                            scale = u * scaleFrac,
                            color = backColor.copy(alpha = (cloudAlpha * if (isOvercast) 0.85f else 0.68f).coerceAtMost(0.92f)),
                        )
                    }

                    // Mid & foreground layered drifting clouds
                    val frontClouds = listOf(
                        Triple(0.18f, 0.20f, 0.30f),
                        Triple(0.56f, 0.13f, 0.27f),
                        Triple(0.92f, 0.29f, 0.33f),
                        Triple(1.28f, 0.19f, 0.29f),
                        Triple(0.36f, 0.34f, 0.27f),
                    )
                    frontClouds.forEachIndexed { idx, (xFrac, yFrac, scaleFrac) ->
                        val alphaMul = if (idx % 2 == 0) 1.0f else 0.86f
                        drawCloudCluster(
                            centerX = ((w * xFrac + drift * cloudSpan) % cloudSpan) - cloudOffset,
                            centerY = h * yFrac,
                            scale = u * scaleFrac,
                            color = cloudColor.copy(alpha = (cloudAlpha * alphaMul).coerceAtMost(0.90f)),
                        )
                    }
                } else if (condition == WeatherCondition.PARTLY_CLOUDY) {
                    val partlyClouds = listOf(
                        Triple(0.20f, 0.20f, 0.26f),
                        Triple(0.76f, 0.14f, 0.22f),
                        Triple(1.18f, 0.30f, 0.29f),
                        Triple(0.52f, 0.33f, 0.21f),
                    )
                    partlyClouds.forEachIndexed { idx, (xFrac, yFrac, scaleFrac) ->
                        drawCloudCluster(
                            centerX = ((w * xFrac + drift * cloudSpan) % cloudSpan) - cloudOffset,
                            centerY = h * yFrac,
                            scale = u * scaleFrac,
                            color = cloudColor.copy(alpha = cloudAlpha * if (idx % 2 == 0) 1f else 0.82f),
                        )
                    }
                } else {
                    drawCloudCluster(
                        centerX = ((w * 0.25f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                        centerY = h * 0.19f,
                        scale = u * 0.24f,
                        color = cloudColor.copy(alpha = cloudAlpha),
                    )
                    drawCloudCluster(
                        centerX = ((w * 0.95f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                        centerY = h * 0.31f,
                        scale = u * 0.29f,
                        color = cloudColor.copy(alpha = cloudAlpha * 0.88f),
                    )
                    if (condition == WeatherCondition.THUNDERSTORM || isRainy) {
                        drawCloudCluster(
                            centerX = ((w * 0.58f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                            centerY = h * 0.13f,
                            scale = u * 0.21f,
                            color = cloudColor.copy(alpha = cloudAlpha * 0.74f),
                        )
                    }
                }
            }
        }

        // 4. Unified Twin Alpine Mountain Peaks (far depth plane)
        translate(top = -p * h * 0.045f) {
            drawTwinMountains(
                w = w,
                h = h,
                palette = palette,
                isSnowy = isSnowy,
                isGoldenHour = condition == WeatherCondition.GOLDEN_HOUR,
                effectiveNight = effectiveNight,
                isWideScreen = isWideScreen,
            )

            // Soft atmospheric valley mist nestled between the distant peaks and foreground hills
            val valleyMistColor = when {
                condition == WeatherCondition.GOLDEN_HOUR -> Color(0xFFFFD8A8)
                effectiveNight -> Color(0xFF3E5E8A)
                isRainy || condition == WeatherCondition.THUNDERSTORM -> Color(0xFFA8C2D8)
                else -> Color(0xFFE6F3FC)
            }
            val valleyMistAlpha = when {
                condition == WeatherCondition.FOGGY -> 0.34f
                isRainy || condition == WeatherCondition.THUNDERSTORM -> 0.24f
                effectiveNight -> 0.16f
                else -> 0.20f
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        valleyMistColor.copy(alpha = valleyMistAlpha),
                        Color.Transparent,
                    ),
                    startY = h * 0.54f,
                    endY = h * 0.75f,
                ),
                topLeft = Offset(0f, h * 0.54f),
                size = Size(w, h * 0.21f),
            )
        }

        // 5–11. Entire Valley Floor (mid hills, near banks, river, cabin, smoke, pines & foreground meadow)
        // Locked together on one cohesive depth plane so the river stays firmly anchored in its banks
        translate(top = -p * h * 0.095f) {
            val midHillColor = if (isSnowy && isDay) Color(0xFFDCEAF7) else if (isSnowy) Color(0xFF4C688F) else palette.midHill
            val midHillPath = Path().apply {
                moveTo(0f, h * 1.15f)
                lineTo(0f, h * 0.68f)
                cubicTo(w * 0.18f, h * 0.62f, w * 0.34f, h * 0.70f, w * 0.50f, h * 0.68f)
                cubicTo(w * 0.66f, h * 0.66f, w * 0.84f, h * 0.60f, w, h * 0.67f)
                lineTo(w, h * 1.15f)
                close()
            }
            drawPath(midHillPath, color = midHillColor)

            val nearHillColor = if (isSnowy && isDay) Color(0xFFEAF3FC) else if (isSnowy) Color(0xFF395275) else palette.nearHill
            val nearHillPath = Path().apply {
                moveTo(0f, h * 1.15f)
                lineTo(0f, h * 0.73f)
                cubicTo(w * 0.24f, h * 0.68f, w * 0.44f, h * 0.76f, w * 0.70f, h * 0.71f)
                cubicTo(w * 0.86f, h * 0.68f, w * 0.94f, h * 0.72f, w, h * 0.74f)
                lineTo(w, h * 1.15f)
                close()
            }
            drawPath(nearHillPath, color = nearHillColor)

            // Golden rim-light along the hill crest during Golden Hour
            if (condition == WeatherCondition.GOLDEN_HOUR) {
                val rimPath = Path().apply {
                    moveTo(0f, h * 0.73f)
                    cubicTo(w * 0.24f, h * 0.68f, w * 0.44f, h * 0.76f, w * 0.70f, h * 0.71f)
                    cubicTo(w * 0.86f, h * 0.68f, w * 0.94f, h * 0.72f, w, h * 0.74f)
                }
                drawPath(
                    path = rimPath,
                    color = Color(0x99FFD58A),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                )
            }

            // 7. Unified Winding S-Curve Valley River (rain ripples, frost rim, storm flash & clipped interactive water ripple)
            drawValleyRiver(
                w = w,
                h = h,
                condition = condition,
                effectiveNight = effectiveNight,
                isFrosty = isFrosty || isSnowy,
                particlePhase = particlePhase,
                lightningIntensity = activeLightningIntensity,
                interactiveRippleCenter = if (tapP < 0.99f && lastTapKind == 2) Offset(w * lastTapPoint.x, h * lastTapPoint.y) else null,
                interactiveRippleProgress = tapP,
            )

            // Subtle misty rain-spray over the hills during heavier rain or storms
            if (condition == WeatherCondition.RAINY || condition == WeatherCondition.THUNDERSTORM) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFC8DEF0).copy(alpha = if (effectiveNight) 0.09f else 0.14f),
                            Color.Transparent,
                        ),
                        startY = h * 0.62f,
                        endY = h * 0.80f,
                    ),
                    topLeft = Offset(0f, h * 0.62f),
                    size = Size(w, h * 0.18f),
                )
            }

            // Soft snowdrifts banked along the meadow & cabin base when snowy
            if (isSnowy) {
                val driftColor = if (effectiveNight) Color(0x448EB3D6) else Color(0x99FFFFFF)
                drawOval(driftColor, Offset(w * 0.65f, h * 0.745f), Size(w * 0.26f, h * 0.045f))
                drawOval(driftColor, Offset(w * 0.02f, h * 0.735f), Size(w * 0.24f, h * 0.040f))
            }

            // Gentle drifting meadow fireflies on calm clear nights
            if (effectiveNight && !isSnowy && (condition == WeatherCondition.CLEAR_NIGHT || condition == WeatherCondition.MOSTLY_CLOUDY)) {
                drawMeadowFireflies(w, h, drift, twinkle)
            }

            // 8. Animated Rising Chimney Smoke (night themes only, reacts to live wind speed & direction)
            val windFactor = ((windKmh - 8f) / 42f).coerceIn(0f, 1f)
            val windSign = if (windDirectionDeg in 0..179) -1f else 1f
            val cabinX = w * 0.77f
            val cabinY = h * 0.755f
            val cabinScale = u * 0.068f
            val showSmoke = effectiveNight && condition != WeatherCondition.THUNDERSTORM
            if (showSmoke) {
                drawChimneySmoke(
                    chimneyX = cabinX + cabinScale * 0.34f,
                    chimneyTopY = cabinY - cabinScale * 1.18f,
                    scale = cabinScale,
                    phase = smokePhase,
                    isNight = effectiveNight,
                    windFactor = windFactor,
                    windSign = windSign,
                )
            }

            // 9. Unified Detailed Wooden Ridge Cabin (multi-pane glowing windows + porch lantern + snow roof)
            val defaultLitWindows = effectiveNight ||
                condition == WeatherCondition.GOLDEN_HOUR ||
                condition == WeatherCondition.THUNDERSTORM ||
                condition == WeatherCondition.HAIL ||
                condition == WeatherCondition.RAINY ||
                condition == WeatherCondition.SLEET ||
                isSnowy ||
                condition == WeatherCondition.FOGGY
            val isCabinLit = cabinLightOverride ?: defaultLitWindows
            drawDetailedCabin(
                baseX = cabinX,
                baseY = cabinY,
                scale = cabinScale,
                isDay = !effectiveNight,
                litWindows = isCabinLit,
                snowy = isSnowy,
                frosted = isFrosty,
                windowGlow = palette.windowGlow,
            )

            // 9b. Seasonal holiday decorations right beside the cabin
            if (seasonalEvent != SeasonalEvent.NONE) {
                drawSeasonalCabinAdditions(
                    event = seasonalEvent,
                    cabinX = cabinX,
                    cabinY = cabinY,
                    scale = cabinScale,
                    twinkle = twinkle,
                    smokePhase = smokePhase,
                    isNight = effectiveNight || condition == WeatherCondition.GOLDEN_HOUR,
                    snowy = isSnowy,
                )
            }

            // Subtle twinkling frost crystals across the chilled meadow
            if (isFrosty) {
                drawFrostSheen(w, h, twinkle, isNight = effectiveNight)
            }

            // 10. Unified Pine Tree Clusters (sways naturally with live wind speed & storms)
            val effectiveWind = if (condition == WeatherCondition.THUNDERSTORM) maxOf(windFactor, 0.85f) else windFactor
            val windLean = if (effectiveWind > 0.12f) {
                (sin(particlePhase * 2.0 * PI).toFloat() * 4.5f + 4.5f) * effectiveWind * windSign
            } else {
                0f
            }
            val pineColor = palette.treeSilhouette
            drawPineTree(w * 0.06f, h * 0.765f, u * 0.038f, h * 0.115f, pineColor, isSnowy, windLean, isFrosty)
            drawPineTree(w * 0.115f, h * 0.752f, u * 0.030f, h * 0.092f, pineColor.copy(alpha = 0.88f), isSnowy, windLean, isFrosty)
            drawPineTree(w * 0.165f, h * 0.742f, u * 0.023f, h * 0.072f, pineColor.copy(alpha = 0.78f), isSnowy, windLean, isFrosty)
            drawPineTree(w * 0.885f, h * 0.752f, u * 0.034f, h * 0.098f, pineColor, isSnowy, windLean, isFrosty)
            drawPineTree(w * 0.935f, h * 0.762f, u * 0.036f, h * 0.108f, pineColor, isSnowy, windLean, isFrosty)
            drawPineTree(w * 0.655f, h * 0.742f, u * 0.022f, h * 0.065f, pineColor.copy(alpha = 0.76f), isSnowy, windLean, isFrosty)

            // Extra panoramic pine groves on tablets & wide screens so the wider valley feels lush and balanced
            if (isWideScreen) {
                drawPineTree(w * 0.025f, h * 0.758f, u * 0.032f, h * 0.096f, pineColor.copy(alpha = 0.92f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.215f, h * 0.736f, u * 0.021f, h * 0.066f, pineColor.copy(alpha = 0.72f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.455f, h * 0.740f, u * 0.024f, h * 0.074f, pineColor.copy(alpha = 0.74f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.505f, h * 0.748f, u * 0.031f, h * 0.092f, pineColor.copy(alpha = 0.84f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.555f, h * 0.738f, u * 0.022f, h * 0.068f, pineColor.copy(alpha = 0.72f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.615f, h * 0.746f, u * 0.026f, h * 0.078f, pineColor.copy(alpha = 0.80f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.845f, h * 0.746f, u * 0.026f, h * 0.080f, pineColor.copy(alpha = 0.86f), isSnowy, windLean, isFrosty)
                drawPineTree(w * 0.972f, h * 0.756f, u * 0.030f, h * 0.092f, pineColor.copy(alpha = 0.90f), isSnowy, windLean, isFrosty)
            }

            // 11. Foreground meadow blending seamlessly into lower card backdrop
            val fgTopColor = if (isSnowy && isDay) Color(0xFFD5E6F5) else palette.foregroundHill
            val fgPath = Path().apply {
                moveTo(0f, h * 1.15f)
                lineTo(0f, h * 0.86f)
                cubicTo(w * 0.30f, h * 0.82f, w * 0.64f, h * 0.90f, w, h * 0.84f)
                lineTo(w, h * 1.15f)
                close()
            }
            drawPath(
                path = fgPath,
                brush = Brush.verticalGradient(
                    0.0f to fgTopColor,
                    0.62f to palette.lowerBackdropTop,
                    1.0f to palette.lowerBackdropTop,
                    startY = h * 0.82f,
                    endY = h * 1.15f,
                ),
            )

            // Tiny wildflowers on foreground right hill during Sunny / Partly Cloudy Day
            if (!effectiveNight && (condition == WeatherCondition.SUNNY || condition == WeatherCondition.PARTLY_CLOUDY)) {
                drawWildflowers(w, h)
            }
        }

        // 12. Dynamic weather overlays (drizzle mist, rain, sleet, hail, snow, blizzard, fog, or windy gusts)
        val overlayWindSign = if (windDirectionDeg in 0..179) -1f else 1f
        if (!skipPrecipitationOverlay) {
            when {
                isDrizzle -> drawDrizzleMist(w, h, particlePhase, drift, isNight = effectiveNight)
                isLightRain -> drawRainStreaks(w, h * 0.90f, particlePhase, intensity = 0)
                isSleet -> drawSleetMix(w, h * 0.90f, particlePhase)
                condition == WeatherCondition.RAINY -> drawRainStreaks(w, h * 0.90f, particlePhase, intensity = 1)
                condition == WeatherCondition.THUNDERSTORM -> drawRainStreaks(w, h * 0.90f, particlePhase, intensity = 2)
                isHail -> drawHailstorm(w, h * 0.90f, particlePhase)
                isHeavySnow -> drawHeavySnowBlizzard(w, h * 0.90f, particlePhase, overlayWindSign)
                isSnowy -> drawSnowflakes(w, h * 0.90f, particlePhase)
                condition == WeatherCondition.FOGGY -> drawFogLayers(w, h, drift, isNight = effectiveNight)
            }
        } else if (condition == WeatherCondition.FOGGY) {
            drawFogLayers(w, h, drift, isNight = effectiveNight)
        }

        // Automatic windy gusts ribbons & drifting leaves on strong windy days
        if (windKmh >= 30f && !isHeavySnow && condition != WeatherCondition.FOGGY) {
            drawWindyGusts(w, h, particlePhase, drift, overlayWindSign, isNight = effectiveNight)
        }

        // 13. Seasonal atmospheric foreground particles
        when (seasonalEvent) {
            SeasonalEvent.VALENTINES -> drawDriftingPetals(w, h, smokePhase, roseTint = true)
            SeasonalEvent.SPRING_BLOSSOMS -> drawDriftingPetals(w, h, smokePhase, roseTint = false)
            SeasonalEvent.MIDSUMMER -> drawMidsummerFireflies(w, h, smokePhase, twinkle)
            SeasonalEvent.HALLOWEEN -> drawHalloweenAtmosphere(w, h, smokePhase, twinkle, isNight = effectiveNight)
            SeasonalEvent.HOLI -> drawHoliColorClouds(w, h, smokePhase)
            SeasonalEvent.VESAK -> drawVesakRiverLotuses(w, h, smokePhase, twinkle, isNight = effectiveNight)
            SeasonalEvent.DIWALI, SeasonalEvent.EID -> drawGoldenLightMotes(w, h, smokePhase, twinkle, isNight = effectiveNight)
            else -> Unit
        }

        // 14. Interactive cabin light toggle halo
        if (tapP < 0.99f && lastTapKind == 3) {
            val haloA = (1f - tapP) * 0.45f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFD54F).copy(alpha = haloA), Color.Transparent),
                    center = Offset(w * 0.77f, h * 0.72f),
                    radius = w * (0.06f + 0.09f * tapP),
                ),
                radius = w * (0.06f + 0.09f * tapP),
                center = Offset(w * 0.77f, h * 0.72f),
            )
        }
    }
}

private fun DrawScope.drawTwinMountains(
    w: Float,
    h: Float,
    palette: WeatherPalette,
    isSnowy: Boolean,
    isGoldenHour: Boolean,
    effectiveNight: Boolean = false,
    isWideScreen: Boolean = false,
) {
    // Soft distant misty ridge visible through the central valley pass (with extra alpine peak on wide tablets)
    val distantRidge = Path().apply {
        moveTo(w * 0.22f, h)
        lineTo(w * 0.22f, h * 0.65f)
        if (isWideScreen) {
            lineTo(w * 0.38f, h * 0.545f)
            lineTo(w * 0.50f, h * 0.620f)
            lineTo(w * 0.63f, h * 0.535f)
            lineTo(w * 0.78f, h * 0.65f)
        } else {
            quadraticTo(w * 0.40f, h * 0.585f, w * 0.50f, h * 0.625f)
            quadraticTo(w * 0.60f, h * 0.575f, w * 0.75f, h * 0.65f)
        }
        lineTo(w * 0.78f, h)
        close()
    }
    drawPath(distantRidge, color = palette.farMountain.copy(alpha = if (isWideScreen) 0.50f else 0.42f))

    // Main twin alpine peaks meeting in a natural curved V-shaped valley pass
    val mountainPath = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.61f)
        lineTo(w * 0.19f, h * 0.49f)
        lineTo(w * 0.43f, h * 0.645f)
        quadraticTo(w * 0.50f, h * 0.682f, w * 0.57f, h * 0.645f)
        lineTo(w * 0.80f, h * 0.48f)
        lineTo(w, h * 0.58f)
        lineTo(w, h)
        close()
    }
    drawPath(mountainPath, color = palette.farMountain)

    val leftFacet = Path().apply {
        moveTo(w * 0.19f, h * 0.49f)
        lineTo(w * 0.30f, h * 0.685f)
        lineTo(w * 0.50f, h * 0.685f)
        lineTo(w * 0.43f, h * 0.645f)
        close()
    }
    val rightFacet = Path().apply {
        moveTo(w * 0.80f, h * 0.48f)
        lineTo(w * 0.71f, h * 0.685f)
        lineTo(w * 0.50f, h * 0.685f)
        lineTo(w * 0.57f, h * 0.645f)
        close()
    }
    val facetTint = when {
        isGoldenHour -> Color(0x4DFFCA99)
        isSnowy && !effectiveNight -> Color(0x3CDCF0FF)
        effectiveNight -> Color(0x24A8CCFF)
        else -> Color(0x28FFFFFF)
    }
    drawPath(leftFacet, color = facetTint)
    drawPath(rightFacet, color = facetTint)

    // Delicate sunlit / moonlit ridge crest highlight along the twin peaks
    val ridgeColor = when {
        isGoldenHour -> Color(0x88FFD9A6)
        effectiveNight -> Color(0x38DCEBFF)
        isSnowy -> Color(0x66FFFFFF)
        else -> Color(0x33FFFFFF)
    }
    val ridgeLine = Path().apply {
        moveTo(0f, h * 0.61f)
        lineTo(w * 0.19f, h * 0.49f)
        lineTo(w * 0.43f, h * 0.645f)
        quadraticTo(w * 0.50f, h * 0.682f, w * 0.57f, h * 0.645f)
        lineTo(w * 0.80f, h * 0.48f)
        lineTo(w, h * 0.58f)
    }
    drawPath(ridgeLine, color = ridgeColor, style = Stroke(width = 2.2f, cap = StrokeCap.Round))

    val capAlpha = if (isSnowy) 0.92f else 0.52f
    val leftCap = Path().apply {
        moveTo(w * 0.19f, h * 0.49f)
        lineTo(w * 0.12f, h * 0.545f)
        lineTo(w * 0.17f, h * 0.535f)
        lineTo(w * 0.21f, h * 0.55f)
        lineTo(w * 0.26f, h * 0.54f)
        close()
    }
    val rightCap = Path().apply {
        moveTo(w * 0.80f, h * 0.48f)
        lineTo(w * 0.73f, h * 0.535f)
        lineTo(w * 0.78f, h * 0.528f)
        lineTo(w * 0.82f, h * 0.542f)
        lineTo(w * 0.87f, h * 0.532f)
        close()
    }
    val capColor = if (isGoldenHour) Color(0xFFFFE5CC) else Color.White
    drawPath(leftCap, color = capColor.copy(alpha = capAlpha))
    drawPath(rightCap, color = capColor.copy(alpha = capAlpha))
}

private fun DrawScope.drawValleyRiver(
    w: Float,
    h: Float,
    condition: WeatherCondition,
    effectiveNight: Boolean,
    isFrosty: Boolean = false,
    particlePhase: Float,
    lightningIntensity: Float,
    interactiveRippleCenter: Offset? = null,
    interactiveRippleProgress: Float = 1f,
) {
    val riverPath = Path().apply {
        moveTo(w * 0.51f, h * 0.685f)
        cubicTo(w * 0.42f, h * 0.71f, w * 0.24f, h * 0.72f, w * 0.34f, h * 0.765f)
        cubicTo(w * 0.44f, h * 0.80f, w * 0.52f, h * 0.83f, w * 0.26f, h * 0.885f)
        lineTo(w * 0.04f, h * 0.885f)
        cubicTo(w * 0.20f, h * 0.825f, w * 0.26f, h * 0.795f, w * 0.19f, h * 0.760f)
        cubicTo(w * 0.14f, h * 0.730f, w * 0.35f, h * 0.705f, w * 0.48f, h * 0.685f)
        close()
    }

    val (waterTop, waterBottom) = when {
        condition == WeatherCondition.GOLDEN_HOUR -> Color(0xFFFFD085) to Color(0xFFD96B78)
        (condition == WeatherCondition.SNOWY || condition == WeatherCondition.HEAVY_SNOW) && !effectiveNight -> Color(0xFFA8D8F0) to Color(0xFF6BA8CC)
        condition == WeatherCondition.SNOWY || condition == WeatherCondition.HEAVY_SNOW -> Color(0xFF395B82) to Color(0xFF213A5C)
        condition == WeatherCondition.FOGGY && effectiveNight -> Color(0xFF3E5569) to Color(0xFF243545)
        condition == WeatherCondition.FOGGY || condition == WeatherCondition.OVERCAST -> Color(0xFF9DB5C7) to Color(0xFF6B8599)
        effectiveNight -> Color(0xFF1F3B63) to Color(0xFF102240)
        condition == WeatherCondition.DRIZZLE || condition == WeatherCondition.LIGHT_RAIN || condition == WeatherCondition.RAINY || condition == WeatherCondition.SLEET || condition == WeatherCondition.HAIL ->
            Color(0xFF476D8A) to Color(0xFF2B4C69)
        else -> Color(0xFF5EE0FF) to Color(0xFF1F9AD6)
    }

    drawPath(
        path = riverPath,
        brush = Brush.verticalGradient(
            colors = listOf(waterTop, waterBottom),
            startY = h * 0.68f,
            endY = h * 0.89f,
        ),
    )

    // Crystalline frozen ice rim along the river banks when temperatures are freezing
    if (isFrosty) {
        drawPath(
            path = riverPath,
            color = if (effectiveNight) Color(0x66B8E6FF) else Color(0xA6E6F7FF),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
        )
    }

    // Subtle warm amber cabin reflection near the right river bank at night, clipped to the river
    if (effectiveNight) {
        clipPath(riverPath) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x38FFB85C), Color.Transparent),
                    center = Offset(w * 0.42f, h * 0.815f),
                    radius = w * 0.16f,
                ),
                radius = w * 0.16f,
                center = Offset(w * 0.42f, h * 0.815f),
            )
        }
    }

    if (condition == WeatherCondition.DRIZZLE || condition == WeatherCondition.LIGHT_RAIN || condition == WeatherCondition.RAINY || condition == WeatherCondition.SLEET || condition == WeatherCondition.HAIL || condition == WeatherCondition.THUNDERSTORM) {
        val ripples = listOf(
            Triple(0.28f, 0.785f, 0.0f),
            Triple(0.21f, 0.835f, 0.33f),
            Triple(0.32f, 0.820f, 0.66f),
        )
        ripples.forEach { (rx, ry, offset) ->
            val p = (particlePhase + offset) % 1f
            val rW = 6f + p * 22f
            val rH = 2.5f + p * 7f
            val a = (1f - p) * 0.55f
            drawOval(
                color = Color(0xFFD6EEFF).copy(alpha = a),
                topLeft = Offset(w * rx - rW / 2f, h * ry - rH / 2f),
                size = Size(rW, rH),
                style = Stroke(width = 1.4f),
            )
        }
    }

    if (condition == WeatherCondition.THUNDERSTORM && lightningIntensity > 0.05f) {
        drawPath(
            path = riverPath,
            color = Color(0xFF8FE3FF).copy(alpha = (lightningIntensity * 0.42f).coerceIn(0f, 0.5f)),
        )
    }

    // Clip interactive water ripple strictly to the river polygon so it never spills onto grass
    if (interactiveRippleCenter != null && interactiveRippleProgress < 0.99f) {
        clipPath(riverPath) {
            drawInteractiveWaterRipple(interactiveRippleCenter, interactiveRippleProgress)
        }
    }
}

private fun DrawScope.drawChimneySmoke(
    chimneyX: Float,
    chimneyTopY: Float,
    scale: Float,
    phase: Float,
    isNight: Boolean,
    windFactor: Float = 0f,
    windSign: Float = 1f,
) {
    val smokeColor = if (isNight) Color(0xFFB8CCE0) else Color(0xFFF5F9FC)
    val puffs = if (windFactor > 0.45f) 7 else 5
    // Longer horizontal travel in wind naturally speeds up each puff without frantic cycling
    for (i in 0 until puffs) {
        val p = (phase + i / puffs.toFloat()) % 1f
        val rise = p * scale * (2.5f - windFactor * 1.75f)
        val blow = p * scale * (0.55f + windFactor * 3.4f) * windSign
        val curl = sin(p * 2.0 * PI + i).toFloat() * scale * (0.22f * (1f - windFactor * 0.45f))
        val radius = scale * (0.14f + p * 0.32f)
        val rx = radius * (1f + windFactor * 1.15f)
        val ry = radius * (1f - windFactor * 0.32f)
        val alpha = (p * 4f).coerceIn(0f, 1f) *
            ((1f - p) * (1.4f - windFactor * 0.2f)).coerceIn(0f, 1f) *
            (0.42f * (1f - windFactor * 0.22f))
        val cx = chimneyX + blow + curl
        val cy = chimneyTopY - rise
        drawOval(
            color = smokeColor.copy(alpha = alpha),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )
    }
}

private fun DrawScope.drawDetailedCabin(
    baseX: Float,
    baseY: Float,
    scale: Float,
    isDay: Boolean,
    litWindows: Boolean,
    snowy: Boolean,
    frosted: Boolean = false,
    windowGlow: Color,
) {
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = baseX - bodyW / 2f
    val top = baseY - bodyH

    val wallColor = if (isDay && !snowy) Color(0xFF6B442A) else Color(0xFF233245)
    val roofColor = if (isDay && !snowy) Color(0xFF472C1B) else Color(0xFF152030)
    val trimColor = if (isDay && !snowy) Color(0xFF3A2214) else Color(0xFF0E1724)

    drawRect(
        color = roofColor,
        topLeft = Offset(baseX + bodyW * 0.16f, top - scale * 0.52f),
        size = Size(scale * 0.22f, scale * 0.46f),
    )

    drawRect(
        color = wallColor,
        topLeft = Offset(left, top),
        size = Size(bodyW, bodyH),
    )

    for (row in 1..3) {
        val ly = top + bodyH * (row / 4f)
        drawLine(
            color = trimColor.copy(alpha = 0.45f),
            start = Offset(left, ly),
            end = Offset(left + bodyW, ly),
            strokeWidth = 1.2f,
        )
    }

    val roof = Path().apply {
        moveTo(left - scale * 0.20f, top + scale * 0.05f)
        lineTo(baseX, top - scale * 0.62f)
        lineTo(left + bodyW + scale * 0.20f, top + scale * 0.05f)
        close()
    }
    drawPath(roof, color = roofColor)
    if (frosted && !snowy) {
        drawPath(roof, color = Color(0x30CBEBFF))
        val frostEaves = Path().apply {
            moveTo(left - scale * 0.20f, top + scale * 0.05f)
            lineTo(baseX, top - scale * 0.62f)
            lineTo(left + bodyW + scale * 0.20f, top + scale * 0.05f)
        }
        drawPath(
            path = frostEaves,
            color = if (isDay) Color(0xBFDDF4FF) else Color(0x88B8E2FF),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    if (snowy) {
        val roofSnow = Path().apply {
            moveTo(left - scale * 0.24f, top + scale * 0.05f)
            lineTo(baseX, top - scale * 0.67f)
            lineTo(left + bodyW + scale * 0.24f, top + scale * 0.05f)
            lineTo(left + bodyW + scale * 0.14f, top + scale * 0.13f)
            lineTo(baseX, top - scale * 0.48f)
            lineTo(left - scale * 0.14f, top + scale * 0.13f)
            close()
        }
        drawPath(roofSnow, color = Color(0xF5FFFFFF))
        drawRoundRect(
            color = Color(0xF5FFFFFF),
            topLeft = Offset(baseX + bodyW * 0.13f, top - scale * 0.56f),
            size = Size(scale * 0.28f, scale * 0.10f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }

    drawRect(
        color = trimColor,
        topLeft = Offset(left + bodyW * 0.16f, top + bodyH * 0.36f),
        size = Size(bodyW * 0.18f, bodyH * 0.64f),
    )

    val winColor = if (litWindows) windowGlow else Color(0xFF9AC5DB)
    val atticCenter = Offset(baseX, top - scale * 0.20f)
    val win1Center = Offset(left + bodyW * 0.54f, top + bodyH * 0.48f)
    val win2Center = Offset(left + bodyW * 0.80f, top + bodyH * 0.48f)

    if (litWindows) {
        listOf(atticCenter, win1Center, win2Center).forEach { c ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(windowGlow.copy(alpha = 0.45f), Color.Transparent),
                    center = c,
                    radius = scale * 0.65f,
                ),
                radius = scale * 0.65f,
                center = c,
            )
        }
        val lanternCenter = Offset(left + bodyW * 0.08f, top + bodyH * 0.66f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x99FFCB57), Color.Transparent),
                center = lanternCenter,
                radius = scale * 0.55f,
            ),
            radius = scale * 0.55f,
            center = lanternCenter,
        )
        drawCircle(color = Color(0xFFFFE082), radius = scale * 0.075f, center = lanternCenter)
    }

    drawRoundRect(
        color = winColor,
        topLeft = Offset(atticCenter.x - scale * 0.11f, atticCenter.y - scale * 0.11f),
        size = Size(scale * 0.22f, scale * 0.22f),
        cornerRadius = CornerRadius(2f, 2f),
    )
    listOf(win1Center, win2Center).forEach { c ->
        drawRoundRect(
            color = winColor,
            topLeft = Offset(c.x - scale * 0.12f, c.y - scale * 0.14f),
            size = Size(scale * 0.24f, scale * 0.28f),
            cornerRadius = CornerRadius(2f, 2f),
        )
        drawLine(trimColor, Offset(c.x, c.y - scale * 0.14f), Offset(c.x, c.y + scale * 0.14f), 1.3f)
        drawLine(trimColor, Offset(c.x - scale * 0.12f, c.y), Offset(c.x + scale * 0.12f, c.y), 1.3f)
    }
}

private fun DrawScope.drawSunbeams(sunCenter: Offset, w: Float, h: Float) {
    val rayLength = maxOf(w, h) * 0.72f
    // Angles in degrees (0° = right, 90° = straight down, 180° = left) radiating directly from the sun
    val beams = listOf(
        Triple(96.0, 107.0, 0.10f),
        Triple(116.0, 130.0, 0.13f),
        Triple(138.0, 152.0, 0.11f),
        Triple(160.0, 171.0, 0.08f),
    )
    beams.forEach { (startDeg, endDeg, alpha) ->
        val a1 = Math.toRadians(startDeg)
        val a2 = Math.toRadians(endDeg)
        val path = Path().apply {
            moveTo(sunCenter.x, sunCenter.y)
            lineTo(sunCenter.x + (cos(a1) * rayLength).toFloat(), sunCenter.y + (sin(a1) * rayLength).toFloat())
            lineTo(sunCenter.x + (cos(a2) * rayLength).toFloat(), sunCenter.y + (sin(a2) * rayLength).toFloat())
            close()
        }
        drawPath(
            path = path,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF8D6).copy(alpha = alpha), Color.Transparent),
                center = sunCenter,
                radius = rayLength,
            ),
        )
    }
}

private fun DrawScope.drawGlidingBirds(w: Float, h: Float, drift: Float) {
    val span = w * 1.4f
    val birds = listOf(
        Triple(0.32f, 0.24f, 9f),
        Triple(0.38f, 0.22f, 7.5f),
        Triple(0.43f, 0.26f, 6.5f),
    )
    birds.forEach { (bx, by, wing) ->
        val x = ((w * bx + drift * span) % span) - w * 0.2f
        val y = h * by + sin(drift * 8.0 * PI + bx * 10.0).toFloat() * 4f
        val bird = Path().apply {
            moveTo(x - wing, y + 2f)
            quadraticTo(x - wing * 0.45f, y - wing * 0.45f, x, y)
            quadraticTo(x + wing * 0.45f, y - wing * 0.45f, x + wing, y + 2f)
        }
        drawPath(bird, color = Color(0xAA103A5C), style = Stroke(width = 1.8f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawWildflowers(w: Float, h: Float) {
    val flowers = listOf(
        Triple(0.72f, 0.855f, Color(0xFFFFEB3B)),
        Triple(0.76f, 0.870f, Color(0xFFFF8A80)),
        Triple(0.81f, 0.850f, Color(0xFFFFFFFF)),
        Triple(0.85f, 0.865f, Color(0xFFFFD54F)),
        Triple(0.90f, 0.848f, Color(0xFFFF80AB)),
        Triple(0.94f, 0.862f, Color(0xFFFFFFFF)),
    )
    flowers.forEach { (fx, fy, color) ->
        drawCircle(color = color.copy(alpha = 0.85f), radius = 3.2f, center = Offset(w * fx, h * fy))
    }
}

private fun DrawScope.drawSunWithHalo(center: Offset, radius: Float, glowColor: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = 0.58f), Color.Transparent),
            center = center,
            radius = radius * 3.5f,
        ),
        radius = radius * 3.5f,
        center = center,
    )
    drawCircle(
        color = glowColor.copy(alpha = 0.45f),
        radius = radius * 1.45f,
        center = center,
    )
    drawCircle(
        color = Color(0xFFFFFCEB),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawLiveMoonPhase(
    center: Offset,
    radius: Float,
    skyColor: Color,
    phaseName: String,
    illuminationPct: Int,
) {
    val illum = (illuminationPct.coerceIn(0, 100) / 100f)
    val isWaning = phaseName.contains("Waning", ignoreCase = true) ||
        phaseName.contains("Last", ignoreCase = true)

    // Atmospheric lunar halo scaled by live illumination
    val haloAlpha = (0.12f + illum * 0.44f).coerceIn(0.10f, 0.56f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFDCEBFF).copy(alpha = haloAlpha), Color.Transparent),
            center = center,
            radius = radius * 3.1f,
        ),
        radius = radius * 3.1f,
        center = center,
    )

    val moonRect = Rect(
        left = center.x - radius,
        top = center.y - radius,
        right = center.x + radius,
        bottom = center.y + radius,
    )
    val moonClip = Path().apply { addOval(moonRect) }
    val litColor = Color(0xFFF6F9FF)
    // Subtle dark earthshine on the unlit portion of the disc
    val shadowColor = Color(
        red = (skyColor.red * 0.85f + 0.05f).coerceIn(0f, 1f),
        green = (skyColor.green * 0.85f + 0.07f).coerceIn(0f, 1f),
        blue = (skyColor.blue * 0.85f + 0.11f).coerceIn(0f, 1f),
        alpha = 1f,
    )

    clipPath(moonClip) {
        // Base dark earthshine disc
        drawCircle(color = shadowColor, radius = radius, center = center)

        when {
            illum >= 0.96f -> {
                // Full Moon
                drawCircle(color = litColor, radius = radius, center = center)
            }
            illum <= 0.04f -> {
                // New Moon: delicate backlit rim
                drawCircle(
                    color = Color(0x55DCEBFF),
                    radius = radius - 1f,
                    center = center,
                    style = Stroke(width = 1.6f),
                )
            }
            else -> {
                // Spherical terminator projection: rx = radius * |1 - 2 * illum|
                val terminatorRx = (radius * abs(1f - 2f * illum)).coerceAtLeast(0.5f)
                val ellipseTopLeft = Offset(center.x - terminatorRx, center.y - radius)
                val ellipseSize = Size(terminatorRx * 2f, radius * 2f)

                if (!isWaning) {
                    // Waxing: right semicircle is lit
                    drawArc(
                        color = litColor,
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(moonRect.left, moonRect.top),
                        size = moonRect.size,
                    )
                    if (illum < 0.5f) {
                        // Waxing Crescent: carve inner right half-ellipse with shadow
                        drawOval(color = shadowColor, topLeft = ellipseTopLeft, size = ellipseSize)
                    } else {
                        // First Quarter / Waxing Gibbous: add left half-ellipse in lit color
                        drawOval(color = litColor, topLeft = ellipseTopLeft, size = ellipseSize)
                    }
                } else {
                    // Waning: left semicircle is lit
                    drawArc(
                        color = litColor,
                        startAngle = 90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(moonRect.left, moonRect.top),
                        size = moonRect.size,
                    )
                    if (illum < 0.5f) {
                        // Waning Crescent: carve inner left half-ellipse with shadow
                        drawOval(color = shadowColor, topLeft = ellipseTopLeft, size = ellipseSize)
                    } else {
                        // Last Quarter / Waning Gibbous: add right half-ellipse in lit color
                        drawOval(color = litColor, topLeft = ellipseTopLeft, size = ellipseSize)
                    }
                }
            }
        }

        // Subtle lunar maria / crater shading on lit surface
        if (illum > 0.12f) {
            val mariaColor = Color(0xFF9BB2CC).copy(alpha = 0.14f)
            drawCircle(mariaColor, radius * 0.22f, Offset(center.x - radius * 0.22f, center.y - radius * 0.18f))
            drawCircle(mariaColor, radius * 0.16f, Offset(center.x + radius * 0.26f, center.y + radius * 0.14f))
            drawCircle(mariaColor, radius * 0.12f, Offset(center.x + radius * 0.08f, center.y - radius * 0.34f))
        }
    }
}

private fun DrawScope.drawStarfield(width: Float, maxHeight: Float, twinkle: Float, alphaMult: Float = 1f) {
    val stars = listOf(
        Triple(0.12f, 0.14f, 2.2f), Triple(0.24f, 0.22f, 1.6f), Triple(0.36f, 0.10f, 2.5f),
        Triple(0.48f, 0.18f, 1.8f), Triple(0.58f, 0.12f, 2.0f), Triple(0.66f, 0.26f, 1.5f),
        Triple(0.88f, 0.16f, 2.4f), Triple(0.92f, 0.34f, 1.7f), Triple(0.18f, 0.38f, 1.5f),
        Triple(0.42f, 0.32f, 2.1f), Triple(0.54f, 0.40f, 1.4f), Triple(0.82f, 0.42f, 1.9f),
        Triple(0.08f, 0.28f, 1.8f), Triple(0.30f, 0.46f, 1.5f), Triple(0.62f, 0.48f, 2.2f),
    )
    stars.forEachIndexed { idx, (rx, ry, r) ->
        val pulse = 0.45f + 0.55f * sin((twinkle + idx * 0.17f) * PI).toFloat().let { it * it }
        drawCircle(
            color = Color.White.copy(alpha = (pulse * alphaMult).coerceIn(0.05f, 1f)),
            radius = r,
            center = Offset(width * rx, maxHeight * ry),
        )
    }
}

private fun DrawScope.drawCloudCluster(centerX: Float, centerY: Float, scale: Float, color: Color) {
    val left = centerX - scale * 0.62f
    val right = centerX + scale * 0.62f
    val top = centerY - scale * 0.44f
    val bottom = centerY + scale * 0.24f

    val cloud = Path().apply {
        moveTo(left + scale * 0.16f, bottom)
        cubicTo(
            left - scale * 0.04f, bottom,
            left - scale * 0.04f, centerY - scale * 0.10f,
            left + scale * 0.22f, centerY - scale * 0.12f,
        )
        cubicTo(
            centerX - scale * 0.28f, centerY - scale * 0.42f,
            centerX + scale * 0.16f, centerY - scale * 0.46f,
            centerX + scale * 0.26f, centerY - scale * 0.14f,
        )
        cubicTo(
            right + scale * 0.04f, centerY - scale * 0.14f,
            right + scale * 0.04f, bottom,
            right - scale * 0.16f, bottom,
        )
        close()
    }
    // Painted 3-stop body gradient + subtle sunlit top rim and soft underside depth shadow
    val shadedBottom = Color(
        red = (color.red * 0.78f).coerceIn(0f, 1f),
        green = (color.green * 0.82f).coerceIn(0f, 1f),
        blue = (color.blue * 0.88f).coerceIn(0f, 1f),
        alpha = color.alpha * 0.68f,
    )
    clipPath(cloud) {
        drawPath(
            path = cloud,
            brush = Brush.verticalGradient(
                colors = listOf(
                    color,
                    color.copy(alpha = color.alpha * 0.86f),
                    shadedBottom,
                ),
                startY = top,
                endY = bottom,
            ),
        )
        // Soft underside depth band
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, shadedBottom.copy(alpha = (color.alpha * 0.35f).coerceIn(0f, 0.32f))),
                startY = bottom - scale * 0.14f,
                endY = bottom,
            ),
            topLeft = Offset(left, bottom - scale * 0.14f),
            size = Size(right - left, scale * 0.14f),
        )
    }
    // Delicate lit top highlight rim
    val topRim = Path().apply {
        moveTo(left + scale * 0.22f, centerY - scale * 0.12f)
        cubicTo(
            centerX - scale * 0.28f, centerY - scale * 0.42f,
            centerX + scale * 0.16f, centerY - scale * 0.46f,
            centerX + scale * 0.26f, centerY - scale * 0.14f,
        )
    }
    drawPath(
        path = topRim,
        color = Color.White.copy(alpha = (color.alpha * 0.34f).coerceIn(0f, 0.36f)),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawWinterAurora(w: Float, h: Float, drift: Float, twinkle: Float) {
    val sway = sin(drift * 2.0 * PI).toFloat() * w * 0.06f
    val pulse = 0.65f + 0.35f * sin(twinkle * PI).toFloat()
    val ribbon1 = Path().apply {
        moveTo(-w * 0.05f, h * 0.18f)
        cubicTo(
            w * 0.28f + sway, h * 0.08f,
            w * 0.62f - sway, h * 0.24f,
            w * 1.05f, h * 0.12f,
        )
    }
    val ribbon2 = Path().apply {
        moveTo(-w * 0.05f, h * 0.25f)
        cubicTo(
            w * 0.35f - sway, h * 0.16f,
            w * 0.68f + sway, h * 0.29f,
            w * 1.05f, h * 0.19f,
        )
    }
    drawPath(
        path = ribbon1,
        brush = Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                Color(0xFF4ADE80).copy(alpha = 0.13f * pulse),
                Color(0xFF38BDF8).copy(alpha = 0.14f * pulse),
                Color(0xFFA855F7).copy(alpha = 0.10f * pulse),
                Color.Transparent,
            )
        ),
        style = Stroke(width = h * 0.065f, cap = StrokeCap.Round),
    )
    drawPath(
        path = ribbon2,
        brush = Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                Color(0xFF34D399).copy(alpha = 0.09f * pulse),
                Color(0xFF818CF8).copy(alpha = 0.09f * pulse),
                Color.Transparent,
            )
        ),
        style = Stroke(width = h * 0.048f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawMeadowFireflies(w: Float, h: Float, drift: Float, twinkle: Float) {
    val spots = listOf(
        Triple(0.14f, 0.78f, 0.0f),
        Triple(0.26f, 0.83f, 0.18f),
        Triple(0.47f, 0.76f, 0.36f),
        Triple(0.58f, 0.81f, 0.54f),
        Triple(0.66f, 0.77f, 0.72f),
        Triple(0.86f, 0.80f, 0.88f),
    )
    spots.forEachIndexed { idx, (fx, fy, offset) ->
        val glow = sin((twinkle + offset) * PI).toFloat().let { it * it }
        val dx = sin((drift * 2.0 + idx * 0.4) * PI).toFloat() * w * 0.018f
        val dy = cos((drift * 2.0 + idx * 0.6) * PI).toFloat() * h * 0.012f
        val pos = Offset(w * fx + dx, h * fy + dy)
        drawCircle(Color(0xFFFFE57F).copy(alpha = 0.28f * glow), radius = 8.5f, center = pos)
        drawCircle(Color(0xFFFFF59D).copy(alpha = 0.85f * glow), radius = 2.4f, center = pos)
    }
}

private fun DrawScope.drawPineTree(
    baseX: Float,
    baseY: Float,
    halfWidth: Float,
    height: Float,
    color: Color,
    snowy: Boolean = false,
    windLean: Float = 0f,
    frosted: Boolean = false,
) {
    val tipX = baseX + windLean
    val tree = Path().apply {
        moveTo(tipX, baseY - height)
        lineTo(baseX - halfWidth * 0.65f + windLean * 0.55f, baseY - height * 0.52f)
        lineTo(baseX - halfWidth * 0.32f + windLean * 0.55f, baseY - height * 0.52f)
        lineTo(baseX - halfWidth + windLean * 0.15f, baseY - height * 0.12f)
        lineTo(baseX + halfWidth + windLean * 0.15f, baseY - height * 0.12f)
        lineTo(baseX + halfWidth * 0.32f + windLean * 0.55f, baseY - height * 0.52f)
        lineTo(baseX + halfWidth * 0.65f + windLean * 0.55f, baseY - height * 0.52f)
        close()
    }
    drawPath(tree, color = color)
    drawRect(
        color = color,
        topLeft = Offset(baseX - halfWidth * 0.14f, baseY - height * 0.14f),
        size = Size(halfWidth * 0.28f, height * 0.18f),
    )

    if (snowy) {
        val topSnow = Path().apply {
            moveTo(tipX, baseY - height)
            lineTo(baseX - halfWidth * 0.52f + windLean * 0.65f, baseY - height * 0.62f)
            quadraticTo(baseX + windLean * 0.55f, baseY - height * 0.54f, baseX + halfWidth * 0.52f + windLean * 0.65f, baseY - height * 0.62f)
            close()
        }
        drawPath(topSnow, color = Color(0xF0FFFFFF))

        val midSnowLeft = Path().apply {
            moveTo(baseX - halfWidth * 0.42f, baseY - height * 0.45f)
            lineTo(baseX - halfWidth * 0.88f, baseY - height * 0.22f)
            quadraticTo(baseX - halfWidth * 0.50f, baseY - height * 0.18f, baseX - halfWidth * 0.20f, baseY - height * 0.30f)
            close()
        }
        val midSnowRight = Path().apply {
            moveTo(baseX + halfWidth * 0.42f, baseY - height * 0.45f)
            lineTo(baseX + halfWidth * 0.88f, baseY - height * 0.22f)
            quadraticTo(baseX + halfWidth * 0.50f, baseY - height * 0.18f, baseX + halfWidth * 0.20f, baseY - height * 0.30f)
            close()
        }
        drawPath(midSnowLeft, color = Color(0xE0F2F8FF))
        drawPath(midSnowRight, color = Color(0xE0F2F8FF))
    } else if (frosted) {
        // Visible but soft silvery-blue frost dusting on pine tips & upper edges (distinct from heavy white snow)
        val tipFrost = Path().apply {
            moveTo(tipX, baseY - height)
            lineTo(baseX - halfWidth * 0.36f + windLean * 0.72f, baseY - height * 0.74f)
            quadraticTo(baseX + windLean * 0.68f, baseY - height * 0.70f, baseX + halfWidth * 0.36f + windLean * 0.72f, baseY - height * 0.74f)
            close()
        }
        drawPath(tipFrost, color = Color(0x6ED4EEFF))

        val frostRim = Path().apply {
            moveTo(baseX - halfWidth * 0.65f + windLean * 0.55f, baseY - height * 0.52f)
            lineTo(tipX, baseY - height)
            lineTo(baseX + halfWidth * 0.65f + windLean * 0.55f, baseY - height * 0.52f)
        }
        drawPath(
            path = frostRim,
            color = Color(0x88CBEBFF),
            style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val lowerFrostLeft = Path().apply {
            moveTo(baseX - halfWidth * 0.32f + windLean * 0.55f, baseY - height * 0.52f)
            lineTo(baseX - halfWidth + windLean * 0.15f, baseY - height * 0.12f)
        }
        val lowerFrostRight = Path().apply {
            moveTo(baseX + halfWidth * 0.32f + windLean * 0.55f, baseY - height * 0.52f)
            lineTo(baseX + halfWidth + windLean * 0.15f, baseY - height * 0.12f)
        }
        drawPath(lowerFrostLeft, color = Color(0x6ECBEBFF), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
        drawPath(lowerFrostRight, color = Color(0x6ECBEBFF), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawRandomLightning(
    width: Float,
    height: Float,
    stormClock: Float,
    glowColor: Color,
): Float {
    data class StrikeEvent(val start: Float, val xFrac: Float, val yFrac: Float, val seed: Float)
    val strikes = listOf(
        StrikeEvent(0.08f, 0.22f, 0.24f, 1.3f),
        StrikeEvent(0.36f, 0.72f, 0.20f, 2.7f),
        StrikeEvent(0.61f, 0.48f, 0.26f, 4.1f),
        StrikeEvent(0.84f, 0.84f, 0.25f, 5.9f),
    )

    var maxIntensity = 0f
    for (strike in strikes) {
        val dt = stormClock - strike.start
        val intensity = when {
            dt in 0.000f..0.016f -> (1f - dt / 0.016f)
            dt in 0.022f..0.044f -> (1f - (dt - 0.022f) / 0.022f) * 0.85f
            else -> 0f
        }
        if (intensity > maxIntensity) maxIntensity = intensity
        if (intensity > 0.02f) {
            val origin = Offset(width * strike.xFrac, height * strike.yFrac)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = (intensity * 0.58f).coerceIn(0f, 0.65f)),
                        Color.Transparent,
                    ),
                    center = origin,
                    radius = width * 0.48f,
                ),
                radius = width * 0.48f,
                center = origin,
            )

            val bolt = Path().apply {
                var cx = origin.x
                var cy = origin.y
                moveTo(cx, cy)
                val segments = 5
                val stepY = (height * 0.34f) / segments
                for (s in 1..segments) {
                    val jitter = sin(strike.seed * 17.3 + s * 3.1).toFloat() * (width * 0.035f)
                    cx += jitter
                    cy += stepY
                    lineTo(cx, cy)
                }
            }
            drawPath(
                path = bolt,
                color = glowColor.copy(alpha = (intensity * 0.55f).coerceIn(0f, 0.7f)),
                style = Stroke(width = 7.5f, cap = StrokeCap.Round),
            )
            drawPath(
                path = bolt,
                color = Color.White.copy(alpha = (intensity * 0.92f).coerceIn(0f, 0.95f)),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round),
            )
        }
    }
    return maxIntensity
}

private fun DrawScope.drawFogLayers(width: Float, height: Float, drift: Float, isNight: Boolean = false) {
    val mistBase = if (isNight) Color(0xFFA8C0D6) else Color(0xFFF2F7FB)
    val mistMid = if (isNight) Color(0xFF89A4BF) else Color(0xFFE3EEF5)
    val hazeAlpha = if (isNight) 0.22f else 0.30f

    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.48f to mistBase.copy(alpha = hazeAlpha * 0.6f),
            0.76f to mistBase.copy(alpha = hazeAlpha),
            1.0f to mistBase.copy(alpha = hazeAlpha * 0.35f),
        ),
        size = Size(width, height),
    )

    val fogSpan = width * 1.8f
    val fogOffset = width * 0.4f

    fun drawMistBank(centerX: Float, centerY: Float, bankW: Float, bankH: Float, alpha: Float) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    mistBase.copy(alpha = alpha),
                    mistMid.copy(alpha = alpha * 0.45f),
                    Color.Transparent,
                ),
                center = Offset(centerX, centerY),
                radius = bankW * 0.55f,
            ),
            topLeft = Offset(centerX - bankW / 2f, centerY - bankH / 2f),
            size = Size(bankW, bankH),
        )
    }

    val scaleAlpha = if (isNight) 0.72f else 1.0f
    val x1 = ((width * 0.20f + drift * fogSpan) % fogSpan) - fogOffset
    drawMistBank(x1, height * 0.58f, width * 1.15f, height * 0.22f, 0.38f * scaleAlpha)

    val x2 = ((width * 1.10f + (1f - drift) * fogSpan) % fogSpan) - fogOffset
    drawMistBank(x2, height * 0.70f, width * 1.30f, height * 0.24f, 0.44f * scaleAlpha)

    val x3 = ((width * 0.65f + (drift * 2f % 1f) * fogSpan) % fogSpan) - fogOffset
    drawMistBank(x3, height * 0.81f, width * 1.25f, height * 0.20f, 0.34f * scaleAlpha)
}

private fun DrawScope.drawDrizzleMist(
    width: Float,
    height: Float,
    phase: Float,
    drift: Float,
    isNight: Boolean,
) {
    val maxHeight = height * 0.90f
    val verticalSpan = maxHeight + 40f

    fun hash01(seed: Float): Float {
        val v = sin(seed.toDouble()) * 43758.5453123
        return (v - floor(v)).toFloat()
    }

    // Soft translucent misty veil over the valley (explicit startY/endY so there is never a hard edge)
    val mistColor = if (isNight) Color(0xFF8AA8C7) else Color(0xFFE4F0FA)
    val driftOffset = (drift * width * 0.35f) % (width * 0.7f)
    val mistTop = height * 0.35f
    val mistBottom = height * 0.90f
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.45f to mistColor.copy(alpha = if (isNight) 0.05f else 0.09f),
            0.78f to mistColor.copy(alpha = if (isNight) 0.08f else 0.13f),
            1.0f to Color.Transparent,
            startY = mistTop,
            endY = mistBottom,
        ),
        topLeft = Offset(0f, mistTop),
        size = Size(width, mistBottom - mistTop),
    )

    // Fine, gentle misty drizzle micro-streaks & droplets
    val count = 42
    for (i in 0 until count) {
        val r1 = hash01(i * 17.31f + 2.11f)
        val r2 = hash01(i * 63.77f + 5.43f)
        val r3 = hash01(i * 29.19f + 8.17f)

        val layer = i % 2
        val speedMult = if (layer == 0) 0.65f else 1.05f
        val progress = (r2 + phase * speedMult) % 1f
        val y = progress * verticalSpan - 20f

        val windSlant = 3.2f + layer * 1.8f + r3 * 2.0f
        val length = 5.5f + layer * 3.5f + r3 * 3.5f
        val stroke = 0.75f + layer * 0.35f
        val baseAlpha = (0.14f + layer * 0.08f + r3 * 0.06f) * if (isNight) 0.9f else 1.05f
        val edgeFade = (progress * 5f).coerceIn(0f, 1f) * ((1f - progress) * 5f).coerceIn(0f, 1f)
        val x = ((r1 * (width + 60f) + driftOffset * 0.15f) % (width + 60f)) - 30f - progress * windSlant * 2.5f

        drawLine(
            color = Color(0xFFE0F2FF).copy(alpha = (baseAlpha * edgeFade).coerceIn(0f, 0.36f)),
            start = Offset(x, y),
            end = Offset(x - windSlant, y + length),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawRainStreaks(width: Float, maxHeight: Float, phase: Float, intensity: Int) {
    // intensity: 0 = Light Rain, 1 = Steady Rain, 2 = Heavy Storm
    val count = when (intensity) {
        0 -> 22
        2 -> 56
        else -> 38
    }
    val lengthScale = when (intensity) {
        0 -> 0.74f
        2 -> 1.20f
        else -> 1.0f
    }
    val strokeScale = when (intensity) {
        0 -> 0.78f
        2 -> 1.18f
        else -> 1.0f
    }
    val alphaScale = when (intensity) {
        0 -> 0.76f
        2 -> 1.25f
        else -> 1.0f
    }
    val verticalSpan = maxHeight + 60f

    fun hash01(seed: Float): Float {
        val v = sin(seed.toDouble()) * 43758.5453123
        return (v - floor(v)).toFloat()
    }

    for (i in 0 until count) {
        val r1 = hash01(i * 12.9898f + 1.23f)
        val r2 = hash01(i * 78.233f + 4.56f)
        val r3 = hash01(i * 39.425f + 7.89f)

        val layer = i % 3
        val speedMult = (layer + 1).toFloat() * if (intensity == 0) 0.85f else 1.0f
        val progress = (r2 + phase * speedMult) % 1f
        val y = progress * verticalSpan - 30f

        val windSlant = (5.5f + layer * 3.0f + r3 * 3.5f) * if (intensity == 0) 0.75f else 1.0f
        val length = (14f + layer * 8f + r3 * 9f) * lengthScale
        val stroke = (1.0f + layer * 0.55f + r3 * 0.35f) * strokeScale
        val baseAlpha = (0.16f + layer * 0.11f + r3 * 0.08f) * alphaScale

        val edgeFade = (progress * 6f).coerceIn(0f, 1f) * ((1f - progress) * 5f).coerceIn(0f, 1f)
        val x = ((r1 * (width + 80f)) - 40f) - progress * windSlant * 4f

        drawLine(
            color = Color(0xFFD6EEFF).copy(alpha = (baseAlpha * edgeFade).coerceIn(0f, 0.65f)),
            start = Offset(x, y),
            end = Offset(x - windSlant, y + length),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowflakes(width: Float, maxHeight: Float, phase: Float) {
    val count = 48
    val verticalSpan = maxHeight + 50f

    fun hash01(seed: Float): Float {
        val v = sin(seed.toDouble()) * 43758.5453123
        return (v - floor(v)).toFloat()
    }

    for (i in 0 until count) {
        val r1 = hash01(i * 19.317f + 2.11f)
        val r2 = hash01(i * 63.719f + 5.73f)
        val r3 = hash01(i * 41.153f + 9.47f)

        val layer = i % 3
        val speedMult = (layer + 1).toFloat()
        val progress = (r2 + phase * speedMult) % 1f
        val y = progress * verticalSpan - 25f

        val swayAmp = 10f + layer * 9f + r3 * 8f
        val swayFreq = (layer + 1).toDouble()
        val sway = sin((phase * 2.0 * PI * swayFreq) + (r1 * 2.0 * PI)).toFloat() * swayAmp
        val x = ((r1 * (width + 40f)) - 20f + sway)

        val radius = 1.6f + layer * 1.25f + r3 * 1.1f
        val baseAlpha = 0.35f + layer * 0.20f + r3 * 0.18f
        val edgeFade = (progress * 5f).coerceIn(0f, 1f) * ((1f - progress) * 5f).coerceIn(0f, 1f)
        val finalAlpha = (baseAlpha * edgeFade).coerceIn(0f, 0.92f)

        if (layer == 2) {
            drawCircle(
                color = Color.White.copy(alpha = finalAlpha * 0.28f),
                radius = radius * 2.1f,
                center = Offset(x, y),
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = finalAlpha),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawSeasonalCabinAdditions(
    event: SeasonalEvent,
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
    smokePhase: Float,
    isNight: Boolean,
    snowy: Boolean,
) {
    when (event) {
        SeasonalEvent.CHRISTMAS -> drawChristmasCabinDecor(cabinX, cabinY, scale, twinkle, smokePhase, isNight, snowy)
        SeasonalEvent.NEW_YEARS -> drawNewYearsCabinDecor(cabinX, cabinY, scale, twinkle, isNight)
        SeasonalEvent.VALENTINES -> drawValentinesCabinDecor(cabinX, cabinY, scale, twinkle, isNight)
        SeasonalEvent.ST_PATRICKS -> drawStPatricksCabinDecor(cabinX, cabinY, scale, twinkle)
        SeasonalEvent.EASTER -> drawEasterCabinDecor(cabinX, cabinY, scale)
        SeasonalEvent.SPRING_BLOSSOMS -> drawSpringBlossomTree(cabinX, cabinY, scale)
        SeasonalEvent.MIDSUMMER -> drawBonfireDecor(cabinX, cabinY, scale, twinkle, smokePhase, large = false)
        SeasonalEvent.HALLOWEEN -> drawHalloweenCabinDecor(cabinX, cabinY, scale, twinkle, smokePhase, isNight)
        SeasonalEvent.BONFIRE_NIGHT -> drawBonfireDecor(cabinX, cabinY, scale, twinkle, smokePhase, large = true)
        SeasonalEvent.DIWALI -> drawDiwaliCabinDecor(cabinX, cabinY, scale, smokePhase, isNight)
        SeasonalEvent.HOLI -> drawHoliCabinDecor(cabinX, cabinY, scale)
        SeasonalEvent.EID -> drawEidCabinDecor(cabinX, cabinY, scale, smokePhase, isNight)
        SeasonalEvent.HANUKKAH -> drawHanukkahCabinDecor(cabinX, cabinY, scale, smokePhase, isNight)
        SeasonalEvent.LUNAR_NEW_YEAR -> drawLunarNewYearCabinDecor(cabinX, cabinY, scale, smokePhase, isNight)
        SeasonalEvent.VESAK -> drawVesakCabinDecor(cabinX, cabinY, scale, smokePhase, isNight)
        SeasonalEvent.NONE -> Unit
    }
}

private fun DrawScope.drawChristmasCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
    smokePhase: Float,
    isNight: Boolean,
    snowy: Boolean,
) {
    // 1. Warm twinkling roofline fairy lights along the cabin A-frame eaves
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val bulbColors = listOf(Color(0xFFFF5252), Color(0xFFFFD740), Color(0xFF69F0AE), Color(0xFF40C4FF))

    for (i in 0..6) {
        val t = i / 6f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val wave = 0.5f + 0.5f * sin((smokePhase * 2f + i * 0.27f) * 2.0 * PI).toFloat()
        val pulse = 0.35f + 0.65f * (wave * wave)
        val c = bulbColors[i % bulbColors.size]
        if (isNight) {
            drawCircle(c.copy(alpha = 0.42f * pulse), radius = scale * (0.08f + 0.06f * pulse), center = pt)
        }
        drawCircle(c.copy(alpha = (0.35f + 0.65f * pulse).coerceIn(0.30f, 1f)), radius = scale * (0.036f + 0.012f * pulse), center = pt)
    }

    // 2. Decorated Christmas Pine Tree right beside the cabin porch
    val treeX = cabinX - scale * 1.18f
    val treeBaseY = cabinY + scale * 0.04f
    val treeH = scale * 1.48f
    val treeHalfW = scale * 0.44f

    // Trunk
    drawRect(
        color = Color(0xFF4A2E1B),
        topLeft = Offset(treeX - scale * 0.06f, treeBaseY - scale * 0.20f),
        size = Size(scale * 0.12f, scale * 0.22f),
    )

    // 3-tier evergreen silhouette
    val treeColor = if (isNight) Color(0xFF133A28) else Color(0xFF1B5E38)
    val treePath = Path().apply {
        moveTo(treeX, treeBaseY - treeH)
        lineTo(treeX - treeHalfW * 0.55f, treeBaseY - treeH * 0.58f)
        lineTo(treeX - treeHalfW * 0.28f, treeBaseY - treeH * 0.58f)
        lineTo(treeX - treeHalfW * 0.80f, treeBaseY - treeH * 0.32f)
        lineTo(treeX - treeHalfW * 0.45f, treeBaseY - treeH * 0.32f)
        lineTo(treeX - treeHalfW, treeBaseY - treeH * 0.12f)
        lineTo(treeX + treeHalfW, treeBaseY - treeH * 0.12f)
        lineTo(treeX + treeHalfW * 0.45f, treeBaseY - treeH * 0.32f)
        lineTo(treeX + treeHalfW * 0.80f, treeBaseY - treeH * 0.32f)
        lineTo(treeX + treeHalfW * 0.28f, treeBaseY - treeH * 0.58f)
        lineTo(treeX + treeHalfW * 0.55f, treeBaseY - treeH * 0.58f)
        close()
    }
    drawPath(treePath, color = treeColor)

    if (snowy) {
        val snowTip = Path().apply {
            moveTo(treeX, treeBaseY - treeH)
            lineTo(treeX - treeHalfW * 0.38f, treeBaseY - treeH * 0.72f)
            quadraticTo(treeX, treeBaseY - treeH * 0.65f, treeX + treeHalfW * 0.38f, treeBaseY - treeH * 0.72f)
            close()
        }
        drawPath(snowTip, color = Color(0xEBFFFFFF))
    }

    // Glowing twinkling golden star topper
    val starCenter = Offset(treeX, treeBaseY - treeH - scale * 0.04f)
    val starPulse = 0.65f + 0.35f * sin((twinkle + 0.15f) * PI).toFloat().let { it * it }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE5FF88).copy(alpha = (if (isNight) 0.82f else 0.55f) * starPulse), Color.Transparent),
            center = starCenter,
            radius = scale * (0.24f + 0.10f * starPulse),
        ),
        radius = scale * (0.24f + 0.10f * starPulse),
        center = starCenter,
    )
    drawCircle(color = Color(0xFFFFEE88), radius = scale * (0.068f + 0.015f * starPulse), center = starCenter)
    drawCircle(color = Color.White.copy(alpha = 0.75f * starPulse), radius = scale * 0.032f, center = starCenter)

    // Twinkling Christmas tree fairy lights (independent harmonic frequencies + bright sparkle glints)
    val ornaments = listOf(
        Triple(-0.08f, 0.76f, Color(0xFFFF5252)),
        Triple(0.12f, 0.68f, Color(0xFFFFD740)),
        Triple(-0.20f, 0.54f, Color(0xFF40C4FF)),
        Triple(0.05f, 0.50f, Color(0xFFFF6E9A)),
        Triple(0.22f, 0.44f, Color(0xFF69F0AE)),
        Triple(-0.14f, 0.37f, Color(0xFFFFD740)),
        Triple(0.14f, 0.31f, Color(0xFFFF5252)),
        Triple(-0.30f, 0.24f, Color(0xFF69F0AE)),
        Triple(-0.02f, 0.21f, Color(0xFF40C4FF)),
        Triple(0.28f, 0.19f, Color(0xFFFFD740)),
    )
    ornaments.forEachIndexed { idx, (ox, oy, color) ->
        val pos = Offset(treeX + treeHalfW * ox * 1.9f, treeBaseY - treeH * oy)
        val freq = if (idx % 3 == 0) 3f else 2f
        val phaseOffset = (idx * 0.37f) % 1f
        val raw = 0.5f + 0.5f * sin((smokePhase * freq + phaseOffset) * 2.0 * PI).toFloat()
        val sparkle = raw * raw * raw // crisp dim-to-bright twinkle curve

        // Soft color glow halo (stronger at night, subtle in daytime)
        val haloAlpha = (if (isNight) 0.58f else 0.26f) * (0.15f + 0.85f * sparkle)
        val haloRadius = scale * (0.075f + 0.085f * sparkle)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = haloAlpha), Color.Transparent),
                center = pos,
                radius = haloRadius,
            ),
            radius = haloRadius,
            center = pos,
        )

        // Bulb body
        val bulbAlpha = (0.28f + 0.72f * sparkle).coerceIn(0.25f, 1f)
        val bulbRadius = scale * (0.036f + 0.020f * sparkle)
        drawCircle(color = color.copy(alpha = bulbAlpha), radius = bulbRadius, center = pos)

        // Bright white-hot twinkle core + tiny 4-point star glint on peak brightness
        if (sparkle > 0.35f) {
            val glintAlpha = ((sparkle - 0.35f) / 0.65f).coerceIn(0f, 1f)
            drawCircle(
                color = Color.White.copy(alpha = glintAlpha * 0.92f),
                radius = scale * (0.018f + 0.012f * glintAlpha),
                center = pos,
            )
            if (glintAlpha > 0.35f) {
                val arm = scale * (0.055f + 0.045f * glintAlpha)
                val glintColor = Color.White.copy(alpha = glintAlpha * (if (isNight) 0.85f else 0.60f))
                drawLine(
                    color = glintColor,
                    start = Offset(pos.x - arm, pos.y),
                    end = Offset(pos.x + arm, pos.y),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = glintColor,
                    start = Offset(pos.x, pos.y - arm),
                    end = Offset(pos.x, pos.y + arm),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }

    // Tiny wrapped gift box under the tree
    val giftLeft = treeX + scale * 0.18f
    val giftTop = treeBaseY - scale * 0.16f
    drawRoundRect(
        color = Color(0xFFD32F2F),
        topLeft = Offset(giftLeft, giftTop),
        size = Size(scale * 0.18f, scale * 0.16f),
        cornerRadius = CornerRadius(2f, 2f),
    )
    drawLine(
        color = Color(0xFFFFD54F),
        start = Offset(giftLeft + scale * 0.09f, giftTop),
        end = Offset(giftLeft + scale * 0.09f, giftTop + scale * 0.16f),
        strokeWidth = 1.6f,
    )
}

private fun DrawScope.drawHalloweenCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
    smokePhase: Float,
    isNight: Boolean,
) {
    // 1. Spooky twinkling purple & pumpkin-orange roofline fairy lights along the cabin eaves
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val spookyBulbs = listOf(Color(0xFFFF9100), Color(0xFFB388FF), Color(0xFF76FF03), Color(0xFFFF6D00))

    for (i in 0..6) {
        val t = i / 6f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val wave = 0.5f + 0.5f * sin((smokePhase * 2f + i * 0.31f) * 2.0 * PI).toFloat()
        val pulse = 0.30f + 0.70f * (wave * wave)
        val c = spookyBulbs[i % spookyBulbs.size]
        drawCircle(
            color = c.copy(alpha = (if (isNight) 0.45f else 0.18f) * pulse),
            radius = scale * (0.075f + 0.06f * pulse),
            center = pt,
        )
        drawCircle(
            color = c.copy(alpha = (0.40f + 0.60f * pulse).coerceIn(0.35f, 1f)),
            radius = scale * (0.036f + 0.012f * pulse),
            center = pt,
        )
    }

    // 2. Delicate spiderweb tucked under the right cabin eave
    val webCorner = Offset(left + bodyW * 0.96f, top + scale * 0.06f)
    val webR = scale * 0.28f
    val webColor = Color(0xFFE0E7FF).copy(alpha = if (isNight) 0.38f else 0.48f)
    for (spoke in 0..3) {
        val ang = Math.toRadians(100.0 + spoke * 24.0)
        drawLine(
            color = webColor,
            start = webCorner,
            end = Offset(webCorner.x + (cos(ang) * webR).toFloat(), webCorner.y + (sin(ang) * webR).toFloat()),
            strokeWidth = 0.9f,
        )
    }
    for (ring in 1..2) {
        val rr = webR * (ring * 0.44f)
        drawArc(
            color = webColor,
            startAngle = 100f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(webCorner.x - rr, webCorner.y - rr),
            size = Size(rr * 2f, rr * 2f),
            style = Stroke(width = 0.9f),
        )
    }

    // 3. Crooked spooky bare dead tree beside the cabin with a tiny hanging glowing lantern
    val treeX = cabinX - scale * 1.38f
    val treeBaseY = cabinY + scale * 0.05f
    val treeColor = if (isNight) Color(0xFF1A1526) else Color(0xFF33262E)
    val trunkPath = Path().apply {
        moveTo(treeX - scale * 0.07f, treeBaseY)
        quadraticTo(treeX - scale * 0.02f, treeBaseY - scale * 0.55f, treeX - scale * 0.14f, treeBaseY - scale * 1.15f)
        lineTo(treeX - scale * 0.05f, treeBaseY - scale * 1.15f)
        quadraticTo(treeX + scale * 0.06f, treeBaseY - scale * 0.55f, treeX + scale * 0.08f, treeBaseY)
        close()
    }
    drawPath(trunkPath, color = treeColor)
    // Gnarled branches
    val branchStroke = Stroke(width = (scale * 0.055f).coerceAtLeast(2.0f), cap = StrokeCap.Round)
    val branch1 = Path().apply {
        moveTo(treeX - scale * 0.08f, treeBaseY - scale * 0.78f)
        quadraticTo(treeX - scale * 0.36f, treeBaseY - scale * 0.96f, treeX - scale * 0.44f, treeBaseY - scale * 1.24f)
    }
    val branch2 = Path().apply {
        moveTo(treeX - scale * 0.06f, treeBaseY - scale * 0.92f)
        quadraticTo(treeX + scale * 0.24f, treeBaseY - scale * 1.12f, treeX + scale * 0.34f, treeBaseY - scale * 1.02f)
    }
    val branch3 = Path().apply {
        moveTo(treeX - scale * 0.10f, treeBaseY - scale * 1.10f)
        quadraticTo(treeX - scale * 0.02f, treeBaseY - scale * 1.32f, treeX + scale * 0.10f, treeBaseY - scale * 1.42f)
    }
    drawPath(branch1, color = treeColor, style = branchStroke)
    drawPath(branch2, color = treeColor, style = branchStroke)
    drawPath(branch3, color = treeColor, style = Stroke(width = (scale * 0.038f).coerceAtLeast(1.5f), cap = StrokeCap.Round))

    // Hanging orange lantern swaying gently from the right branch
    val sway = sin(smokePhase * 2.0 * PI).toFloat() * scale * 0.03f
    val hangAnchor = Offset(treeX + scale * 0.28f, treeBaseY - scale * 1.03f)
    val lanternPos = Offset(hangAnchor.x + sway, hangAnchor.y + scale * 0.19f)
    val lanternPulse = 0.72f + 0.28f * sin((smokePhase * 3f + 0.2f) * 2.0 * PI).toFloat().let { it * it }
    drawLine(
        color = treeColor,
        start = hangAnchor,
        end = lanternPos,
        strokeWidth = 1.2f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF9100).copy(alpha = (if (isNight) 0.65f else 0.30f) * lanternPulse), Color.Transparent),
            center = lanternPos,
            radius = scale * 0.22f,
        ),
        radius = scale * 0.22f,
        center = lanternPos,
    )
    drawCircle(color = Color(0xFFFFB74D), radius = scale * 0.055f, center = lanternPos)
    drawCircle(color = Color(0xFFFFF8E1).copy(alpha = 0.9f * lanternPulse), radius = scale * 0.026f, center = lanternPos)

    // 4. Cluster of 3 glowing carved jack-o'-lanterns beside the cabin
    val pumpkins = listOf(
        Triple(cabinX - scale * 0.96f, cabinY + scale * 0.02f, scale * 0.24f),
        Triple(cabinX - scale * 1.28f, cabinY + scale * 0.06f, scale * 0.17f),
        Triple(cabinX + scale * 0.96f, cabinY + scale * 0.03f, scale * 0.20f),
    )

    pumpkins.forEachIndexed { idx, (px, py, r) ->
        val flicker = 0.72f + 0.28f * sin((smokePhase * 3f + idx * 0.33f) * 2.0 * PI).toFloat().let { it * it }
        val center = Offset(px, py - r * 0.78f)
        // Warm jack-o'-lantern ground & aura glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF9100).copy(alpha = (if (isNight) 0.62f else 0.22f) * flicker),
                    Color.Transparent,
                ),
                center = center,
                radius = r * 2.8f,
            ),
            radius = r * 2.8f,
            center = center,
        )
        // Little green stem
        drawLine(
            color = Color(0xFF3E6B2C),
            start = Offset(center.x, center.y - r * 0.72f),
            end = Offset(center.x + r * 0.14f, center.y - r * 1.14f),
            strokeWidth = (r * 0.22f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round,
        )
        // Ribbed pumpkin body
        drawOval(
            color = Color(0xFFE65100),
            topLeft = Offset(center.x - r * 1.08f, center.y - r * 0.80f),
            size = Size(r * 2.16f, r * 1.60f),
        )
        drawOval(
            color = Color(0xFFFF7A1A),
            topLeft = Offset(center.x - r * 0.66f, center.y - r * 0.80f),
            size = Size(r * 1.32f, r * 1.60f),
        )
        // Carved glowing triangular eyes & mischievous grin
        val faceColor = if (isNight) Color(0xFFFFEE88).copy(alpha = flicker) else Color(0xFF3E1C00)
        val leftEye = Path().apply {
            moveTo(center.x - r * 0.44f, center.y - r * 0.04f)
            lineTo(center.x - r * 0.28f, center.y - r * 0.34f)
            lineTo(center.x - r * 0.14f, center.y - r * 0.04f)
            close()
        }
        val rightEye = Path().apply {
            moveTo(center.x + r * 0.14f, center.y - r * 0.04f)
            lineTo(center.x + r * 0.28f, center.y - r * 0.34f)
            lineTo(center.x + r * 0.44f, center.y - r * 0.04f)
            close()
        }
        drawPath(leftEye, color = faceColor)
        drawPath(rightEye, color = faceColor)
        val smile = Path().apply {
            moveTo(center.x - r * 0.46f, center.y + r * 0.16f)
            lineTo(center.x - r * 0.22f, center.y + r * 0.36f)
            lineTo(center.x, center.y + r * 0.24f)
            lineTo(center.x + r * 0.22f, center.y + r * 0.36f)
            lineTo(center.x + r * 0.46f, center.y + r * 0.16f)
        }
        drawPath(
            path = smile,
            color = faceColor,
            style = Stroke(width = (r * 0.18f).coerceAtLeast(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun DrawScope.drawHalloweenBats(w: Float, h: Float, drift: Float, isNight: Boolean = true) {
    val span = w * 1.35f
    val bats = listOf(
        Triple(0.18f, 0.20f, 11.5f),
        Triple(0.28f, 0.26f, 8.5f),
        Triple(0.56f, 0.17f, 12.5f),
        Triple(0.65f, 0.23f, 9.2f),
        Triple(0.74f, 0.15f, 8.0f),
        Triple(0.84f, 0.29f, 10.0f),
    )
    val batColor = if (isNight) Color(0xE60B0F1F) else Color(0xCC241A2E)
    bats.forEachIndexed { idx, (bx, by, wing) ->
        val speed = if (idx % 2 == 0) 1f else 1.25f
        val x = w - (((w * (1f - bx) + drift * span * speed) % span) - w * 0.15f)
        val flap = sin(drift * 26.0 * PI + idx * 1.7).toFloat() * wing * 0.42f
        val y = h * by + sin(drift * 6.0 * PI + idx * 2.1).toFloat() * 7f
        val bat = Path().apply {
            moveTo(x - wing, y + flap)
            quadraticTo(x - wing * 0.52f, y - wing * 0.58f, x - wing * 0.12f, y - wing * 0.08f)
            quadraticTo(x, y - wing * 0.22f, x + wing * 0.12f, y - wing * 0.08f)
            quadraticTo(x + wing * 0.52f, y - wing * 0.58f, x + wing, y + flap)
            quadraticTo(x + wing * 0.52f, y + wing * 0.14f, x, y + wing * 0.22f)
            quadraticTo(x - wing * 0.52f, y + wing * 0.14f, x - wing, y + flap)
            close()
        }
        drawPath(bat, color = batColor)
    }
}

private fun DrawScope.drawHalloweenAtmosphere(
    w: Float,
    h: Float,
    phase: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    // 1. Subtle eerie purple-violet low valley mist across the meadow at night
    if (isNight) {
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.55f to Color(0xFF7C4DFF).copy(alpha = 0.10f),
                1.0f to Color(0xFF512DA8).copy(alpha = 0.16f),
                startY = h * 0.68f,
                endY = h * 0.94f,
            ),
            topLeft = Offset(0f, h * 0.68f),
            size = Size(w, h * 0.26f),
        )
    }

    // 2. Friendly translucent floating ghost bobbing softly above the left meadow/river
    val ghostX = w * 0.20f + sin(phase * 2.0 * PI).toFloat() * (w * 0.045f)
    val ghostY = h * 0.77f + cos(phase * 2.0 * PI * 2.0).toFloat() * 6f
    val gw = (w * 0.052f).coerceIn(16f, 26f)
    val gh = gw * 1.32f
    val ghostAlpha = if (isNight) 0.78f else 0.42f

    // Soft moonlit ghostly aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFC5CAE9).copy(alpha = (if (isNight) 0.34f else 0.14f)), Color.Transparent),
            center = Offset(ghostX, ghostY),
            radius = gw * 1.9f,
        ),
        radius = gw * 1.9f,
        center = Offset(ghostX, ghostY),
    )

    val ghostBody = Path().apply {
        moveTo(ghostX - gw * 0.50f, ghostY + gh * 0.45f)
        lineTo(ghostX - gw * 0.50f, ghostY - gh * 0.10f)
        cubicTo(
            ghostX - gw * 0.50f, ghostY - gh * 0.62f,
            ghostX + gw * 0.50f, ghostY - gh * 0.62f,
            ghostX + gw * 0.50f, ghostY - gh * 0.10f,
        )
        lineTo(ghostX + gw * 0.50f, ghostY + gh * 0.45f)
        // Wavy scalloped tail
        quadraticTo(ghostX + gw * 0.32f, ghostY + gh * 0.32f, ghostX + gw * 0.16f, ghostY + gh * 0.46f)
        quadraticTo(ghostX, ghostY + gh * 0.32f, ghostX - gw * 0.16f, ghostY + gh * 0.46f)
        quadraticTo(ghostX - gw * 0.32f, ghostY + gh * 0.32f, ghostX - gw * 0.50f, ghostY + gh * 0.45f)
        close()
    }
    drawPath(
        path = ghostBody,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF3F6FF).copy(alpha = ghostAlpha),
                Color(0xFFB3C7FF).copy(alpha = ghostAlpha * 0.45f),
            ),
            startY = ghostY - gh * 0.55f,
            endY = ghostY + gh * 0.48f,
        ),
    )
    // Cute dark ghost eyes
    val eyeColor = Color(0xFF1A1B33).copy(alpha = ghostAlpha)
    drawCircle(eyeColor, radius = gw * 0.085f, center = Offset(ghostX - gw * 0.16f, ghostY - gh * 0.12f))
    drawCircle(eyeColor, radius = gw * 0.085f, center = Offset(ghostX + gw * 0.16f, ghostY - gh * 0.12f))

    // 3. Drifting spooky violet & ghostly-green will-o'-the-wisps across the meadow
    val wisps = listOf(
        Triple(0.10f, 0.84f, Color(0xFFB388FF)),
        Triple(0.34f, 0.81f, Color(0xFF69F0AE)),
        Triple(0.50f, 0.85f, Color(0xFFB388FF)),
        Triple(0.68f, 0.83f, Color(0xFFFFAB40)),
        Triple(0.88f, 0.80f, Color(0xFF69F0AE)),
    )
    wisps.forEachIndexed { idx, (wx, wy, color) ->
        val x = w * wx + sin((phase * 2.0 * PI) + idx * 1.9).toFloat() * 14f
        val y = h * wy + cos((phase * 2.0 * PI) + idx * 1.3).toFloat() * 8f
        val pulse = 0.25f + 0.75f * sin((twinkle + idx * 0.23f) * PI).toFloat().let { it * it }
        val alphaScale = if (isNight) 1f else 0.35f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.55f * pulse * alphaScale), Color.Transparent),
                center = Offset(x, y),
                radius = 12f,
            ),
            radius = 12f,
            center = Offset(x, y),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.80f * pulse * alphaScale),
            radius = 2.1f,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawEasterCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
) {
    // 1. Tiny woven Easter basket beside the cabin
    val basketX = cabinX - scale * 1.08f
    val basketY = cabinY + scale * 0.02f
    val bw = scale * 0.34f
    val bh = scale * 0.20f
    // Basket handle
    drawArc(
        color = Color(0xFF9C6B3B),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(basketX - bw * 0.42f, basketY - bh * 1.85f),
        size = Size(bw * 0.84f, bh * 1.6f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
    )
    // Eggs peeking out of basket
    drawOval(Color(0xFFFF80AB), Offset(basketX - bw * 0.32f, basketY - bh * 1.25f), Size(bw * 0.30f, bh * 0.85f))
    drawOval(Color(0xFF80D8FF), Offset(basketX - bw * 0.08f, basketY - bh * 1.35f), Size(bw * 0.30f, bh * 0.85f))
    drawOval(Color(0xFFFFE57F), Offset(basketX + bw * 0.10f, basketY - bh * 1.22f), Size(bw * 0.28f, bh * 0.82f))
    // Basket body
    drawRoundRect(
        color = Color(0xFFC48A4B),
        topLeft = Offset(basketX - bw / 2f, basketY - bh),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(4f, 4f),
    )

    // 2. Painted pastel Easter eggs scattered in the grass beside the cabin
    val eggs = listOf(
        Triple(cabinX - scale * 1.42f, cabinY + scale * 0.04f, Color(0xFFFF80AB) to Color(0xFFFFFFFF)),
        Triple(cabinX - scale * 0.78f, cabinY + scale * 0.05f, Color(0xFF80D8FF) to Color(0xFFFFE57F)),
        Triple(cabinX + scale * 0.92f, cabinY + scale * 0.04f, Color(0xFFA7FFEB) to Color(0xFFFF80AB)),
        Triple(cabinX + scale * 1.14f, cabinY + scale * 0.06f, Color(0xFFFFE57F) to Color(0xFF80D8FF)),
    )
    eggs.forEach { (ex, ey, colors) ->
        val ew = scale * 0.14f
        val eh = scale * 0.19f
        drawOval(
            color = colors.first,
            topLeft = Offset(ex - ew / 2f, ey - eh),
            size = Size(ew, eh),
        )
        // Cute decorative band across the egg
        drawLine(
            color = colors.second.copy(alpha = 0.9f),
            start = Offset(ex - ew * 0.42f, ey - eh * 0.50f),
            end = Offset(ex + ew * 0.42f, ey - eh * 0.50f),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawFireworks(
    w: Float,
    h: Float,
    clock: Float,
    champagneGoldOnly: Boolean,
) {
    data class Burst(val start: Float, val x: Float, val y: Float, val maxR: Float, val color: Color)
    val bursts = if (champagneGoldOnly) {
        listOf(
            Burst(0.00f, 0.24f, 0.24f, w * 0.11f, Color(0xFFFFE082)),
            Burst(0.28f, 0.56f, 0.20f, w * 0.13f, Color(0xFFFFF8E1)),
            Burst(0.55f, 0.78f, 0.28f, w * 0.10f, Color(0xFFFFD54F)),
            Burst(0.76f, 0.38f, 0.32f, w * 0.09f, Color(0xFFE0F7FA)),
        )
    } else {
        listOf(
            Burst(0.00f, 0.26f, 0.26f, w * 0.12f, Color(0xFFFF5252)),
            Burst(0.25f, 0.58f, 0.22f, w * 0.13f, Color(0xFF40C4FF)),
            Burst(0.50f, 0.76f, 0.30f, w * 0.11f, Color(0xFFFFD740)),
            Burst(0.75f, 0.40f, 0.24f, w * 0.10f, Color(0xFFE040FB)),
        )
    }

    bursts.forEach { b ->
        val local = ((clock - b.start + 1f) % 1f)
        if (local > 0.36f) return@forEach
        val p = local / 0.36f
        val cx = w * b.x
        val cy = h * b.y
        val radius = b.maxR * (1f - (1f - p) * (1f - p))
        val alpha = ((1f - p) * 1.15f).coerceIn(0f, 0.92f)

        // Soft central flash
        if (p < 0.35f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(b.color.copy(alpha = (0.35f - p) * 1.4f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius * 1.3f + 8f,
                ),
                radius = radius * 1.3f + 8f,
                center = Offset(cx, cy),
            )
        }

        // Radial spark trails
        val rays = 14
        val gravityDrop = p * p * 18f
        for (i in 0 until rays) {
            val angle = (i * 2.0 * PI / rays) + (b.start * 4.0)
            val innerR = radius * 0.48f
            val sx = cx + (cos(angle) * innerR).toFloat()
            val sy = cy + (sin(angle) * innerR).toFloat() + gravityDrop * 0.5f
            val ex = cx + (cos(angle) * radius).toFloat()
            val ey = cy + (sin(angle) * radius).toFloat() + gravityDrop
            drawLine(
                color = b.color.copy(alpha = alpha * 0.85f),
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = 1.8f,
                center = Offset(ex, ey),
            )
        }
    }
}

private fun DrawScope.drawSkyLanterns(w: Float, h: Float, phase: Float) {
    val lanterns = listOf(
        Triple(0.18f, 0.00f, 1.0f),
        Triple(0.35f, 0.32f, 0.85f),
        Triple(0.64f, 0.61f, 0.95f),
        Triple(0.84f, 0.17f, 0.78f),
    )
    lanterns.forEach { (lx, offset, sc) ->
        val p = (phase + offset) % 1f
        val x = w * lx + sin(p * 2.0 * PI + offset * 6.0).toFloat() * 14f
        val y = h * (0.60f - p * 0.46f)
        val alpha = (p * 5f).coerceIn(0f, 1f) * ((1f - p) * 4f).coerceIn(0f, 1f)
        val lw = 7f * sc
        val lh = 10f * sc
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFB74D).copy(alpha = 0.45f * alpha), Color.Transparent),
                center = Offset(x, y),
                radius = lw * 2.6f,
            ),
            radius = lw * 2.6f,
            center = Offset(x, y),
        )
        drawRoundRect(
            color = Color(0xFFFFD180).copy(alpha = 0.90f * alpha),
            topLeft = Offset(x - lw / 2f, y - lh / 2f),
            size = Size(lw, lh),
            cornerRadius = CornerRadius(3f, 3f),
        )
    }
}

private fun DrawScope.drawValleyRainbow(w: Float, h: Float) {
    val colors = listOf(
        Color(0x45FF5252),
        Color(0x45FFAB40),
        Color(0x45FFFF00),
        Color(0x4569F0AE),
        Color(0x4540C4FF),
        Color(0x457C4DFF),
    )
    val baseRadius = w * 0.44f
    val center = Offset(w * 0.50f, h * 0.66f)
    colors.forEachIndexed { idx, c ->
        val r = baseRadius - idx * 5.5f
        drawArc(
            color = c,
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 5.5f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawBonfireDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
    smokePhase: Float,
    large: Boolean,
) {
    val fx = cabinX - scale * 1.15f
    val fy = cabinY + scale * 0.04f
    val s = if (large) scale * 1.0f else scale * 0.72f
    val flicker = 0.85f + 0.15f * sin(twinkle * 6.0 * PI).toFloat()

    // Warm ground firelight glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xAAFF9100).copy(alpha = 0.55f * flicker), Color.Transparent),
            center = Offset(fx, fy - s * 0.25f),
            radius = s * 1.45f,
        ),
        radius = s * 1.45f,
        center = Offset(fx, fy - s * 0.25f),
    )

    // Crossed wooden logs
    drawLine(Color(0xFF5D3A1A), Offset(fx - s * 0.34f, fy), Offset(fx + s * 0.34f, fy - s * 0.14f), 3.2f, StrokeCap.Round)
    drawLine(Color(0xFF4A2C12), Offset(fx - s * 0.34f, fy - s * 0.14f), Offset(fx + s * 0.34f, fy), 3.2f, StrokeCap.Round)

    // Outer orange flame
    val flameH = s * (0.68f * flicker)
    val outerFlame = Path().apply {
        moveTo(fx - s * 0.24f, fy - s * 0.06f)
        quadraticTo(fx - s * 0.28f, fy - flameH * 0.55f, fx, fy - flameH)
        quadraticTo(fx + s * 0.28f, fy - flameH * 0.55f, fx + s * 0.24f, fy - s * 0.06f)
        close()
    }
    drawPath(outerFlame, color = Color(0xFFFF6D00))

    // Inner bright yellow flame
    val innerFlame = Path().apply {
        moveTo(fx - s * 0.12f, fy - s * 0.06f)
        quadraticTo(fx - s * 0.14f, fy - flameH * 0.45f, fx, fy - flameH * 0.68f)
        quadraticTo(fx + s * 0.14f, fy - flameH * 0.45f, fx + s * 0.12f, fy - s * 0.06f)
        close()
    }
    drawPath(innerFlame, color = Color(0xFFFFEE58))

    // Rising glowing orange embers
    val emberCount = if (large) 6 else 3
    for (i in 0 until emberCount) {
        val ep = (smokePhase * 2f + i / emberCount.toFloat()) % 1f
        val ex = fx + sin(ep * 4.0 * PI + i * 2.0).toFloat() * s * 0.32f
        val ey = fy - s * 0.30f - ep * s * 1.4f
        val ea = (1f - ep).coerceIn(0f, 1f) * 0.9f
        drawCircle(color = Color(0xFFFFAB40).copy(alpha = ea), radius = 1.8f, center = Offset(ex, ey))
    }
}

private fun DrawScope.drawNewYearsCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val colors = listOf(Color(0xFFFFE082), Color(0xFFFFF8E1), Color(0xFFFFD54F))

    for (i in 0..8) {
        val t = i / 8f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val pulse = 0.60f + 0.40f * sin((twinkle + i * 0.18f) * PI).toFloat().let { it * it }
        val c = colors[i % colors.size]
        if (isNight) {
            drawCircle(c.copy(alpha = 0.40f * pulse), radius = scale * 0.11f, center = pt)
        }
        drawCircle(c.copy(alpha = (0.95f * pulse).coerceIn(0.45f, 1f)), radius = scale * 0.042f, center = pt)
    }
}

private fun DrawScope.drawValentinesCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    // Glowing rose-pink heart wreath/lantern beside the cabin porch
    val hx = cabinX - scale * 0.98f
    val hy = cabinY - scale * 0.22f
    val hs = scale * 0.24f
    val pulse = 0.78f + 0.22f * sin(twinkle * 2.0 * PI).toFloat().let { it * it }

    // Little wooden lantern post
    drawLine(Color(0xFF4A2E1B), Offset(hx, cabinY + scale * 0.03f), Offset(hx, hy), 2.5f, StrokeCap.Round)

    if (isNight) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF80AB).copy(alpha = 0.55f * pulse), Color.Transparent),
                center = Offset(hx, hy),
                radius = hs * 2.8f,
            ),
            radius = hs * 2.8f,
            center = Offset(hx, hy),
        )
    }

    val heart = Path().apply {
        moveTo(hx, hy + hs * 0.75f)
        cubicTo(hx - hs * 1.2f, hy + hs * 0.1f, hx - hs * 1.1f, hy - hs * 0.85f, hx, hy - hs * 0.25f)
        cubicTo(hx + hs * 1.1f, hy - hs * 0.85f, hx + hs * 1.2f, hy + hs * 0.1f, hx, hy + hs * 0.75f)
        close()
    }
    drawPath(heart, color = Color(0xFFFF4081).copy(alpha = (0.95f * pulse).coerceIn(0.6f, 1f)))
}

private fun DrawScope.drawStPatricksCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
) {
    // Little pot of gold with golden shimmer beside the cabin
    val px = cabinX - scale * 1.05f
    val py = cabinY + scale * 0.04f
    val pr = scale * 0.20f
    val shimmer = 0.7f + 0.3f * sin(twinkle * 2.0 * PI).toFloat().let { it * it }

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFD740).copy(alpha = 0.45f * shimmer), Color.Transparent),
            center = Offset(px, py - pr * 1.1f),
            radius = pr * 2.4f,
        ),
        radius = pr * 2.4f,
        center = Offset(px, py - pr * 1.1f),
    )
    // Gold coins mound
    drawOval(Color(0xFFFFD740), Offset(px - pr * 0.8f, py - pr * 1.25f), Size(pr * 1.6f, pr * 0.75f))
    // Black cauldron pot
    drawOval(Color(0xFF1A222B), Offset(px - pr, py - pr * 1.05f), Size(pr * 2f, pr * 1.15f))

    // Emerald shamrock clusters
    val clovers = listOf(
        Offset(cabinX - scale * 1.38f, cabinY + scale * 0.02f),
        Offset(cabinX - scale * 0.76f, cabinY + scale * 0.04f),
        Offset(cabinX + scale * 0.94f, cabinY + scale * 0.03f),
    )
    clovers.forEach { c ->
        val r = scale * 0.065f
        drawCircle(Color(0xFF00C853), r, Offset(c.x - r * 0.8f, c.y - r))
        drawCircle(Color(0xFF00E676), r, Offset(c.x + r * 0.8f, c.y - r))
        drawCircle(Color(0xFF00C853), r, Offset(c.x, c.y - r * 2.0f))
    }
}

private fun DrawScope.drawSpringBlossomTree(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
) {
    val tx = cabinX - scale * 1.22f
    val ty = cabinY + scale * 0.04f
    val trunkH = scale * 0.95f

    // Curved trunk & branches
    drawLine(Color(0xFF5D4037), Offset(tx, ty), Offset(tx - scale * 0.05f, ty - trunkH), 4.2f, StrokeCap.Round)
    drawLine(Color(0xFF5D4037), Offset(tx - scale * 0.03f, ty - trunkH * 0.65f), Offset(tx + scale * 0.25f, ty - trunkH * 0.95f), 2.5f, StrokeCap.Round)
    drawLine(Color(0xFF5D4037), Offset(tx - scale * 0.03f, ty - trunkH * 0.70f), Offset(tx - scale * 0.28f, ty - trunkH * 0.95f), 2.5f, StrokeCap.Round)

    // Soft pink blossom canopy puffs
    drawCircle(Color(0xFFF48FB1), scale * 0.36f, Offset(tx - scale * 0.22f, ty - trunkH * 1.02f))
    drawCircle(Color(0xFFF8BBD0), scale * 0.42f, Offset(tx + scale * 0.04f, ty - trunkH * 1.14f))
    drawCircle(Color(0xFFF48FB1), scale * 0.34f, Offset(tx + scale * 0.28f, ty - trunkH * 0.98f))
    drawCircle(Color(0xFFFCE4EC), scale * 0.24f, Offset(tx - scale * 0.02f, ty - trunkH * 1.22f))
}

private fun DrawScope.drawDriftingPetals(
    w: Float,
    h: Float,
    phase: Float,
    roseTint: Boolean,
) {
    val count = 18
    val primary = if (roseTint) Color(0xFFFF80AB) else Color(0xFFF8BBD0)
    val accent = if (roseTint) Color(0xFFFF4081) else Color(0xFFFCE4EC)
    for (i in 0 until count) {
        val seed = i * 37.17f
        val rx = ((sin(seed.toDouble()) * 43758.5453).let { it - floor(it) }).toFloat()
        val ry = ((sin((seed + 11.3f).toDouble()) * 23421.631).let { it - floor(it) }).toFloat()
        val progress = (ry + phase) % 1f
        val x = ((rx * w + progress * w * 0.28f + sin(progress * 4.0 * PI + i).toFloat() * 16f) % w)
        val y = progress * h * 0.88f
        val alpha = (progress * 5f).coerceIn(0f, 1f) * ((1f - progress) * 4f).coerceIn(0f, 1f) * 0.78f
        drawOval(
            color = (if (i % 2 == 0) primary else accent).copy(alpha = alpha),
            topLeft = Offset(x, y),
            size = Size(6.5f, 4.0f),
        )
    }
}

private fun DrawScope.drawMidsummerFireflies(
    w: Float,
    h: Float,
    phase: Float,
    twinkle: Float,
) {
    val spots = listOf(
        Triple(0.14f, 0.78f, 0.1f), Triple(0.26f, 0.82f, 0.4f), Triple(0.38f, 0.76f, 0.7f),
        Triple(0.49f, 0.84f, 0.2f), Triple(0.62f, 0.79f, 0.5f), Triple(0.71f, 0.85f, 0.8f),
        Triple(0.84f, 0.81f, 0.3f), Triple(0.20f, 0.72f, 0.6f), Triple(0.55f, 0.73f, 0.9f),
        Triple(0.90f, 0.77f, 0.15f),
    )
    spots.forEachIndexed { idx, (fx, fy, offset) ->
        val x = w * fx + sin(phase * 2.0 * PI + idx * 1.4).toFloat() * 14f
        val y = h * fy + cos(phase * 2.0 * PI + idx * 1.9).toFloat() * 9f
        val pulse = 0.25f + 0.75f * sin((twinkle + offset) * PI).toFloat().let { it * it }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFEE58).copy(alpha = 0.65f * pulse), Color.Transparent),
                center = Offset(x, y),
                radius = 12f,
            ),
            radius = 12f,
            center = Offset(x, y),
        )
        drawCircle(
            color = Color(0xFFFFF59D).copy(alpha = pulse),
            radius = 2.4f,
            center = Offset(x, y),
        )
    }
}

// ============================================================================
// Cultural & Religious Holiday Scenes (Diwali, Holi, Eid, Hanukkah, Lunar NY, Vesak)
// ============================================================================

private fun DrawScope.drawDiwaliCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    smokePhase: Float,
    isNight: Boolean,
) {
    // 1. Warm saffron, marigold & magenta twinkling roofline lights
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val diwaliBulbs = listOf(Color(0xFFFFB300), Color(0xFFFF6D00), Color(0xFFFFE57F), Color(0xFFFF4081))

    for (i in 0..8) {
        val t = i / 8f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val wave = 0.5f + 0.5f * sin((smokePhase * 2f + i * 0.24f) * 2.0 * PI).toFloat()
        val pulse = 0.40f + 0.60f * (wave * wave)
        val c = diwaliBulbs[i % diwaliBulbs.size]
        drawCircle(c.copy(alpha = (if (isNight) 0.45f else 0.18f) * pulse), radius = scale * (0.075f + 0.05f * pulse), center = pt)
        drawCircle(c.copy(alpha = (0.45f + 0.55f * pulse).coerceIn(0.4f, 1f)), radius = scale * 0.038f, center = pt)
    }

    // 2. Row of 5 flickering terracotta diya oil lamps lining the cabin & meadow edge
    val diyas = listOf(-1.42f, -1.04f, -0.68f, 0.90f, 1.24f)
    diyas.forEachIndexed { idx, xOff ->
        val dx = cabinX + scale * xOff
        val dy = cabinY + scale * 0.05f
        val flicker = 0.72f + 0.28f * sin((smokePhase * 3f + idx * 0.29f) * 2.0 * PI).toFloat().let { it * it }
        val flameCenter = Offset(dx, dy - scale * 0.14f)

        // Warm golden diya glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFB74D).copy(alpha = (if (isNight) 0.68f else 0.28f) * flicker), Color.Transparent),
                center = flameCenter,
                radius = scale * (0.26f + 0.06f * flicker),
            ),
            radius = scale * (0.26f + 0.06f * flicker),
            center = flameCenter,
        )
        // Terracotta clay bowl
        drawArc(
            color = Color(0xFFBF5B2C),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(dx - scale * 0.12f, dy - scale * 0.13f),
            size = Size(scale * 0.24f, scale * 0.16f),
        )
        // Flickering teardrop flame
        val flame = Path().apply {
            moveTo(dx, dy - scale * (0.24f + 0.03f * flicker))
            quadraticTo(dx + scale * 0.06f, dy - scale * 0.12f, dx, dy - scale * 0.08f)
            quadraticTo(dx - scale * 0.06f, dy - scale * 0.12f, dx, dy - scale * (0.24f + 0.03f * flicker))
            close()
        }
        drawPath(flame, color = Color(0xFFFFC107).copy(alpha = 0.95f))
        drawCircle(Color(0xFFFFFDE7).copy(alpha = flicker), radius = scale * 0.024f, center = Offset(dx, dy - scale * 0.14f))
    }
}

private fun DrawScope.drawHoliCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
) {
    // 1. Vibrant festive bunting flags along the cabin eaves
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val flagColors = listOf(Color(0xFFFF4081), Color(0xFFFFD740), Color(0xFF00E5FF), Color(0xFF69F0AE), Color(0xFFE040FB))

    for (i in 1..7) {
        val t = i / 8f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val flag = Path().apply {
            moveTo(pt.x - scale * 0.06f, pt.y + scale * 0.02f)
            lineTo(pt.x + scale * 0.06f, pt.y + scale * 0.02f)
            lineTo(pt.x, pt.y + scale * 0.16f)
            close()
        }
        drawPath(flag, color = flagColors[i % flagColors.size])
    }

    // 2. Colorful gulal powder bowls beside the porch
    val bowls = listOf(
        Triple(cabinX - scale * 1.18f, cabinY + scale * 0.05f, Color(0xFFFF4081)),
        Triple(cabinX - scale * 0.92f, cabinY + scale * 0.05f, Color(0xFFFFD740)),
        Triple(cabinX + scale * 0.96f, cabinY + scale * 0.05f, Color(0xFF00E5FF)),
    )
    bowls.forEach { (bx, by, color) ->
        drawCircle(color, radius = scale * 0.09f, center = Offset(bx, by - scale * 0.08f))
        drawArc(
            color = Color(0xFF8D6E63),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(bx - scale * 0.12f, by - scale * 0.12f),
            size = Size(scale * 0.24f, scale * 0.14f),
        )
    }
}

private fun DrawScope.drawHoliColorClouds(
    w: Float,
    h: Float,
    phase: Float,
) {
    val colors = listOf(
        Color(0xFFFF4081),
        Color(0xFFFFD740),
        Color(0xFF00E5FF),
        Color(0xFF69F0AE),
        Color(0xFFE040FB),
        Color(0xFFFF6D00),
    )
    for (i in 0 until 18) {
        val seed = i * 43.13f
        val rx = ((sin(seed.toDouble()) * 43758.5453).let { it - floor(it) }).toFloat()
        val ry = ((sin((seed + 17.7f).toDouble()) * 23421.631).let { it - floor(it) }).toFloat()
        val p = (ry + phase) % 1f
        val x = ((rx * w + sin(p * 2.0 * PI + i).toFloat() * 24f + w) % w)
        val y = h * (0.86f - p * 0.52f)
        val alpha = (p * 5f).coerceIn(0f, 1f) * ((1f - p) * 3.5f).coerceIn(0f, 1f)
        val c = colors[i % colors.size]
        val r = 10f + (i % 4) * 5f + p * 8f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.copy(alpha = 0.34f * alpha), Color.Transparent),
                center = Offset(x, y),
                radius = r * 1.9f,
            ),
            radius = r * 1.9f,
            center = Offset(x, y),
        )
        drawCircle(
            color = c.copy(alpha = 0.72f * alpha),
            radius = 2.6f,
            center = Offset(x + 3f, y - 2f),
        )
    }
}

private fun DrawScope.drawEidSkyShimmer(
    w: Float,
    h: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    // Delicate glowing golden crescent & star emblem in the left-upper sky
    val cx = w * 0.22f
    val cy = h * 0.23f
    val r = (w * 0.036f).coerceIn(11f, 18f)
    val pulse = 0.70f + 0.30f * sin((twinkle + 0.2f) * PI).toFloat().let { it * it }
    val alphaMult = if (isNight) 1f else 0.45f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE082).copy(alpha = 0.36f * pulse * alphaMult), Color.Transparent),
            center = Offset(cx, cy),
            radius = r * 2.8f,
        ),
        radius = r * 2.8f,
        center = Offset(cx, cy),
    )
    // Crescent arc
    drawArc(
        color = Color(0xFFFFECB3).copy(alpha = 0.90f * alphaMult),
        startAngle = 40f,
        sweepAngle = 250f,
        useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 3.0f, cap = StrokeCap.Round),
    )
    // Companion twinkling star
    val starPos = Offset(cx + r * 0.55f, cy - r * 0.15f)
    drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.95f * pulse * alphaMult), radius = 2.6f, center = starPos)
}

private fun DrawScope.drawEidCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    smokePhase: Float,
    isNight: Boolean,
) {
    // 1. Warm gold & emerald twinkling roofline accents
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val eidBulbs = listOf(Color(0xFFFFD54F), Color(0xFF26A69A), Color(0xFFFFECB3))

    for (i in 0..6) {
        val t = i / 6f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val wave = 0.5f + 0.5f * sin((smokePhase * 2f + i * 0.25f) * 2.0 * PI).toFloat()
        val pulse = 0.45f + 0.55f * (wave * wave)
        val c = eidBulbs[i % eidBulbs.size]
        drawCircle(c.copy(alpha = (if (isNight) 0.42f else 0.16f) * pulse), radius = scale * 0.09f, center = pt)
        drawCircle(c.copy(alpha = (0.50f + 0.50f * pulse).coerceIn(0.45f, 1f)), radius = scale * 0.036f, center = pt)
    }

    // 2. Ornate glowing fanoos lantern on a decorative stand beside the cabin
    val postX = cabinX - scale * 1.15f
    val postY = cabinY + scale * 0.04f
    val pulse = 0.74f + 0.26f * sin(smokePhase * 4.0 * PI).toFloat().let { it * it }
    drawLine(Color(0xFF4E342E), Offset(postX, postY), Offset(postX, postY - scale * 0.96f), 3.0f, StrokeCap.Round)
    drawLine(Color(0xFF4E342E), Offset(postX, postY - scale * 0.96f), Offset(postX + scale * 0.22f, postY - scale * 0.96f), 2.4f, StrokeCap.Round)

    val lx = postX + scale * 0.22f
    val ly = postY - scale * 0.74f
    drawLine(Color(0xFFD4AF37), Offset(lx, postY - scale * 0.96f), Offset(lx, ly - scale * 0.14f), 1.4f)
    // Lantern halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFD54F).copy(alpha = (if (isNight) 0.68f else 0.28f) * pulse), Color.Transparent),
            center = Offset(lx, ly),
            radius = scale * 0.36f,
        ),
        radius = scale * 0.36f,
        center = Offset(lx, ly),
    )
    // Lantern dome + hexagonal body
    val fanoos = Path().apply {
        moveTo(lx, ly - scale * 0.16f)
        lineTo(lx + scale * 0.10f, ly - scale * 0.06f)
        lineTo(lx + scale * 0.08f, ly + scale * 0.12f)
        lineTo(lx - scale * 0.08f, ly + scale * 0.12f)
        lineTo(lx - scale * 0.10f, ly - scale * 0.06f)
        close()
    }
    drawPath(fanoos, color = Color(0xFFFFE082).copy(alpha = 0.95f))
    drawPath(fanoos, color = Color(0xFFB8860B), style = Stroke(width = 1.6f))
    drawCircle(Color(0xFFFFFDE7).copy(alpha = pulse), radius = scale * 0.035f, center = Offset(lx, ly + scale * 0.02f))
}

private fun DrawScope.drawHanukkahCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    smokePhase: Float,
    isNight: Boolean,
) {
    // 1. Royal blue, ice-blue & silver twinkling roofline lights
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.16f, top + scale * 0.04f)
    val roofPeak = Offset(cabinX, top - scale * 0.60f)
    val roofRight = Offset(left + bodyW + scale * 0.16f, top + scale * 0.04f)
    val hanukkahBulbs = listOf(Color(0xFF40C4FF), Color(0xFFFFFFFF), Color(0xFF448AFF), Color(0xFFE1F5FE))

    for (i in 0..8) {
        val t = i / 8f
        val pt = if (t <= 0.5f) {
            val u = t * 2f
            Offset(roofLeft.x + (roofPeak.x - roofLeft.x) * u, roofLeft.y + (roofPeak.y - roofLeft.y) * u)
        } else {
            val u = (t - 0.5f) * 2f
            Offset(roofPeak.x + (roofRight.x - roofPeak.x) * u, roofPeak.y + (roofRight.y - roofPeak.y) * u)
        }
        val wave = 0.5f + 0.5f * sin((smokePhase * 2f + i * 0.28f) * 2.0 * PI).toFloat()
        val pulse = 0.35f + 0.65f * (wave * wave)
        val c = hanukkahBulbs[i % hanukkahBulbs.size]
        drawCircle(c.copy(alpha = (if (isNight) 0.45f else 0.18f) * pulse), radius = scale * (0.075f + 0.05f * pulse), center = pt)
        drawCircle(c.copy(alpha = (0.45f + 0.55f * pulse).coerceIn(0.4f, 1f)), radius = scale * 0.038f, center = pt)
    }

    // 2. Glowing 9-branched golden Hanukkiah (Menorah) beside the cabin
    val mx = cabinX - scale * 1.18f
    val my = cabinY + scale * 0.04f
    val gold = Color(0xFFFFD54F)
    val darkGold = Color(0xFFD4A017)

    // Base & central stem (shamash)
    drawLine(darkGold, Offset(mx - scale * 0.18f, my), Offset(mx + scale * 0.18f, my), 3.2f, StrokeCap.Round)
    drawLine(gold, Offset(mx, my), Offset(mx, my - scale * 0.72f), 2.8f, StrokeCap.Round)

    // 4 curved pairs of side branches (8 candles + 1 taller center shamash = 9)
    val branchOffsets = listOf(0.11f, 0.21f, 0.31f, 0.41f)
    branchOffsets.forEachIndexed { idx, xFrac ->
        val bx = scale * xFrac
        val armY = my - scale * (0.34f - idx * 0.03f)
        val topY = my - scale * 0.62f
        val leftArc = Path().apply {
            moveTo(mx, armY)
            quadraticTo(mx - bx, armY, mx - bx, topY)
        }
        val rightArc = Path().apply {
            moveTo(mx, armY)
            quadraticTo(mx + bx, armY, mx + bx, topY)
        }
        drawPath(leftArc, color = gold, style = Stroke(width = 1.9f, cap = StrokeCap.Round))
        drawPath(rightArc, color = gold, style = Stroke(width = 1.9f, cap = StrokeCap.Round))
    }

    // 9 flickering warm candle flames
    val candleTips = buildList {
        add(Offset(mx, my - scale * 0.76f)) // center shamash
        branchOffsets.forEach { xFrac ->
            add(Offset(mx - scale * xFrac, my - scale * 0.66f))
            add(Offset(mx + scale * xFrac, my - scale * 0.66f))
        }
    }
    candleTips.forEachIndexed { idx, tip ->
        val flicker = 0.70f + 0.30f * sin((smokePhase * 3f + idx * 0.21f) * 2.0 * PI).toFloat().let { it * it }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFCA28).copy(alpha = (if (isNight) 0.58f else 0.25f) * flicker), Color.Transparent),
                center = tip,
                radius = scale * 0.14f,
            ),
            radius = scale * 0.14f,
            center = tip,
        )
        drawCircle(Color(0xFFFFB300), radius = scale * 0.032f, center = tip)
        drawCircle(Color(0xFFFFFDE7).copy(alpha = flicker), radius = scale * 0.017f, center = Offset(tip.x, tip.y - scale * 0.01f))
    }
}

private fun DrawScope.drawLunarNewYearCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    smokePhase: Float,
    isNight: Boolean,
) {
    // 1. Glowing red & gold silk lanterns hanging along the cabin eaves
    val bodyW = scale * 1.45f
    val bodyH = scale * 0.78f
    val left = cabinX - bodyW / 2f
    val top = cabinY - bodyH
    val roofLeft = Offset(left - scale * 0.14f, top + scale * 0.06f)
    val roofPeak = Offset(cabinX, top - scale * 0.56f)
    val roofRight = Offset(left + bodyW + scale * 0.14f, top + scale * 0.06f)

    val anchors = listOf(
        roofLeft,
        Offset((roofLeft.x + roofPeak.x) * 0.5f, (roofLeft.y + roofPeak.y) * 0.5f),
        Offset((roofRight.x + roofPeak.x) * 0.5f, (roofRight.y + roofPeak.y) * 0.5f),
        roofRight,
    )
    anchors.forEachIndexed { idx, anchor ->
        val sway = sin((smokePhase * 2.0 * PI) + idx * 1.1).toFloat() * scale * 0.025f
        val lx = anchor.x + sway
        val ly = anchor.y + scale * 0.16f
        val glow = 0.75f + 0.25f * sin((smokePhase * 2f + idx * 0.3f) * 2.0 * PI).toFloat().let { it * it }

        drawLine(Color(0xFFFFD54F), anchor, Offset(lx, ly - scale * 0.07f), 1.2f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF5252).copy(alpha = (if (isNight) 0.55f else 0.22f) * glow), Color.Transparent),
                center = Offset(lx, ly),
                radius = scale * 0.22f,
            ),
            radius = scale * 0.22f,
            center = Offset(lx, ly),
        )
        // Red lantern oval + gold caps & tassel
        drawOval(
            color = Color(0xFFD50000),
            topLeft = Offset(lx - scale * 0.085f, ly - scale * 0.065f),
            size = Size(scale * 0.17f, scale * 0.13f),
        )
        drawOval(
            color = Color(0xFFFF5252).copy(alpha = 0.85f * glow),
            topLeft = Offset(lx - scale * 0.045f, ly - scale * 0.055f),
            size = Size(scale * 0.09f, scale * 0.11f),
        )
        drawLine(Color(0xFFFFD54F), Offset(lx - scale * 0.05f, ly - scale * 0.065f), Offset(lx + scale * 0.05f, ly - scale * 0.065f), 2.0f)
        drawLine(Color(0xFFFFD54F), Offset(lx, ly + scale * 0.065f), Offset(lx, ly + scale * 0.15f), 1.5f, StrokeCap.Round)
    }

    // 2. Taller celebratory lantern post beside the porch
    val postX = cabinX - scale * 1.16f
    val postY = cabinY + scale * 0.04f
    drawLine(Color(0xFF5D4037), Offset(postX, postY), Offset(postX, postY - scale * 0.92f), 3.0f, StrokeCap.Round)
    drawLine(Color(0xFF5D4037), Offset(postX - scale * 0.18f, postY - scale * 0.92f), Offset(postX + scale * 0.18f, postY - scale * 0.92f), 2.4f, StrokeCap.Round)
    val postLantern = Offset(postX - scale * 0.16f, postY - scale * 0.76f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF5252).copy(alpha = if (isNight) 0.58f else 0.22f), Color.Transparent),
            center = postLantern,
            radius = scale * 0.24f,
        ),
        radius = scale * 0.24f,
        center = postLantern,
    )
    drawOval(
        color = Color(0xFFD50000),
        topLeft = Offset(postLantern.x - scale * 0.09f, postLantern.y - scale * 0.07f),
        size = Size(scale * 0.18f, scale * 0.14f),
    )
    drawLine(Color(0xFFFFD54F), Offset(postLantern.x, postLantern.y + scale * 0.07f), Offset(postLantern.x, postLantern.y + scale * 0.17f), 1.6f, StrokeCap.Round)
}

private fun DrawScope.drawVesakCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    smokePhase: Float,
    isNight: Boolean,
) {
    // Serene glowing lotus lantern beside the cabin porch
    val lx = cabinX - scale * 1.10f
    val ly = cabinY + scale * 0.02f
    val pulse = 0.72f + 0.28f * sin(smokePhase * 2.0 * PI).toFloat().let { it * it }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE082).copy(alpha = (if (isNight) 0.65f else 0.28f) * pulse), Color.Transparent),
            center = Offset(lx, ly - scale * 0.10f),
            radius = scale * 0.34f,
        ),
        radius = scale * 0.34f,
        center = Offset(lx, ly - scale * 0.10f),
    )
    // Pink lotus petals cradling a warm golden light
    drawOval(Color(0xFFF48FB1), Offset(lx - scale * 0.20f, ly - scale * 0.14f), Size(scale * 0.18f, scale * 0.11f))
    drawOval(Color(0xFFF48FB1), Offset(lx + scale * 0.02f, ly - scale * 0.14f), Size(scale * 0.18f, scale * 0.11f))
    drawOval(Color(0xFFF8BBD0), Offset(lx - scale * 0.12f, ly - scale * 0.19f), Size(scale * 0.24f, scale * 0.14f))
    drawCircle(Color(0xFFFFF59D).copy(alpha = pulse), radius = scale * 0.055f, center = Offset(lx, ly - scale * 0.13f))
}

private fun DrawScope.drawVesakRiverLotuses(
    w: Float,
    h: Float,
    phase: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    // Glowing floating pink & gold lotus lanterns drifting serenely along the river/valley
    val lotuses = listOf(
        Triple(0.32f, 0.77f, 0.0f),
        Triple(0.45f, 0.81f, 0.25f),
        Triple(0.56f, 0.78f, 0.55f),
        Triple(0.64f, 0.84f, 0.80f),
        Triple(0.24f, 0.83f, 0.40f),
    )
    lotuses.forEachIndexed { idx, (rx, ry, offset) ->
        val x = w * rx + sin((phase + offset) * 2.0 * PI).toFloat() * 12f
        val y = h * ry + cos((phase + offset) * 2.0 * PI).toFloat() * 3.5f
        val pulse = 0.65f + 0.35f * sin((twinkle + offset) * PI).toFloat().let { it * it }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE082).copy(alpha = (if (isNight) 0.58f else 0.25f) * pulse), Color.Transparent),
                center = Offset(x, y),
                radius = 16f,
            ),
            radius = 16f,
            center = Offset(x, y),
        )
        drawOval(Color(0xFFF48FB1).copy(alpha = 0.92f), Offset(x - 7.5f, y - 3.5f), Size(15f, 7f))
        drawOval(Color(0xFFFCE4EC).copy(alpha = 0.95f), Offset(x - 4.5f, y - 5.5f), Size(9f, 6.5f))
        drawCircle(Color(0xFFFFF59D).copy(alpha = pulse), radius = 2.4f, center = Offset(x, y - 2.5f))
    }
}

private fun DrawScope.drawGoldenLightMotes(
    w: Float,
    h: Float,
    phase: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    val motes = listOf(
        Triple(0.14f, 0.82f, 0.1f), Triple(0.28f, 0.77f, 0.35f), Triple(0.42f, 0.84f, 0.6f),
        Triple(0.58f, 0.79f, 0.2f), Triple(0.74f, 0.83f, 0.75f), Triple(0.88f, 0.76f, 0.45f),
    )
    val alphaMult = if (isNight) 0.90f else 0.35f
    motes.forEachIndexed { idx, (mx, my, offset) ->
        val p = (phase + offset) % 1f
        val x = w * mx + sin(p * 2.0 * PI + idx * 1.5).toFloat() * 12f
        val y = h * (my - p * 0.20f)
        val fade = (p * 4f).coerceIn(0f, 1f) * ((1f - p) * 3.5f).coerceIn(0f, 1f)
        val pulse = 0.55f + 0.45f * sin((twinkle + offset) * PI).toFloat().let { it * it }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFD54F).copy(alpha = 0.55f * fade * pulse * alphaMult), Color.Transparent),
                center = Offset(x, y),
                radius = 11f,
            ),
            radius = 11f,
            center = Offset(x, y),
        )
        drawCircle(
            color = Color(0xFFFFF8E1).copy(alpha = 0.90f * fade * pulse * alphaMult),
            radius = 2.2f,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawInteractiveFireworkBurst(
    center: Offset,
    maxRadius: Float,
    progress: Float,
) {
    val radius = maxRadius * (1f - (1f - progress) * (1f - progress))
    val alpha = ((1f - progress) * 1.15f).coerceIn(0f, 0.95f)
    val palette = listOf(Color(0xFFFFD740), Color(0xFFFF5252), Color(0xFF40C4FF), Color(0xFFE040FB))
    val gravity = progress * progress * 22f

    if (progress < 0.35f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF59D).copy(alpha = (0.35f - progress) * 1.5f), Color.Transparent),
                center = center,
                radius = radius * 1.4f + 12f,
            ),
            radius = radius * 1.4f + 12f,
            center = center,
        )
    }
    val rays = 16
    for (i in 0 until rays) {
        val angle = i * 2.0 * PI / rays
        val innerR = radius * 0.42f
        val sx = center.x + (cos(angle) * innerR).toFloat()
        val sy = center.y + (sin(angle) * innerR).toFloat() + gravity * 0.45f
        val ex = center.x + (cos(angle) * radius).toFloat()
        val ey = center.y + (sin(angle) * radius).toFloat() + gravity
        val c = palette[i % palette.size]
        drawLine(
            color = c.copy(alpha = alpha * 0.88f),
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = Color.White.copy(alpha = alpha), radius = 2.0f, center = Offset(ex, ey))
    }
}

private fun isPointInSky(xFrac: Float, yFrac: Float): Boolean {
    // Approximate twin-mountain ridgeline so taps on peaks never trigger sky effects
    val ridgeY = when {
        xFrac <= 0.19f -> 0.61f - (xFrac / 0.19f) * 0.12f
        xFrac <= 0.43f -> 0.49f + ((xFrac - 0.19f) / 0.24f) * 0.155f
        xFrac <= 0.57f -> 0.645f
        xFrac <= 0.80f -> 0.645f - ((xFrac - 0.57f) / 0.23f) * 0.165f
        else -> 0.48f + ((xFrac - 0.80f) / 0.20f) * 0.10f
    }
    return yFrac < (ridgeY - 0.03f)
}

private fun isPointInRiver(xFrac: Float, yFrac: Float): Boolean = when {
    yFrac in 0.67f..0.725f -> xFrac in 0.24f..0.55f
    yFrac in 0.725f..0.775f -> xFrac in 0.12f..0.44f
    yFrac in 0.775f..0.835f -> xFrac in 0.14f..0.50f
    yFrac in 0.835f..0.91f -> xFrac in 0.02f..0.42f
    else -> false
}

private fun DrawScope.drawInteractiveShootingStar(
    start: Offset,
    w: Float,
    h: Float,
    progress: Float,
) {
    val dx = w * 0.26f
    val dy = h * 0.055f
    val head = Offset(start.x + dx * progress, start.y + dy * progress)
    val tailP = (progress - 0.24f).coerceAtLeast(0f)
    val tail = Offset(start.x + dx * tailP, start.y + dy * tailP)
    val alpha = (progress * 5f).coerceIn(0f, 1f) * ((1f - progress) * 1.6f).coerceIn(0f, 1f)

    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color(0xFFB3E5FC).copy(alpha = 0.7f * alpha), Color.White.copy(alpha = alpha)),
            start = tail,
            end = head,
        ),
        start = tail,
        end = head,
        strokeWidth = 2.6f,
        cap = StrokeCap.Round,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.9f * alpha), Color.Transparent),
            center = head,
            radius = 12f,
        ),
        radius = 12f,
        center = head,
    )
    drawCircle(Color.White.copy(alpha = alpha), radius = 2.4f, center = head)
}

private fun DrawScope.drawInteractiveBirdFlock(
    origin: Offset,
    w: Float,
    h: Float,
    progress: Float,
) {
    // 3 small alpine birds taking flight smoothly across the sky
    val birds = listOf(
        Triple(0f, 0f, 8.5f),
        Triple(-18f, 11f, 7.0f),
        Triple(-11f, -12f, 6.2f),
    )
    val dir = if (origin.x > w * 0.55f) -1f else 1f
    val alpha = (progress * 5f).coerceIn(0f, 1f) * ((1f - progress) * 2.2f).coerceIn(0f, 1f)
    val birdColor = Color(0xFF1D3557).copy(alpha = 0.78f * alpha)

    birds.forEachIndexed { idx, (ox, oy, wing) ->
        val speed = 1f + idx * 0.12f
        val x = origin.x + ox + dir * w * 0.24f * progress * speed
        val y = origin.y + oy - h * 0.045f * progress + sin(progress * 6.0 * PI + idx * 1.4).toFloat() * 4.5f
        val flap = sin(progress * 10.0 * PI + idx * 1.6).toFloat() * wing * 0.45f
        val path = Path().apply {
            moveTo(x - wing, y + flap)
            quadraticTo(x - wing * 0.45f, y - wing * 0.42f, x, y + 1f)
            quadraticTo(x + wing * 0.45f, y - wing * 0.42f, x + wing, y + flap)
        }
        drawPath(path, color = birdColor, style = Stroke(width = 1.9f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawInteractiveWaterRipple(
    center: Offset,
    progress: Float,
) {
    for (ring in 0..1) {
        val rp = (progress - ring * 0.18f).coerceIn(0f, 1f)
        if (rp <= 0f || rp >= 1f) continue
        val alpha = ((1f - rp) * 0.72f).coerceIn(0f, 0.72f)
        val rx = 10f + rp * 48f
        val ry = 3.5f + rp * 14f
        drawOval(
            color = Color(0xFFE1F5FE).copy(alpha = alpha),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.8f * (1f - rp * 0.5f)),
        )
    }
}

private fun hash01(seed: Int): Float {
    val v = sin(seed * 12.9898 + 78.233) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat()
}

private fun DrawScope.drawSleetMix(width: Float, maxHeight: Float, phase: Float) {
    // Organic randomized mix of icy rain streaks and white sleet pellets (integer speeds = seamless loop)
    for (i in 0 until 34) {
        val baseX = hash01(i * 17 + 3) * width
        val yOffset = hash01(i * 31 + 11)
        val intSpeed = if (hash01(i * 43 + 5) > 0.45f) 2f else 1f
        val yProgress = (phase * intSpeed + yOffset) % 1f
        val y = yProgress * maxHeight
        val sway = (hash01(i * 59 + 7) - 0.5f) * 14f
        val x = (baseX - yProgress * 22f + sway + width * 2f) % width
        val isPellet = hash01(i * 23 + 19) > 0.46f
        if (!isPellet) {
            val len = 12f + hash01(i * 67 + 2) * 10f
            drawLine(
                color = Color(0x99C4E8FF).copy(alpha = 0.45f + hash01(i * 71) * 0.35f),
                start = Offset(x, y),
                end = Offset(x - len * 0.28f, y + len),
                strokeWidth = 1.2f + hash01(i * 73) * 0.6f,
                cap = StrokeCap.Round,
            )
        } else {
            val r = 1.8f + hash01(i * 79 + 1) * 1.5f
            drawCircle(
                color = Color(0xE6F0F9FF).copy(alpha = 0.65f + hash01(i * 83) * 0.30f),
                radius = r,
                center = Offset(x, y),
            )
        }
    }
}

private fun DrawScope.drawHailstorm(width: Float, maxHeight: Float, phase: Float) {
    // Organic randomized icy hailstones with subtle angled fall (integer speeds = seamless loop, no lightning)
    for (i in 0 until 38) {
        val baseX = hash01(i * 29 + 7) * width
        val yOffset = hash01(i * 41 + 13)
        val intSpeed = if (hash01(i * 53 + 2) > 0.4f) 3f else 2f
        val yProgress = (phase * intSpeed + yOffset) % 1f
        val y = yProgress * maxHeight
        val slant = 24f + hash01(i * 61 + 9) * 18f
        val x = (baseX - yProgress * slant + width * 2f) % width
        val pos = Offset(x, y)
        val r = 2.0f + hash01(i * 89 + 4) * 2.2f
        val alpha = 0.65f + hash01(i * 97 + 6) * 0.30f
        drawCircle(color = Color(0x8890E0FF).copy(alpha = alpha * 0.6f), radius = r * 1.45f, center = pos)
        drawCircle(color = Color.White.copy(alpha = alpha), radius = r, center = pos)
    }
}

private fun DrawScope.drawHeavySnowBlizzard(width: Float, maxHeight: Float, phase: Float, windSign: Float) {
    // Soft blowing snow haze + dense randomized wind-driven snowfall (integer speeds = zero loop seam)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0x18FFFFFF), Color(0x28E8F4FF), Color.Transparent),
            startY = 0f,
            endY = maxHeight,
        ),
        size = Size(width, maxHeight),
    )
    for (i in 0 until 64) {
        val baseX = hash01(i * 19 + 5) * width
        val yOffset = hash01(i * 37 + 17)
        // Integer speed multipliers guarantee continuous wrap across phase 1.0 -> 0.0
        val intSpeed = if (hash01(i * 47 + 3) > 0.55f) 2f else 1f
        val yProgress = (phase * intSpeed + yOffset) % 1f
        val y = yProgress * maxHeight
        val windDrift = (0.28f + hash01(i * 59 + 8) * 0.22f) * width * windSign
        val flutter = sin((yProgress * 2.0 + hash01(i * 71)) * PI).toFloat() * 10f
        val x = (baseX + yProgress * windDrift + flutter + width * 4f) % width
        val radius = 1.6f + hash01(i * 83 + 2) * 2.8f
        val alpha = 0.42f + hash01(i * 97 + 1) * 0.50f
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawWindyGusts(
    w: Float,
    h: Float,
    particlePhase: Float,
    drift: Float,
    windSign: Float,
    isNight: Boolean,
) {
    val streakColor = if (isNight) Color(0x30C7E2FF) else Color(0x3DFFFFFF)
    val streakYs = listOf(0.46f, 0.58f, 0.68f, 0.78f)
    streakYs.forEachIndexed { idx, yFrac ->
        val t = (particlePhase + idx * 0.27f) % 1f
        val span = w * 1.4f
        val headX = if (windSign > 0f) t * span - w * 0.2f else w * 1.2f - t * span
        val len = w * (0.14f + (idx % 2) * 0.06f) * windSign
        val y = h * yFrac
        val ribbon = Path().apply {
            moveTo(headX - len, y + 4f)
            quadraticTo(headX - len * 0.45f, y - 7f, headX, y)
        }
        val fade = sin(t * PI).toFloat().coerceIn(0f, 1f)
        drawPath(
            path = ribbon,
            color = streakColor.copy(alpha = streakColor.alpha * fade),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round),
        )
    }

    // Subtle wind-swept leaves tumbling across the valley
    val leafColor = if (isNight) Color(0x88396356) else Color(0xB858A866)
    for (i in 0 until 7) {
        val t = (drift * 3f + hash01(i * 31 + 7)) % 1f
        val lx = if (windSign > 0f) t * w * 1.15f - w * 0.08f else w * 1.08f - t * w * 1.15f
        val ly = h * (0.64f + (i % 4) * 0.055f) + sin((t * 6.0 + i) * PI).toFloat() * 10f
        val fade = sin(t * PI).toFloat().coerceIn(0f, 1f)
        drawOval(
            color = leafColor.copy(alpha = leafColor.alpha * fade),
            topLeft = Offset(lx - 4.5f, ly - 2.2f),
            size = Size(9f, 4.4f),
        )
    }
}

private fun DrawScope.drawFrostSheen(
    w: Float,
    h: Float,
    twinkle: Float,
    isNight: Boolean,
) {
    // Subtle twinkling frost crystal glints across the chilled meadow
    val glints = listOf(
        Triple(0.10f, 0.785f, 0.0f),
        Triple(0.44f, 0.755f, 0.22f),
        Triple(0.56f, 0.805f, 0.45f),
        Triple(0.71f, 0.775f, 0.68f),
        Triple(0.84f, 0.790f, 0.86f),
    )
    glints.forEach { (gx, gy, offset) ->
        val sparkle = sin((twinkle + offset) * PI).toFloat().let { it * it }
        val pos = Offset(w * gx, h * gy)
        val arm = 3.2f + sparkle * 3.0f
        val glintColor = Color(0xFFE6F7FF).copy(alpha = (0.30f + 0.65f * sparkle) * if (isNight) 0.75f else 1f)
        drawLine(glintColor, Offset(pos.x - arm, pos.y), Offset(pos.x + arm, pos.y), strokeWidth = 1.2f, cap = StrokeCap.Round)
        drawLine(glintColor, Offset(pos.x, pos.y - arm), Offset(pos.x, pos.y + arm), strokeWidth = 1.2f, cap = StrokeCap.Round)
    }
}

/**
 * Optional full-screen precipitation overlay drawn gently over the entire viewport when
 * "Full-Screen Weather Effects" is enabled in Settings > Scene.
 * Automatically pauses when the app is backgrounded and intercepts zero touch events.
 */
@Composable
fun FullScreenWeatherOverlay(
    condition: WeatherCondition,
    isDay: Boolean,
    windDirectionDeg: Int,
    modifier: Modifier = Modifier,
) {
    val hasPrecipitation = condition == WeatherCondition.DRIZZLE ||
        condition == WeatherCondition.LIGHT_RAIN ||
        condition == WeatherCondition.RAINY ||
        condition == WeatherCondition.SLEET ||
        condition == WeatherCondition.THUNDERSTORM ||
        condition == WeatherCondition.HAIL ||
        condition == WeatherCondition.SNOWY ||
        condition == WeatherCondition.HEAVY_SNOW
    if (!hasPrecipitation) return

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val infinite = rememberInfiniteTransition(label = "fullScreenWeatherFx")
    val phaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fullScreenPhase",
    )

    Canvas(modifier = modifier) {
        if (!isResumed) return@Canvas
        val phase = phaseState.value
        val w = size.width
        val h = size.height
        val windSign = if (windDirectionDeg in 0..179) -1f else 1f

        when (condition) {
            WeatherCondition.DRIZZLE -> {
                for (i in 0 until 44) {
                    val baseX = hash01(i * 19 + 5) * w
                    val yOffset = hash01(i * 31 + 13)
                    val intSpeed = if (hash01(i * 41 + 2) > 0.5f) 2f else 1f
                    val y = ((phase * intSpeed + yOffset) % 1f) * h
                    val x = (baseX - y * 0.06f + w) % w
                    val len = 14f + hash01(i * 53) * 10f
                    drawLine(
                        color = Color.White.copy(alpha = if (isDay) 0.24f else 0.18f),
                        start = Offset(x, y),
                        end = Offset(x - 2.5f, y + len),
                        strokeWidth = 1.1f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherCondition.LIGHT_RAIN, WeatherCondition.RAINY, WeatherCondition.THUNDERSTORM -> {
                val count = when (condition) {
                    WeatherCondition.LIGHT_RAIN -> 42
                    WeatherCondition.RAINY -> 68
                    else -> 88
                }
                val baseAlpha = when (condition) {
                    WeatherCondition.LIGHT_RAIN -> 0.28f
                    WeatherCondition.RAINY -> 0.36f
                    else -> 0.44f
                }
                for (i in 0 until count) {
                    val baseX = hash01(i * 23 + 7) * w
                    val yOffset = hash01(i * 37 + 11)
                    val intSpeed = if (hash01(i * 47 + 3) > 0.45f) 3f else 2f
                    val y = ((phase * intSpeed + yOffset) % 1f) * h
                    val slant = if (condition == WeatherCondition.THUNDERSTORM) 0.16f else 0.09f
                    val x = (baseX - y * slant + w * 2f) % w
                    val len = 24f + hash01(i * 61 + 4) * 26f
                    val alpha = baseAlpha * (0.55f + hash01(i * 71) * 0.45f)
                    drawLine(
                        color = Color(0xFFE3F4FF).copy(alpha = alpha),
                        start = Offset(x, y),
                        end = Offset(x - len * slant, y + len),
                        strokeWidth = 1.2f + hash01(i * 79) * 0.7f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherCondition.SLEET -> drawSleetMix(w, h, phase)
            WeatherCondition.HAIL -> drawHailstorm(w, h, phase)
            WeatherCondition.SNOWY -> {
                for (i in 0 until 48) {
                    val baseX = hash01(i * 17 + 9) * w
                    val yOffset = hash01(i * 29 + 3)
                    val yProgress = (phase + yOffset) % 1f
                    val y = yProgress * h
                    val sway = sin((yProgress * 2.0 + hash01(i * 43)) * PI).toFloat() * 14f
                    val x = (baseX + sway + w) % w
                    val r = 2.0f + hash01(i * 59) * 2.6f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.38f + hash01(i * 67) * 0.36f),
                        radius = r,
                        center = Offset(x, y),
                    )
                }
            }
            WeatherCondition.HEAVY_SNOW -> drawHeavySnowBlizzard(w, h, phase, windSign)
            else -> Unit
        }
    }
}
