package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.WeatherConditionType
import com.example.ui.theme.LocalSnowGlass
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class ParticleSpec(
    val xFraction: Float,
    val yOffset: Float,
    val speedFactor: Float,
    val radiusDp: Float,
    val alpha: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
)

@Composable
fun DynamicWeatherBackground(
    condition: WeatherConditionType,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalSnowGlass.current
    val bgRes = remember(condition) {
        when (condition) {
            WeatherConditionType.CLEAR, WeatherConditionType.NOT_SNOWING -> R.drawable.img_winter_clear_bg
            WeatherConditionType.CLOUDY, WeatherConditionType.RAINING -> R.drawable.img_winter_storm_bg
            WeatherConditionType.SNOWING, WeatherConditionType.HEAVY_SNOW -> R.drawable.img_winter_snow_bg
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Crossfade(
            targetState = bgRes,
            animationSpec = tween(durationMillis = 800),
            label = "weather_bg_crossfade",
        ) { drawableRes ->
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(drawableRes)
            } else {
                null
            }
            AsyncImage(
                model = drawableRes,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Readability gradient overlay matching Dark or Light frosted theme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to glass.scrimTop,
                            0.45f to if (glass.isDark) Color(0x5A061322) else Color(0x2AFFFFFF),
                            1.0f to glass.scrimBottom,
                        )
                    )
                )
        )

        // Real-time atmospheric particle layer
        PrecipitationOverlay(condition = condition)

        content()
    }
}

@Composable
private fun PrecipitationOverlay(condition: WeatherConditionType) {
    val count = when (condition) {
        WeatherConditionType.HEAVY_SNOW -> 125
        WeatherConditionType.SNOWING -> 68
        WeatherConditionType.RAINING -> 82
        WeatherConditionType.CLOUDY -> 22
        WeatherConditionType.CLEAR, WeatherConditionType.NOT_SNOWING -> 16
    }

    val particles = remember(count, condition) {
        val rng = Random(condition.ordinal * 997 + count)
        List(count) {
            val isHeavy = condition == WeatherConditionType.HEAVY_SNOW
            val isRain = condition == WeatherConditionType.RAINING
            ParticleSpec(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speedFactor = when {
                    isRain -> 0.42f + rng.nextFloat() * 0.45f
                    isHeavy -> 0.085f + rng.nextFloat() * 0.14f
                    condition == WeatherConditionType.SNOWING -> 0.045f + rng.nextFloat() * 0.08f
                    else -> 0.015f + rng.nextFloat() * 0.025f
                },
                radiusDp = when {
                    isRain -> 1.1f + rng.nextFloat() * 0.7f
                    isHeavy -> 1.8f + rng.nextFloat() * 3.2f
                    condition == WeatherConditionType.SNOWING -> 1.4f + rng.nextFloat() * 2.5f
                    else -> 1.0f + rng.nextFloat() * 1.4f
                },
                alpha = when {
                    isRain -> 0.25f + rng.nextFloat() * 0.35f
                    condition == WeatherConditionType.HEAVY_SNOW -> 0.45f + rng.nextFloat() * 0.50f
                    condition == WeatherConditionType.SNOWING -> 0.35f + rng.nextFloat() * 0.50f
                    condition == WeatherConditionType.CLOUDY -> 0.08f + rng.nextFloat() * 0.10f
                    else -> 0.12f + rng.nextFloat() * 0.18f
                },
                swayAmp = if (isRain) 0f else 8f + rng.nextFloat() * 22f,
                swayFreq = 0.5f + rng.nextFloat() * 1.1f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
            )
        }
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    val isInspection = LocalInspectionMode.current

    LaunchedEffect(condition, isInspection) {
        if (isInspection) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                elapsedSeconds = (frameNanos - start) / 1_000_000L
            }
        }
    }

    val isRain = condition == WeatherConditionType.RAINING
    val isSnow = condition == WeatherConditionType.SNOWING || condition == WeatherConditionType.HEAVY_SNOW

    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = elapsedSeconds / 1000f
        val w = size.width
        val h = size.height
        val densityPx = density

        for (p in particles) {
            val yProgress = (p.yOffset + t * p.speedFactor) % 1.0f
            val y = yProgress * h
            val drift = if (isRain) {
                (t * 28f * densityPx) % w
            } else {
                sin(t * p.swayFreq + p.phase) * p.swayAmp * densityPx
            }
            val x = ((p.xFraction * w + drift) % w + w) % w

            if (isRain) {
                val streakLen = (14f + p.speedFactor * 22f) * densityPx
                drawLine(
                    color = Color(0xFFBFE6FF).copy(alpha = p.alpha),
                    start = Offset(x, y),
                    end = Offset(x - streakLen * 0.18f, y + streakLen),
                    strokeWidth = p.radiusDp * densityPx,
                    cap = StrokeCap.Round,
                )
            } else {
                val baseColor = if (isSnow) Color.White else Color(0xFFE0F2FE)
                drawCircle(
                    color = baseColor.copy(alpha = p.alpha),
                    radius = p.radiusDp * densityPx,
                    center = Offset(x, y),
                )
                if (isSnow && p.radiusDp > 2.8f) {
                    drawCircle(
                        color = Color(0xFFBAE6FD).copy(alpha = p.alpha * 0.25f),
                        radius = p.radiusDp * 2.1f * densityPx,
                        center = Offset(x, y),
                    )
                }
            }
        }
    }
}
