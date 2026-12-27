package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.MapStationReading
import com.example.data.model.WeatherConditionType
import com.example.ui.UiState
import com.example.ui.components.DataTypeChip
import com.example.ui.components.FrostedGlassCard
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LocalSnowGlass
import com.example.ui.theme.ManualAmber
import kotlin.math.roundToInt

enum class WeatherMapLayer(val label: String) {
    TEMPERATURE("Temp"),
    PRECIPITATION("Precip"),
    SNOWFALL("Snow"),
}

@Composable
fun WeatherMapScreen(
    selectedLocation: String,
    stationsState: UiState<List<MapStationReading>>,
    onLoadStations: () -> Unit,
    onSetActiveLocation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    var activeLayer by remember { mutableStateOf(WeatherMapLayer.TEMPERATURE) }
    var selectedStation by remember { mutableStateOf<MapStationReading?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        if (stationsState is UiState.Loading) {
            onLoadStations()
        }
    }

    val stations = (stationsState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(stations) {
        if (selectedStation == null && stations.isNotEmpty()) {
            selectedStation = stations.firstOrNull {
                selectedLocation.contains(it.displayName, ignoreCase = true)
            } ?: stations.first()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 920.dp)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "WEATHER MAP",
                    style = MaterialTheme.typography.labelMedium,
                    color = IceCyan,
                )
                Text(
                    text = "Regional Station Radar",
                    style = MaterialTheme.typography.headlineLarge,
                    color = glass.onGlassPrimary,
                )
            }
            Row {
                IconButton(
                    onClick = { zoom = 1f; panX = 0f; panY = 0f },
                    modifier = Modifier.testTag("reset_map_view_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Recenter map",
                        tint = glass.onGlassPrimary,
                    )
                }
                IconButton(
                    onClick = onLoadStations,
                    modifier = Modifier.testTag("refresh_map_stations_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh stations",
                        tint = glass.onGlassPrimary,
                    )
                }
            }
        }

        // Layer Switcher Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeatherMapLayer.entries.forEach { layer ->
                FilterChip(
                    selected = activeLayer == layer,
                    onClick = { activeLayer = layer },
                    label = { Text(layer.label) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (layer) {
                                WeatherMapLayer.TEMPERATURE -> Icons.Rounded.Thermostat
                                WeatherMapLayer.PRECIPITATION -> Icons.Rounded.WaterDrop
                                WeatherMapLayer.SNOWFALL -> Icons.Rounded.AcUnit
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("map_layer_${layer.name.lowercase()}"),
                )
            }
        }

        // Interactive Topographic Radar Surface
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF122C4A), Color(0xFF071324))
                    )
                )
                .border(1.dp, glass.glassBorder, RoundedCornerShape(26.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.85f, 3.0f)
                        panX = (panX + pan.x).coerceIn(-360f, 360f)
                        panY = (panY + pan.y).coerceIn(-360f, 360f)
                    }
                },
        ) {
            val mapW = constraints.maxWidth.toFloat()
            val mapH = constraints.maxHeight.toFloat()

            // Geographic bounds derived strictly from returned live stations
            val minLat = (stations.minOfOrNull { it.lat } ?: 33.9) - 0.14
            val maxLat = (stations.maxOfOrNull { it.lat } ?: 34.65) + 0.14
            val minLon = (stations.minOfOrNull { it.lon } ?: 74.1) - 0.18
            val maxLon = (stations.maxOfOrNull { it.lon } ?: 74.95) + 0.18

            fun project(lat: Double, lon: Double): Offset {
                val nx = ((lon - minLon) / (maxLon - minLon).coerceAtLeast(0.01)).toFloat()
                val ny = (1.0 - (lat - minLat) / (maxLat - minLat).coerceAtLeast(0.01)).toFloat()
                val cx = mapW / 2f
                val cy = mapH / 2f
                return Offset(
                    x = cx + (nx * mapW - cx) * zoom + panX,
                    y = cy + (ny * mapH - cy) * zoom + panY,
                )
            }

            // Grid + Terrain Contours + Wular/Jhelum water accent + Live Radar Halos
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridStroke = Color(0xFF7DD3FC).copy(alpha = 0.12f)
                val step = size.width / 6f
                for (i in 0..6) {
                    val x = i * step
                    drawLine(gridStroke, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                }
                val hStep = size.height / 6f
                for (i in 0..6) {
                    val y = i * hStep
                    drawLine(gridStroke, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                // Stylized topographic elevation rings
                val ridgeCenter = project(34.35, 74.45)
                for (r in 1..4) {
                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.08f),
                        radius = r * 72.dp.toPx() * zoom,
                        center = ridgeCenter,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                // Soft valley river path accent (Jhelum / Wular reference curve)
                val riverPath = Path().apply {
                    val p1 = project(34.08, 74.80)
                    val p2 = project(34.22, 74.60)
                    val p3 = project(34.36, 74.56)
                    val p4 = project(34.29, 74.47)
                    val p5 = project(34.21, 74.34)
                    moveTo(p1.x, p1.y)
                    cubicTo(p2.x, p2.y, p3.x, p3.y, p4.x, p4.y)
                    lineTo(p5.x, p5.y)
                }
                drawPath(
                    path = riverPath,
                    color = Color(0xFF38BDF8).copy(alpha = 0.25f),
                    style = Stroke(width = 3.dp.toPx() * zoom),
                )

                // Station heat/radar halos driven by real live data
                stations.forEach { st ->
                    val pos = project(st.lat, st.lon)
                    val haloColor = when (activeLayer) {
                        WeatherMapLayer.TEMPERATURE -> if (st.tempC <= 0.0) IceCyan else ManualAmber
                        WeatherMapLayer.PRECIPITATION -> if (st.precipMm > 0.0) GlacierBlue else Color(0xFF64748B)
                        WeatherMapLayer.SNOWFALL -> if (st.forecastSnowCm > 0.0 || st.conditionType in setOf(
                                WeatherConditionType.SNOWING,
                                WeatherConditionType.HEAVY_SNOW,
                            )
                        ) Color.White else Color(0xFF475569)
                    }
                    val radiusDp = when (activeLayer) {
                        WeatherMapLayer.PRECIPITATION -> (24f + (st.precipMm * 8f).toFloat()).coerceAtMost(70f)
                        WeatherMapLayer.SNOWFALL -> (24f + (st.forecastSnowCm * 4f).toFloat()).coerceAtMost(70f)
                        WeatherMapLayer.TEMPERATURE -> 44f
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(haloColor.copy(alpha = 0.42f), Color.Transparent),
                            center = pos,
                            radius = radiusDp.dp.toPx() * zoom,
                        ),
                        radius = radiusDp.dp.toPx() * zoom,
                        center = pos,
                    )
                }
            }

            // Loading / Error Overlays inside map viewport
            when (stationsState) {
                is UiState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = IceCyan)
                        Text(
                            text = "Loading live station telemetry...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                    }
                }

                is UiState.Error -> {
                    FrostedGlassCard(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        borderColor = AlertCoral.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = stationsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertCoral,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = onLoadStations) {
                            Text("Retry Stations")
                        }
                    }
                }

                is UiState.Success -> {
                    stations.forEach { st ->
                        val pos = project(st.lat, st.lon)
                        val isSelected = selectedStation?.id == st.id
                        val badgeLabel = when (activeLayer) {
                            WeatherMapLayer.TEMPERATURE -> "${"%.0f".format(st.tempC)}°"
                            WeatherMapLayer.PRECIPITATION -> "${"%.1f".format(st.precipMm)}mm"
                            WeatherMapLayer.SNOWFALL -> "${"%.1f".format(st.forecastSnowCm)}cm"
                        }
                        Surface(
                            onClick = { selectedStation = st },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) IceCyan else Color(0xDD0B192C),
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else IceCyan.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (pos.x - 42.dp.toPx()).roundToInt(),
                                        (pos.y - 24.dp.toPx()).roundToInt(),
                                    )
                                }
                                .testTag("station_pin_${st.displayName.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color(0xFF06101F) else IceCyan),
                                )
                                Text(
                                    text = "${st.displayName} $badgeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color(0xFF06101F) else Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // Pinch / Pan hint pill
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xAA06101F),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                Text(
                    text = "Pinch to zoom • Drag to pan",
                    style = MaterialTheme.typography.labelSmall,
                    color = IceCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // Selected Station Details Card
        selectedStation?.let { st ->
            FrostedGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_station_card"),
                strong = true,
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = IceCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = st.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.onGlassPrimary,
                            )
                            DataTypeChip(isForecast = false)
                        }
                        Text(
                            text = "${"%.3f".format(st.lat)}°N, ${"%.3f".format(st.lon)}°E • ${st.conditionText}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.onGlassSecondary,
                        )
                    }
                    Text(
                        text = "${"%.1f".format(st.tempC)}°C",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IceCyan,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Precip ${"%.1f".format(st.precipMm)}mm • Snow ${"%.1f".format(st.forecastSnowCm)}cm (${st.chanceOfSnow}%) • Wind ${"%.0f".format(st.windKph)} km/h",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.onGlassSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSetActiveLocation(st.query) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Track")
                    }
                }
            }
        }
    }
}
