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
            animation = tween(durationMillis = 22000, easing = LinearEasing),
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
                val flashAlpha = if (twinkle > 0.82f) (twinkle - 0.82f) * 2.8f else 0.08f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.celestialGlow.copy(alpha = flashAlpha.coerceIn(0f, 0.55f)),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.68f, h * 0.42f),
                        radius = w * 0.45f,
                    ),
                    radius = w * 0.45f,
                    center = Offset(w * 0.68f, h * 0.42f),
                )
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
            drawCloudCluster(
                centerX = ((w * 0.18f + drift * w * 0.22f) % (w * 1.3f)) - w * 0.15f,
                centerY = h * 0.20f,
                scale = w * 0.24f,
                color = cloudColor.copy(alpha = cloudAlpha),
            )
            drawCloudCluster(
                centerX = ((w * 0.72f + drift * w * 0.16f) % (w * 1.3f)) - w * 0.15f,
                centerY = h * 0.34f,
                scale = w * 0.30f,
                color = cloudColor.copy(alpha = cloudAlpha * 0.88f),
            )
            if (condition == WeatherCondition.MOSTLY_CLOUDY || condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.RAINY) {
                drawCloudCluster(
                    centerX = ((w * 0.45f + drift * w * 0.12f) % (w * 1.3f)) - w * 0.15f,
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
                condition == WeatherCondition.SNOWY,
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
        drawPineTree(w * 0.67f, h * 0.785f, w * 0.032f, h * 0.085f, palette.treeSilhouette)
        drawPineTree(w * 0.715f, h * 0.78f, w * 0.024f, h * 0.065f, palette.treeSilhouette)
        drawPineTree(w * 0.855f, h * 0.768f, w * 0.034f, h * 0.09f, palette.treeSilhouette)
        drawPineTree(w * 0.90f, h * 0.778f, w * 0.025f, h * 0.068f, palette.treeSilhouette)
        drawPineTree(w * 0.11f, h * 0.785f, w * 0.028f, h * 0.072f, palette.treeSilhouette.copy(alpha = 0.75f))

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

        // 10. Dynamic precipitation overlay
        when (condition) {
            WeatherCondition.RAINY, WeatherCondition.THUNDERSTORM -> {
                drawRainStreaks(w, h * 0.88f, particlePhase, heavy = condition == WeatherCondition.THUNDERSTORM)
            }
            WeatherCondition.SNOWY -> {
                drawSnowflakes(w, h * 0.88f, particlePhase)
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

private fun DrawScope.drawPineTree(baseX: Float, baseY: Float, halfWidth: Float, height: Float, color: Color) {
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
}

private fun DrawScope.drawRidgeCabin(
    baseX: Float,
    baseY: Float,
    scale: Float,
    silhouetteColor: Color,
    windowGlow: Color,
    litWindow: Boolean,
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

private fun DrawScope.drawRainStreaks(width: Float, maxHeight: Float, phase: Float, heavy: Boolean) {
    val count = if (heavy) 32 else 20
    val stroke = if (heavy) 2.4f else 1.8f
    val alpha = if (heavy) 0.42f else 0.32f
    for (i in 0 until count) {
        val seedX = ((i * 73) % 100) / 100f
        val seedY = ((i * 41) % 100) / 100f
        val y = ((seedY + phase) % 1f) * maxHeight
        val x = seedX * width
        drawLine(
            color = Color(0xFFD6EEFF).copy(alpha = alpha),
            start = Offset(x, y),
            end = Offset(x - 10f, y + 26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowflakes(width: Float, maxHeight: Float, phase: Float) {
    for (i in 0 until 26) {
        val seedX = ((i * 67) % 100) / 100f
        val seedY = ((i * 37) % 100) / 100f
        val y = ((seedY + phase) % 1f) * maxHeight
        val sway = sin((phase * 2 * PI + i).toDouble()).toFloat() * 14f
        val x = (seedX * width + sway).coerceIn(0f, width)
        val radius = 2.4f + (i % 3) * 1.1f
        drawCircle(
            color = Color.White.copy(alpha = 0.78f),
            radius = radius,
            center = Offset(x, y),
        )
    }
}
