package com.horizon.weather.ui.weather

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
    moonPhaseName: String = "Waxing Crescent",
    moonIllumination: Int = 35,
    windKmh: Int = 10,
    windDirectionDeg: Int = 225,
    scrollProgressProvider: () -> Float = { 0f },
    seasonalEvent: SeasonalEvent = SeasonalEvent.NONE,
    modifier: Modifier = Modifier,
) {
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
        val drift = driftState.value
        val particlePhase = particlePhaseState.value
        val smokePhase = smokePhaseState.value
        val twinkle = twinkleState.value
        val stormClock = stormClockState.value
        val w = size.width
        val h = size.height
        val effectiveNight = !isDay || condition == WeatherCondition.CLEAR_NIGHT
        val isSnowy = condition == WeatherCondition.SNOWY
        val isRainy = condition == WeatherCondition.RAINY || condition == WeatherCondition.THUNDERSTORM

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

        // 2. Celestial elements (stars, moon, sun, sunbeams, golden saddle sun, storm lightning)
        if (effectiveNight && condition != WeatherCondition.GOLDEN_HOUR && condition != WeatherCondition.SUNNY) {
            val starAlphaMult = when (condition) {
                WeatherCondition.CLEAR_NIGHT -> 1.0f
                WeatherCondition.MOSTLY_CLOUDY, WeatherCondition.SNOWY -> 0.55f
                WeatherCondition.FOGGY, WeatherCondition.RAINY -> 0.25f
                else -> 0.15f
            }
            drawStarfield(w, h * 0.56f, twinkle, starAlphaMult)
            if (condition != WeatherCondition.THUNDERSTORM) {
                val moonX = if (condition == WeatherCondition.FOGGY) w * 0.56f else w * 0.78f
                drawLiveMoonPhase(
                    center = Offset(moonX, h * 0.21f),
                    radius = w * 0.062f,
                    skyColor = palette.skyTop,
                    phaseName = moonPhaseName,
                    illuminationPct = moonIllumination,
                )
            }
            if (seasonalEvent == SeasonalEvent.HALLOWEEN && condition != WeatherCondition.THUNDERSTORM) {
                drawHalloweenBats(w, h, drift)
            }
        }

        var activeLightningIntensity = 0f
        when (condition) {
            WeatherCondition.SUNNY -> {
                val sunCenter = Offset(w * 0.80f, h * 0.22f)
                drawSunbeams(sunCenter, w, h)
                drawSunWithHalo(sunCenter, w * 0.080f, palette.celestialGlow)
                drawGlidingBirds(w, h, drift)
            }
            WeatherCondition.GOLDEN_HOUR -> {
                drawSunWithHalo(Offset(w * 0.50f, h * 0.56f), w * 0.105f, palette.celestialGlow)
            }
            WeatherCondition.THUNDERSTORM -> {
                activeLightningIntensity = drawRandomLightning(w, h, stormClock, palette.celestialGlow)
            }
            else -> Unit
        }

        // 3. Soft drifting painterly clouds (seamlessly looping, subtle scroll parallax)
        if (condition != WeatherCondition.CLEAR_NIGHT) {
            translate(top = -p * h * 0.02f) {
                val cloudAlpha = when {
                    effectiveNight -> 0.36f
                    condition == WeatherCondition.SUNNY -> 0.24f
                    condition == WeatherCondition.GOLDEN_HOUR -> 0.30f
                    condition == WeatherCondition.MOSTLY_CLOUDY -> 0.52f
                    condition == WeatherCondition.THUNDERSTORM -> 0.46f
                    else -> 0.45f
                }
                val cloudColor = when {
                    effectiveNight && condition == WeatherCondition.FOGGY -> Color(0xFF6B8096)
                    effectiveNight -> Color(0xFF2C4166)
                    condition == WeatherCondition.GOLDEN_HOUR -> Color(0xFFFFD8B0)
                    condition == WeatherCondition.THUNDERSTORM -> Color(0xFF3A4C70)
                    condition == WeatherCondition.RAINY -> Color(0xFFC5D7E8)
                    else -> Color.White
                }
                val cloudSpan = w * 1.6f
                val cloudOffset = w * 0.30f
                drawCloudCluster(
                    centerX = ((w * 0.25f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                    centerY = h * 0.19f,
                    scale = w * 0.24f,
                    color = cloudColor.copy(alpha = cloudAlpha),
                )
                drawCloudCluster(
                    centerX = ((w * 0.95f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                    centerY = h * 0.31f,
                    scale = w * 0.29f,
                    color = cloudColor.copy(alpha = cloudAlpha * 0.88f),
                )
                if (condition == WeatherCondition.MOSTLY_CLOUDY || condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.RAINY) {
                    drawCloudCluster(
                        centerX = ((w * 0.58f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                        centerY = h * 0.13f,
                        scale = w * 0.21f,
                        color = cloudColor.copy(alpha = cloudAlpha * 0.74f),
                    )
                }
            }
        }

        // 4. Unified Twin Alpine Mountain Peaks (far depth plane)
        translate(top = -p * h * 0.045f) {
            drawTwinMountains(w, h, palette, isSnowy, condition == WeatherCondition.GOLDEN_HOUR)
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

            // 7. Unified Winding S-Curve Valley River (rain ripples or storm flash)
            drawValleyRiver(
                w = w,
                h = h,
                condition = condition,
                effectiveNight = effectiveNight,
                particlePhase = particlePhase,
                lightningIntensity = activeLightningIntensity,
            )

            // 8. Animated Rising Chimney Smoke (night themes only, reacts to live wind speed & direction)
            val windFactor = ((windKmh - 8f) / 42f).coerceIn(0f, 1f)
            val windSign = if (windDirectionDeg in 0..179) -1f else 1f
            val cabinX = w * 0.77f
            val cabinY = h * 0.755f
            val cabinScale = w * 0.068f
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
            drawDetailedCabin(
                baseX = cabinX,
                baseY = cabinY,
                scale = cabinScale,
                isDay = !effectiveNight,
                litWindows = effectiveNight ||
                    condition == WeatherCondition.GOLDEN_HOUR ||
                    condition == WeatherCondition.THUNDERSTORM ||
                    condition == WeatherCondition.RAINY ||
                    condition == WeatherCondition.SNOWY ||
                    condition == WeatherCondition.FOGGY,
                snowy = isSnowy,
                windowGlow = palette.windowGlow,
            )

            // 9b. Seasonal holiday decorations right beside the cabin (Christmas, Halloween, Easter)
            if (seasonalEvent != SeasonalEvent.NONE) {
                drawSeasonalCabinAdditions(
                    event = seasonalEvent,
                    cabinX = cabinX,
                    cabinY = cabinY,
                    scale = cabinScale,
                    twinkle = twinkle,
                    isNight = effectiveNight || condition == WeatherCondition.GOLDEN_HOUR,
                    snowy = isSnowy,
                )
            }

            // 10. Unified Pine Tree Clusters (sways naturally with live wind speed & storms)
            val effectiveWind = if (condition == WeatherCondition.THUNDERSTORM) maxOf(windFactor, 0.85f) else windFactor
            val windLean = if (effectiveWind > 0.12f) {
                (sin(particlePhase * 2.0 * PI).toFloat() * 4.5f + 4.5f) * effectiveWind * windSign
            } else {
                0f
            }
            val pineColor = palette.treeSilhouette
            drawPineTree(w * 0.06f, h * 0.765f, w * 0.038f, h * 0.115f, pineColor, isSnowy, windLean)
            drawPineTree(w * 0.115f, h * 0.752f, w * 0.030f, h * 0.092f, pineColor.copy(alpha = 0.88f), isSnowy, windLean)
            drawPineTree(w * 0.165f, h * 0.742f, w * 0.023f, h * 0.072f, pineColor.copy(alpha = 0.78f), isSnowy, windLean)
            drawPineTree(w * 0.885f, h * 0.752f, w * 0.034f, h * 0.098f, pineColor, isSnowy, windLean)
            drawPineTree(w * 0.935f, h * 0.762f, w * 0.036f, h * 0.108f, pineColor, isSnowy, windLean)
            drawPineTree(w * 0.655f, h * 0.742f, w * 0.022f, h * 0.065f, pineColor.copy(alpha = 0.76f), isSnowy, windLean)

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

            // Tiny wildflowers on foreground right hill during Sunny Day
            if (condition == WeatherCondition.SUNNY) {
                drawWildflowers(w, h)
            }
        }

        // 12. Dynamic weather overlays (multi-depth rain, multi-depth snow, or drifting valley fog)
        when {
            isRainy -> drawRainStreaks(w, h * 0.90f, particlePhase, heavy = condition == WeatherCondition.THUNDERSTORM)
            isSnowy -> drawSnowflakes(w, h * 0.90f, particlePhase)
            condition == WeatherCondition.FOGGY -> drawFogLayers(w, h, drift, isNight = effectiveNight)
        }
    }
}

private fun DrawScope.drawTwinMountains(
    w: Float,
    h: Float,
    palette: WeatherPalette,
    isSnowy: Boolean,
    isGoldenHour: Boolean,
) {
    // Soft distant misty ridge visible through the central valley pass
    val distantRidge = Path().apply {
        moveTo(w * 0.25f, h)
        lineTo(w * 0.25f, h * 0.65f)
        quadraticTo(w * 0.40f, h * 0.585f, w * 0.50f, h * 0.625f)
        quadraticTo(w * 0.60f, h * 0.575f, w * 0.75f, h * 0.65f)
        lineTo(w * 0.75f, h)
        close()
    }
    drawPath(distantRidge, color = palette.farMountain.copy(alpha = 0.42f))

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
    val facetTint = if (isGoldenHour) Color(0x40FFD2A6) else Color(0x28FFFFFF)
    drawPath(leftFacet, color = facetTint)
    drawPath(rightFacet, color = facetTint)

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
    particlePhase: Float,
    lightningIntensity: Float,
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
        condition == WeatherCondition.SNOWY && !effectiveNight -> Color(0xFFA8D8F0) to Color(0xFF6BA8CC)
        condition == WeatherCondition.SNOWY -> Color(0xFF395B82) to Color(0xFF213A5C)
        condition == WeatherCondition.FOGGY && effectiveNight -> Color(0xFF3E5569) to Color(0xFF243545)
        condition == WeatherCondition.FOGGY -> Color(0xFF9DB5C7) to Color(0xFF6B8599)
        effectiveNight -> Color(0xFF1F3B63) to Color(0xFF102240)
        condition == WeatherCondition.RAINY -> Color(0xFF476D8A) to Color(0xFF2B4C69)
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

    if (condition == WeatherCondition.RAINY || condition == WeatherCondition.THUNDERSTORM) {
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
    drawPath(
        path = cloud,
        brush = Brush.verticalGradient(
            colors = listOf(color, color.copy(alpha = color.alpha * 0.55f)),
            startY = centerY - scale * 0.44f,
            endY = bottom,
        ),
    )
}

private fun DrawScope.drawPineTree(
    baseX: Float,
    baseY: Float,
    halfWidth: Float,
    height: Float,
    color: Color,
    snowy: Boolean = false,
    windLean: Float = 0f,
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

private fun DrawScope.drawRainStreaks(width: Float, maxHeight: Float, phase: Float, heavy: Boolean) {
    val count = if (heavy) 54 else 36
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
        val speedMult = (layer + 1).toFloat()
        val progress = (r2 + phase * speedMult) % 1f
        val y = progress * verticalSpan - 30f

        val windSlant = 7f + layer * 3.5f + r3 * 4f
        val length = (14f + layer * 8f + r3 * 9f) * if (heavy) 1.18f else 1.0f
        val stroke = (1.0f + layer * 0.55f + r3 * 0.35f) * if (heavy) 1.15f else 1.0f
        val baseAlpha = (0.16f + layer * 0.11f + r3 * 0.08f) * if (heavy) 1.25f else 1.0f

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
    isNight: Boolean,
    snowy: Boolean,
) {
    when (event) {
        SeasonalEvent.CHRISTMAS -> drawChristmasCabinDecor(cabinX, cabinY, scale, twinkle, isNight, snowy)
        SeasonalEvent.HALLOWEEN -> drawHalloweenCabinDecor(cabinX, cabinY, scale, twinkle, isNight)
        SeasonalEvent.EASTER -> drawEasterCabinDecor(cabinX, cabinY, scale)
        SeasonalEvent.NONE -> Unit
    }
}

private fun DrawScope.drawChristmasCabinDecor(
    cabinX: Float,
    cabinY: Float,
    scale: Float,
    twinkle: Float,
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
        val pulse = 0.65f + 0.35f * sin((twinkle + i * 0.22f) * PI).toFloat().let { it * it }
        val c = bulbColors[i % bulbColors.size]
        if (isNight) {
            drawCircle(c.copy(alpha = 0.38f * pulse), radius = scale * 0.11f, center = pt)
        }
        drawCircle(c.copy(alpha = (0.85f * pulse).coerceIn(0.4f, 1f)), radius = scale * 0.042f, center = pt)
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

    // Glowing golden star topper
    val starCenter = Offset(treeX, treeBaseY - treeH - scale * 0.04f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xBBFFE066), Color.Transparent),
            center = starCenter,
            radius = scale * 0.28f,
        ),
        radius = scale * 0.28f,
        center = starCenter,
    )
    drawCircle(color = Color(0xFFFFEE88), radius = scale * 0.075f, center = starCenter)

    // Twinkling ornaments / fairy lights on the tree
    val ornaments = listOf(
        Triple(-0.10f, 0.72f, Color(0xFFFF5252)),
        Triple(0.14f, 0.64f, Color(0xFFFFD740)),
        Triple(-0.22f, 0.48f, Color(0xFF40C4FF)),
        Triple(0.06f, 0.44f, Color(0xFFFF5252)),
        Triple(0.24f, 0.38f, Color(0xFF69F0AE)),
        Triple(-0.28f, 0.24f, Color(0xFFFFD740)),
        Triple(0.00f, 0.22f, Color(0xFF40C4FF)),
        Triple(0.26f, 0.20f, Color(0xFFFF5252)),
    )
    ornaments.forEachIndexed { idx, (ox, oy, color) ->
        val pos = Offset(treeX + treeHalfW * ox * 1.9f, treeBaseY - treeH * oy)
        val pulse = 0.60f + 0.40f * sin((twinkle + idx * 0.19f) * PI).toFloat().let { it * it }
        if (isNight) {
            drawCircle(color.copy(alpha = 0.35f * pulse), radius = scale * 0.11f, center = pos)
        }
        drawCircle(color.copy(alpha = (0.92f * pulse).coerceIn(0.45f, 1f)), radius = scale * 0.045f, center = pos)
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
    isNight: Boolean,
) {
    // Cluster of 3 glowing pumpkins / jack-o'-lanterns beside the cabin
    val pumpkins = listOf(
        Triple(cabinX - scale * 0.96f, cabinY + scale * 0.02f, scale * 0.22f),
        Triple(cabinX - scale * 1.30f, cabinY + scale * 0.05f, scale * 0.16f),
        Triple(cabinX + scale * 0.96f, cabinY + scale * 0.03f, scale * 0.18f),
    )
    val flicker = 0.78f + 0.22f * sin(twinkle * 3.0 * PI).toFloat().let { it * it }

    pumpkins.forEach { (px, py, r) ->
        val center = Offset(px, py - r * 0.78f)
        // Warm jack-o'-lantern ground & aura glow at night/dusk
        if (isNight) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x99FF9100).copy(alpha = 0.55f * flicker), Color.Transparent),
                    center = center,
                    radius = r * 2.6f,
                ),
                radius = r * 2.6f,
                center = center,
            )
        }
        // Little green stem
        drawLine(
            color = Color(0xFF3E6B2C),
            start = Offset(center.x, center.y - r * 0.72f),
            end = Offset(center.x + r * 0.14f, center.y - r * 1.12f),
            strokeWidth = (r * 0.22f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round,
        )
        // Ribbed pumpkin body
        drawOval(
            color = Color(0xFFE65100),
            topLeft = Offset(center.x - r * 1.05f, center.y - r * 0.80f),
            size = Size(r * 2.10f, r * 1.60f),
        )
        drawOval(
            color = Color(0xFFFF7A1A),
            topLeft = Offset(center.x - r * 0.65f, center.y - r * 0.80f),
            size = Size(r * 1.30f, r * 1.60f),
        )
        // Carved glowing eyes & smile
        val faceColor = if (isNight) Color(0xFFFFE57F).copy(alpha = flicker) else Color(0xFF3E1C00)
        drawCircle(faceColor, radius = r * 0.15f, center = Offset(center.x - r * 0.30f, center.y - r * 0.14f))
        drawCircle(faceColor, radius = r * 0.15f, center = Offset(center.x + r * 0.30f, center.y - r * 0.14f))
        val smile = Path().apply {
            moveTo(center.x - r * 0.42f, center.y + r * 0.20f)
            quadraticTo(center.x, center.y + r * 0.48f, center.x + r * 0.42f, center.y + r * 0.20f)
        }
        drawPath(
            path = smile,
            color = faceColor,
            style = Stroke(width = (r * 0.16f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawHalloweenBats(w: Float, h: Float, drift: Float) {
    val span = w * 1.35f
    val bats = listOf(
        Triple(0.62f, 0.18f, 8.5f),
        Triple(0.69f, 0.23f, 6.8f),
        Triple(0.75f, 0.15f, 6.0f),
    )
    bats.forEachIndexed { idx, (bx, by, wing) ->
        val x = w - (((w * (1f - bx) + drift * span) % span) - w * 0.15f)
        val flap = sin(drift * 22.0 * PI + idx * 1.7).toFloat() * wing * 0.35f
        val y = h * by + sin(drift * 6.0 * PI + idx * 2.1).toFloat() * 5f
        val bat = Path().apply {
            moveTo(x - wing, y + flap)
            quadraticTo(x - wing * 0.45f, y - wing * 0.45f, x, y + 1f)
            quadraticTo(x + wing * 0.45f, y - wing * 0.45f, x + wing, y + flap)
        }
        drawPath(bat, color = Color(0xCC0D1324), style = Stroke(width = 2.0f, cap = StrokeCap.Round))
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
