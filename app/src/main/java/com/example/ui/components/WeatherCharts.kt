package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LocalSnowGlass
import com.example.ui.theme.ManualAmber

data class SnowChartPoint(
    val label: String,
    val accumulationCm: Double,
)

@Composable
fun HistoricalSnowfallChart(
    points: List<SnowChartPoint>,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    val maxVal = (points.maxOfOrNull { it.accumulationCm } ?: 10.0).coerceAtLeast(1.0)
    val gridColor = glass.glassBorder.copy(alpha = 0.25f)
    val accentTop = IceCyan
    val accentBottom = GlacierBlue.copy(alpha = 0.35f)
    val lineColor = ManualAmber

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(top = 8.dp, bottom = 4.dp),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val chartW = size.width
                val chartH = size.height
                val topPad = 14.dp.toPx()
                val usableH = (chartH - topPad).coerceAtLeast(1f)

                // Horizontal reference grid lines
                for (i in 0..3) {
                    val y = topPad + usableH * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(chartW, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                if (points.isEmpty()) return@Canvas
                val slotW = chartW / points.size
                val barW = (slotW * 0.52f).coerceAtMost(32.dp.toPx())
                val trendPath = Path()

                points.forEachIndexed { idx, pt ->
                    val frac = (pt.accumulationCm / maxVal).toFloat().coerceIn(0f, 1f)
                    val barH = (usableH * frac).coerceAtLeast(if (pt.accumulationCm > 0) 4.dp.toPx() else 0f)
                    val centerX = slotW * idx + slotW / 2f
                    val topY = chartH - barH

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(accentTop, accentBottom),
                            startY = topY,
                            endY = chartH,
                        ),
                        topLeft = Offset(centerX - barW / 2f, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )

                    if (idx == 0) {
                        trendPath.moveTo(centerX, topY)
                    } else {
                        trendPath.lineTo(centerX, topY)
                    }
                }

                if (points.size >= 2) {
                    drawPath(
                        path = trendPath,
                        color = lineColor.copy(alpha = 0.85f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                points.forEachIndexed { idx, pt ->
                    val frac = (pt.accumulationCm / maxVal).toFloat().coerceIn(0f, 1f)
                    val barH = (usableH * frac).coerceAtLeast(if (pt.accumulationCm > 0) 4.dp.toPx() else 0f)
                    val centerX = slotW * idx + slotW / 2f
                    val topY = chartH - barH
                    drawCircle(
                        color = Color.White,
                        radius = 3.5.dp.toPx(),
                        center = Offset(centerX, topY),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${"%.1f".format(pt.accumulationCm)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceCyan,
                        maxLines = 1,
                    )
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.onGlassSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun TemperatureRangeBar(
    minTemp: Double,
    maxTemp: Double,
    weekMin: Double,
    weekMax: Double,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    val span = (weekMax - weekMin).coerceAtLeast(1.0)
    val startFrac = ((minTemp - weekMin) / span).toFloat().coerceIn(0f, 1f)
    val endFrac = ((maxTemp - weekMin) / span).toFloat().coerceIn(startFrac, 1f)

    Canvas(
        modifier = modifier
            .height(6.dp)
            .fillMaxWidth(),
    ) {
        val trackRadius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = glass.glassBorder.copy(alpha = 0.25f),
            size = size,
            cornerRadius = trackRadius,
        )
        val startX = size.width * startFrac
        val barW = (size.width * (endFrac - startFrac)).coerceAtLeast(6.dp.toPx())
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFFFBBF24)),
                startX = 0f,
                endX = size.width,
            ),
            topLeft = Offset(startX, 0f),
            size = Size(barW.coerceAtMost(size.width - startX), size.height),
            cornerRadius = trackRadius,
        )
    }
}
