package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.data.model.SnowIntensity
import com.example.ui.theme.BlizzardViolet
import com.example.ui.theme.ForecastSlate
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LocalSnowGlass
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberDark

@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalSnowGlass.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (strong) glass.glassFillStrong else glass.glassFill,
        border = BorderStroke(1.dp, borderColor ?: glass.glassBorder),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun DataSourceBadge(
    isManual: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (isManual) ManualAmber else LiveEmerald
    val label = if (isManual) "MANUAL OBSERVATION" else "LIVE WEATHER API"
    val icon = if (isManual) Icons.Rounded.EditNote else Icons.Rounded.CloudDone

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (LocalSnowGlass.current.isDark) accent else {
                    if (isManual) ManualAmberDark else Color(0xFF047857)
                },
            )
        }
    }
}

@Composable
fun DataTypeChip(
    isForecast: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (isForecast) ForecastSlate else IceCyan
    val icon = if (isForecast) Icons.Rounded.Schedule else Icons.Rounded.Sensors
    val label = if (isForecast) "FORECAST" else "OBSERVED"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

@Composable
fun IntensityBadge(
    intensity: SnowIntensity,
    modifier: Modifier = Modifier,
) {
    val color = when (intensity) {
        SnowIntensity.NONE -> ForecastSlate
        SnowIntensity.LIGHT -> IceCyan
        SnowIntensity.MODERATE -> GlacierBlue
        SnowIntensity.HEAVY -> ManualAmber
        SnowIntensity.BLIZZARD -> BlizzardViolet
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
    ) {
        Text(
            text = intensity.displayName.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
