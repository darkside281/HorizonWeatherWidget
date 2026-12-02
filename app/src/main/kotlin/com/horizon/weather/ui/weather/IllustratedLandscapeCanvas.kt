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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.horizon.weather.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun IllustratedLandscapeCanvas(
    condition: WeatherCondition,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "weatherScene")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 38000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cloudDrift",
    )
    val particlePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particles",
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "twinkle",
    )
    val stormClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stormClock",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Multi-stop atmospheric sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to palette.skyTop,
                0.55f to palette.skyMid,
                0.86f to palette.skyHorizon,
                1.0f to palette.lowerBackdropTop,
            ),
            size = size,
        )

        // 2. Celestial body / stars / lightning glow
        when (condition) {
            WeatherCondition.SUNNY -> {
                val sunCenter = Offset(w * 0.78f, h * 0.24f)
                drawSunWithHalo(sunCenter, w * 0.085f, palette.celestialGlow)
            }
            WeatherCondition.GOLDEN_HOUR -> {
                val sunCenter = Offset(w * 0.72f, h * 0.62f)
                drawSunWithHalo(sunCenter, w * 0.13f, palette.celestialGlow)
            }
            WeatherCondition.CLEAR_NIGHT -> {
                drawStarfield(w, h * 0.62f, twinkle)
                drawCrescentMoon(Offset(w * 0.78f, h * 0.22f), w * 0.065f, palette.skyTop)
            }
            WeatherCondition.THUNDERSTORM -> {
                drawRandomLightning(w, h, stormClock, palette.celestialGlow)
            }
            else -> Unit
        }

        // 3. Soft drifting painterly clouds
        if (condition != WeatherCondition.CLEAR_NIGHT) {
            val cloudAlpha = when (condition) {
                WeatherCondition.SUNNY -> 0.28f
                WeatherCondition.GOLDEN_HOUR -> 0.34f
                WeatherCondition.MOSTLY_CLOUDY -> 0.52f
                WeatherCondition.THUNDERSTORM -> 0.42f
                else -> 0.46f
            }
            val cloudColor = when (condition) {
                WeatherCondition.GOLDEN_HOUR -> Color(0xFFFFD8B0)
                WeatherCondition.THUNDERSTORM -> Color(0xFF425478)
                WeatherCondition.RAINY -> Color(0xFFC5D7E8)
                else -> Color.White
            }
            val cloudSpan = w * 1.6f
            val cloudOffset = w * 0.30f
            drawCloudCluster(
                centerX = ((w * 0.25f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                centerY = h * 0.20f,
                scale = w * 0.24f,
                color = cloudColor.copy(alpha = cloudAlpha),
            )
            drawCloudCluster(
                centerX = ((w * 0.95f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                centerY = h * 0.34f,
                scale = w * 0.30f,
                color = cloudColor.copy(alpha = cloudAlpha * 0.88f),
            )
            if (condition == WeatherCondition.MOSTLY_CLOUDY || condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.RAINY) {
                drawCloudCluster(
                    centerX = ((w * 0.58f + drift * cloudSpan) % cloudSpan) - cloudOffset,
                    centerY = h * 0.14f,
                    scale = w * 0.20f,
                    color = cloudColor.copy(alpha = cloudAlpha * 0.72f),
                )
            }
        }

        // 4. Distant mountain range (Layer 1)
        val mountainPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.69f)
            quadraticTo(w * 0.16f, h * 0.56f, w * 0.32f, h * 0.65f)
            quadraticTo(w * 0.52f, h * 0.52f, w * 0.72f, h * 0.63f)
            quadraticTo(w * 0.88f, h * 0.55f, w, h * 0.62f)
            lineTo(w, h)
            close()
        }
        drawPath(mountainPath, color = palette.farMountain)

        // Snow caps on distant peaks when Snowy
        if (condition == WeatherCondition.SNOWY) {
            val snowCap = Path().apply {
                moveTo(w * 0.43f, h * 0.60f)
                quadraticTo(w * 0.52f, h * 0.52f, w * 0.61f, h * 0.59f)
                lineTo(w * 0.55f, h * 0.58f)
                lineTo(w * 0.51f, h * 0.60f)
                lineTo(w * 0.47f, h * 0.58f)
                close()
            }
            drawPath(snowCap, color = Color.White.copy(alpha = 0.82f))
        }

        // 5. Midground rolling hills (Layer 2)
        val midHillPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.74f)
            cubicTo(w * 0.25f, h * 0.66f, w * 0.42f, h * 0.78f, w * 0.68f, h * 0.69f)
            cubicTo(w * 0.82f, h * 0.64f, w * 0.92f, h * 0.69f, w, h * 0.72f)
            lineTo(w, h)
            close()
        }
        drawPath(midHillPath, color = palette.midHill)

        // 6. Stylized ridge cabin / lighthouse on the right hill (charming focal point, no person)
        val isSnowy = condition == WeatherCondition.SNOWY
        drawRidgeCabin(
            baseX = w * 0.78f,
            baseY = h * 0.695f,
            scale = w * 0.055f,
            silhouetteColor = palette.treeSilhouette,
            windowGlow = palette.windowGlow,
            litWindow = condition == WeatherCondition.CLEAR_NIGHT ||
                condition == WeatherCondition.GOLDEN_HOUR ||
                condition == WeatherCondition.THUNDERSTORM ||
                condition == WeatherCondition.RAINY ||
                condition == WeatherCondition.SNOWY ||
                condition == WeatherCondition.FOGGY,
            snowy = isSnowy,
        )

        // 7. Near sweeping hill (Layer 3)
        val nearHillPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.79f)
            cubicTo(w * 0.22f, h * 0.73f, w * 0.48f, h * 0.84f, w * 0.74f, h * 0.77f)
            cubicTo(w * 0.88f, h * 0.74f, w * 0.95f, h * 0.78f, w, h * 0.80f)
            lineTo(w, h)
            close()
        }
        drawPath(nearHillPath, color = palette.nearHill)

        // 8. Stylized pine/cypress trees along the ridge
        drawPineTree(w * 0.67f, h * 0.785f, w * 0.032f, h * 0.085f, palette.treeSilhouette, isSnowy)
        drawPineTree(w * 0.715f, h * 0.78f, w * 0.024f, h * 0.065f, palette.treeSilhouette, isSnowy)
        drawPineTree(w * 0.855f, h * 0.768f, w * 0.034f, h * 0.09f, palette.treeSilhouette, isSnowy)
        drawPineTree(w * 0.90f, h * 0.778f, w * 0.025f, h * 0.068f, palette.treeSilhouette, isSnowy)
        drawPineTree(w * 0.11f, h * 0.785f, w * 0.028f, h * 0.072f, palette.treeSilhouette.copy(alpha = 0.75f), isSnowy)

        // 9. Foreground meadow blending smoothly into lower backdrop (Layer 4)
        val fgPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.85f)
            cubicTo(w * 0.30f, h * 0.81f, w * 0.65f, h * 0.90f, w, h * 0.83f)
            lineTo(w, h)
            close()
        }
        drawPath(
            path = fgPath,
            brush = Brush.verticalGradient(
                0.0f to palette.foregroundHill,
                0.75f to palette.lowerBackdropTop,
                1.0f to palette.lowerBackdropTop,
                startY = h * 0.81f,
                endY = h,
            ),
        )

        // 10. Dynamic precipitation & fog overlay
        when (condition) {
            WeatherCondition.RAINY, WeatherCondition.THUNDERSTORM -> {
                drawRainStreaks(w, h * 0.88f, particlePhase, heavy = condition == WeatherCondition.THUNDERSTORM)
            }
            WeatherCondition.SNOWY -> {
                drawSnowflakes(w, h * 0.88f, particlePhase)
            }
            WeatherCondition.FOGGY -> {
                drawFogLayers(w, h, drift)
            }
            else -> Unit
        }
    }
}

private fun DrawScope.drawSunWithHalo(center: Offset, radius: Float, glowColor: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = 0.55f), Color.Transparent),
            center = center,
            radius = radius * 3.4f,
        ),
        radius = radius * 3.4f,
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

private fun DrawScope.drawCrescentMoon(center: Offset, radius: Float, skyColor: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66DCEBFF), Color.Transparent),
            center = center,
            radius = radius * 3.0f,
        ),
        radius = radius * 3.0f,
        center = center,
    )
    drawCircle(color = Color(0xFFF6F9FF), radius = radius, center = center)
    drawCircle(
        color = skyColor,
        radius = radius * 0.86f,
        center = Offset(center.x + radius * 0.38f, center.y - radius * 0.22f),
    )
}

private fun DrawScope.drawStarfield(width: Float, maxHeight: Float, twinkle: Float) {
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
            color = Color.White.copy(alpha = pulse.coerceIn(0.2f, 1f)),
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
        // Left puff
        cubicTo(
            left - scale * 0.04f, bottom,
            left - scale * 0.04f, centerY - scale * 0.10f,
            left + scale * 0.22f, centerY - scale * 0.12f,
        )
        // Center main puff
        cubicTo(
            centerX - scale * 0.28f, centerY - scale * 0.42f,
            centerX + scale * 0.16f, centerY - scale * 0.46f,
            centerX + scale * 0.26f, centerY - scale * 0.14f,
        )
        // Right puff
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
) {
    val tree = Path().apply {
        moveTo(baseX, baseY - height)
        lineTo(baseX - halfWidth * 0.65f, baseY - height * 0.52f)
        lineTo(baseX - halfWidth * 0.32f, baseY - height * 0.52f)
        lineTo(baseX - halfWidth, baseY - height * 0.12f)
        lineTo(baseX + halfWidth, baseY - height * 0.12f)
        lineTo(baseX + halfWidth * 0.32f, baseY - height * 0.52f)
        lineTo(baseX + halfWidth * 0.65f, baseY - height * 0.52f)
        close()
    }
    drawPath(tree, color = color)
    drawRect(
        color = color,
        topLeft = Offset(baseX - halfWidth * 0.14f, baseY - height * 0.14f),
        size = Size(halfWidth * 0.28f, height * 0.18f),
    )

    if (snowy) {
        // Upper snow cap on tree peak
        val topSnow = Path().apply {
            moveTo(baseX, baseY - height)
            lineTo(baseX - halfWidth * 0.52f, baseY - height * 0.62f)
            quadraticTo(baseX, baseY - height * 0.54f, baseX + halfWidth * 0.52f, baseY - height * 0.62f)
            close()
        }
        drawPath(topSnow, color = Color(0xF0FFFFFF))

        // Mid-bough snow patches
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

private fun DrawScope.drawRidgeCabin(
    baseX: Float,
    baseY: Float,
    scale: Float,
    silhouetteColor: Color,
    windowGlow: Color,
    litWindow: Boolean,
    snowy: Boolean = false,
) {
    val bodyWidth = scale * 1.15f
    val bodyHeight = scale * 0.72f
    val left = baseX - bodyWidth / 2f
    val top = baseY - bodyHeight

    // Cabin roof
    val roof = Path().apply {
        moveTo(left - scale * 0.18f, top + scale * 0.04f)
        lineTo(baseX, top - scale * 0.55f)
        lineTo(left + bodyWidth + scale * 0.18f, top + scale * 0.04f)
        close()
    }
    drawPath(roof, color = silhouetteColor)

    // Cabin walls
    drawRect(
        color = silhouetteColor,
        topLeft = Offset(left, top),
        size = Size(bodyWidth, bodyHeight),
    )

    // Chimney
    drawRect(
        color = silhouetteColor,
        topLeft = Offset(baseX + bodyWidth * 0.18f, top - scale * 0.45f),
        size = Size(scale * 0.18f, scale * 0.38f),
    )

    // Snow blanket on cabin roof & chimney when Snowy
    if (snowy) {
        val roofSnow = Path().apply {
            moveTo(left - scale * 0.22f, top + scale * 0.05f)
            lineTo(baseX, top - scale * 0.60f)
            lineTo(left + bodyWidth + scale * 0.22f, top + scale * 0.05f)
            lineTo(left + bodyWidth + scale * 0.12f, top + scale * 0.12f)
            lineTo(baseX, top - scale * 0.42f)
            lineTo(left - scale * 0.12f, top + scale * 0.12f)
            close()
        }
        drawPath(roofSnow, color = Color(0xF5FFFFFF))

        // Tiny snow cap on chimney
        drawRoundRect(
            color = Color(0xF5FFFFFF),
            topLeft = Offset(baseX + bodyWidth * 0.15f, top - scale * 0.50f),
            size = Size(scale * 0.24f, scale * 0.09f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }

    // Warm window
    if (litWindow) {
        val winCenter = Offset(baseX, top + bodyHeight * 0.45f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(windowGlow.copy(alpha = 0.55f), Color.Transparent),
                center = winCenter,
                radius = scale * 0.9f,
            ),
            radius = scale * 0.9f,
            center = winCenter,
        )
        drawRoundRect(
            color = windowGlow,
            topLeft = Offset(baseX - scale * 0.16f, top + bodyHeight * 0.28f),
            size = Size(scale * 0.32f, scale * 0.32f),
            cornerRadius = CornerRadius(3f, 3f),
        )
    }
}

private fun DrawScope.drawRandomLightning(
    width: Float,
    height: Float,
    stormClock: Float,
    glowColor: Color,
) {
    // 4 randomized strike windows across the 9.6s cycle at different sky locations
    data class StrikeEvent(val start: Float, val xFrac: Float, val yFrac: Float, val seed: Float)
    val strikes = listOf(
        StrikeEvent(0.08f, 0.22f, 0.26f, 1.3f),
        StrikeEvent(0.36f, 0.76f, 0.22f, 2.7f),
        StrikeEvent(0.61f, 0.52f, 0.30f, 4.1f),
        StrikeEvent(0.84f, 0.86f, 0.28f, 5.9f),
    )

    for (strike in strikes) {
        val dt = stormClock - strike.start
        // Realistic quick double-flicker burst (~0.065 of cycle = ~620ms total)
        val intensity = when {
            dt in 0.000f..0.016f -> (1f - dt / 0.016f)
            dt in 0.022f..0.044f -> (1f - (dt - 0.022f) / 0.022f) * 0.85f
            else -> 0f
        }
        if (intensity > 0.02f) {
            val origin = Offset(width * strike.xFrac, height * strike.yFrac)
            // Sheet lightning atmospheric glow at the randomized sky position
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

            // Jagged bolt descending toward the distant mountains
            val bolt = Path().apply {
                var cx = origin.x
                var cy = origin.y
                moveTo(cx, cy)
                val segments = 5
                val stepY = (height * 0.34f) / segments
                for (s in 1..segments) {
                    val jitter = sin((strike.seed * 17.3 + s * 3.1).toDouble()).toFloat() * (width * 0.035f)
                    cx += jitter
                    cy += stepY
                    lineTo(cx, cy)
                }
            }
            // Soft cyan outer glow
            drawPath(
                path = bolt,
                color = glowColor.copy(alpha = (intensity * 0.55f).coerceIn(0f, 0.7f)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 7.5f, cap = StrokeCap.Round),
            )
            // Bright core bolt
            drawPath(
                path = bolt,
                color = Color.White.copy(alpha = (intensity * 0.92f).coerceIn(0f, 0.95f)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.6f, cap = StrokeCap.Round),
            )
        }
    }
}

private fun DrawScope.drawFogLayers(width: Float, height: Float, drift: Float) {
    // Soft ambient valley haze gradient
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.48f to Color(0x28E6F0F7),
            0.76f to Color(0x4DEAF2F8),
            1.0f to Color(0x18E6F0F7),
        ),
        size = Size(width, height),
    )

    // 3 seamlessly looping horizontal fog mist banks drifting across hills & cabin
    val fogSpan = width * 1.8f
    val fogOffset = width * 0.4f

    fun drawMistBank(centerX: Float, centerY: Float, bankW: Float, bankH: Float, alpha: Float) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF2F7FB).copy(alpha = alpha),
                    Color(0xFFE3EEF5).copy(alpha = alpha * 0.45f),
                    Color.Transparent,
                ),
                center = Offset(centerX, centerY),
                radius = bankW * 0.55f,
            ),
            topLeft = Offset(centerX - bankW / 2f, centerY - bankH / 2f),
            size = Size(bankW, bankH),
        )
    }

    // Layer 1: Upper mountain mist (drifting right)
    val x1 = ((width * 0.20f + drift * fogSpan) % fogSpan) - fogOffset
    drawMistBank(x1, height * 0.58f, width * 1.15f, height * 0.22f, 0.38f)

    // Layer 2: Mid ridge mist drifting smoothly across the cabin (opposite direction)
    val x2 = ((width * 1.10f + (1f - drift) * fogSpan) % fogSpan) - fogOffset
    drawMistBank(x2, height * 0.70f, width * 1.30f, height * 0.24f, 0.44f)

    // Layer 3: Low valley mist drifting right at 2x speed
    val x3 = ((width * 0.65f + (drift * 2f % 1f) * fogSpan) % fogSpan) - fogOffset
    drawMistBank(x3, height * 0.81f, width * 1.25f, height * 0.20f, 0.34f)
}

private fun DrawScope.drawRainStreaks(width: Float, maxHeight: Float, phase: Float, heavy: Boolean) {
    val count = if (heavy) 54 else 36
    val verticalSpan = maxHeight + 60f

    fun hash01(seed: Float): Float {
        val v = sin(seed.toDouble()) * 43758.5453123
        return (v - kotlin.math.floor(v)).toFloat()
    }

    for (i in 0 until count) {
        val r1 = hash01(i * 12.9898f + 1.23f)
        val r2 = hash01(i * 78.233f + 4.56f)
        val r3 = hash01(i * 39.425f + 7.89f)

        // 3 organic depth layers with exact integer speed multipliers for seamless looping
        val layer = i % 3
        val speedMult = (layer + 1).toFloat() // 1x, 2x, 3x
        val progress = (r2 + phase * speedMult) % 1f
        val y = progress * verticalSpan - 30f

        // Slight horizontal wind drift coupled with fall progress
        val windSlant = 7f + layer * 3.5f + r3 * 4f
        val length = (14f + layer * 8f + r3 * 9f) * if (heavy) 1.18f else 1.0f
        val stroke = (1.0f + layer * 0.55f + r3 * 0.35f) * if (heavy) 1.15f else 1.0f
        val baseAlpha = (0.16f + layer * 0.11f + r3 * 0.08f) * if (heavy) 1.25f else 1.0f

        // Soft fade-in at top and fade-out near the foreground hills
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
        return (v - kotlin.math.floor(v)).toFloat()
    }

    for (i in 0 until count) {
        val r1 = hash01(i * 19.317f + 2.11f)
        val r2 = hash01(i * 63.719f + 5.73f)
        val r3 = hash01(i * 41.153f + 9.47f)

        // 3 parallax depth layers with integer multipliers for seamless infinite looping
        val layer = i % 3
        val speedMult = (layer + 1).toFloat() // 1x, 2x, 3x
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

        // Soft outer halo on foreground flakes for dreamy depth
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
