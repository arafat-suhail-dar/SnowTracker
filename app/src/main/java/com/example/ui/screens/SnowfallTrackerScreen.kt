package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.SnowIntensity
import com.example.data.model.SnowRecord
import com.example.data.model.WeatherConditionType
import com.example.data.model.WeatherMode
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeatherStatus
import com.example.ui.UiState
import com.example.ui.components.DataSourceBadge
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.HistoricalSnowfallChart
import com.example.ui.components.IntensityBadge
import com.example.ui.components.SnowChartPoint
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LocalSnowGlass
import com.example.ui.theme.ManualAmber

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SnowfallTrackerScreen(
    selectedLocation: String,
    weatherState: UiState<WeatherSnapshot>,
    adminStatus: WeatherStatus?,
    recordsState: UiState<List<SnowRecord>>,
    onLogRecord: (
        locationName: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        startLabel: String?,
        durationMinutes: Long,
        notes: String?,
    ) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    var showLogSheet by remember { mutableStateOf(false) }

    val isManualMode = adminStatus?.parsedMode == WeatherMode.MANUAL
    val liveSnap = (weatherState as? UiState.Success)?.data
    val records = (recordsState as? UiState.Success)?.data.orEmpty()
    val latestRecord = records.firstOrNull()

    val currentCond = if (isManualMode && adminStatus != null) {
        adminStatus.parsedCondition
    } else {
        liveSnap?.conditionType ?: WeatherConditionType.CLEAR
    }
    val currentIntensity = if (isManualMode && adminStatus != null) {
        adminStatus.parsedIntensity
    } else {
        liveSnap?.snowfallIntensity ?: SnowIntensity.NONE
    }
    val displayedDepthCm = when {
        isManualMode && adminStatus != null -> adminStatus.snowAccumulationCm
        latestRecord != null -> latestRecord.accumulationCm
        else -> 0.0
    }
    val isCurrentlySnowing = currentCond in setOf(
        WeatherConditionType.SNOWING,
        WeatherConditionType.HEAVY_SNOW,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showLogSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .padding(bottom = 84.dp)
                    .testTag("log_snow_record_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Log snow gauge reading")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "SNOWFALL TRACKER",
                            style = MaterialTheme.typography.labelMedium,
                            color = IceCyan,
                        )
                        Text(
                            text = "Ground Depth & Trends",
                            style = MaterialTheme.typography.headlineLarge,
                            color = glass.onGlassPrimary,
                        )
                    }
                    DataSourceBadge(isManual = isManualMode || latestRecord != null)
                }
            }

            // Current Snowfall Hero Card
            item {
                FrostedGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    strong = true,
                    borderColor = if (isCurrentlySnowing) IceCyan.copy(alpha = 0.7f) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCurrentlySnowing) "ACTIVE SNOWFALL" else "NO ACTIVE SNOW",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrentlySnowing) IceCyan else glass.onGlassSecondary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${"%.1f".format(displayedDepthCm)} cm",
                                style = MaterialTheme.typography.displayMedium,
                                color = glass.onGlassPrimary,
                            )
                            Text(
                                text = when {
                                    isManualMode -> "Manual Admin snow gauge"
                                    latestRecord != null -> "Latest local gauge log (${latestRecord.dateKey})"
                                    else -> "Log your first manual gauge reading"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.onGlassSecondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            IntensityBadge(intensity = currentIntensity)
                            Spacer(modifier = Modifier.height(10.dp))
                            Icon(
                                imageVector = Icons.Rounded.Straighten,
                                contentDescription = "Snow gauge depth",
                                tint = IceCyan,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Column {
                            Text(
                                text = "START TIME",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.onGlassSecondary,
                            )
                            Text(
                                text = adminStatus?.snowfallStartTime?.ifBlank { null }
                                    ?: latestRecord?.snowfallStartLabel?.ifBlank { null }
                                    ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.onGlassPrimary,
                            )
                        }
                        Column {
                            Text(
                                text = "DURATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.onGlassSecondary,
                            )
                            val dur = latestRecord?.durationMinutes ?: 0L
                            Text(
                                text = if (dur > 0) "${dur / 60}h ${dur % 60}m" else "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.onGlassPrimary,
                            )
                        }
                        Column {
                            Text(
                                text = "API FORECAST",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.onGlassSecondary,
                            )
                            Text(
                                text = liveSnap?.let { "${"%.1f".format(it.todayForecastSnowCm)} cm" } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = ManualAmber,
                            )
                        }
                    }
                }
            }

            // Weekly / Historical Stats derived from real logged observations
            item {
                val dailyTotals = remember(records) {
                    records.groupBy { it.dateKey }
                        .mapValues { (_, list) -> list.maxOf { it.accumulationCm } }
                }
                val peakCm = records.maxOfOrNull { it.accumulationCm } ?: 0.0
                val totalDurationMin = records.sumOf { it.durationMinutes }
                val activeSnowDays = dailyTotals.count { it.value > 0.0 }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatBox("PEAK DEPTH", "${"%.1f".format(peakCm)} cm", Modifier.weight(1f))
                    StatBox("SNOW DAYS", "$activeSnowDays", Modifier.weight(1f))
                    StatBox("TOTAL TIME", "${totalDurationMin / 60}h ${totalDurationMin % 60}m", Modifier.weight(1f))
                }
            }

            // Historical Snowfall Chart
            item {
                val chartPoints = remember(records) {
                    records.groupBy { it.dateKey }
                        .toSortedMap()
                        .entries
                        .toList()
                        .takeLast(7)
                        .map { (dateKey, entries) ->
                            SnowChartPoint(
                                label = dateKey.takeLast(5),
                                accumulationCm = entries.maxOf { it.accumulationCm },
                            )
                        }
                }

                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Historical Accumulation (cm)",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.onGlassPrimary,
                    )
                    Text(
                        text = "Based on manual ground-gauge measurements (not API estimates).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.onGlassSecondary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (chartPoints.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AcUnit,
                                contentDescription = null,
                                tint = glass.onGlassSecondary,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Tap + to record real snow depth and plot your chart.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.onGlassSecondary,
                            )
                        }
                    } else {
                        HistoricalSnowfallChart(points = chartPoints)
                    }
                }
            }

            // Daily Records Header
            item {
                Text(
                    text = "Gauge Log History",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.onGlassPrimary,
                )
            }

            when (recordsState) {
                is UiState.Loading -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(color = IceCyan)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        FrostedGlassCard(borderColor = AlertCoral.copy(alpha = 0.6f)) {
                            Text(recordsState.message, color = AlertCoral)
                        }
                    }
                }

                is UiState.Success -> {
                    if (records.isEmpty()) {
                        item {
                            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No gauge logs recorded",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.onGlassPrimary,
                                )
                                Text(
                                    text = "Use the + button to log manual snow-depth readings in centimetres for accurate local tracking.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.onGlassSecondary,
                                )
                            }
                        }
                    } else {
                        items(records, key = { it.id }) { rec ->
                            FrostedGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("snow_record_card"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "${"%.1f".format(rec.accumulationCm)} cm",
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = glass.onGlassPrimary,
                                            )
                                            IntensityBadge(intensity = rec.parsedIntensity)
                                        }
                                        Text(
                                            text = "${rec.dateKey} • ${rec.locationName.substringBefore(",")}" +
                                                if (rec.durationMinutes > 0) " • ${rec.durationMinutes} min" else "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = glass.onGlassSecondary,
                                        )
                                        if (!rec.notes.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = rec.notes,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glass.onGlassSecondary,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteRecord(rec.id) },
                                        modifier = Modifier.testTag("delete_snow_record_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete gauge reading",
                                            tint = AlertCoral,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var depthText by remember { mutableStateOf("") }
        var startTimeText by remember { mutableStateOf("") }
        var durationText by remember { mutableStateOf("") }
        var notesText by remember { mutableStateOf("") }
        var selectedIntensity by remember { mutableStateOf(SnowIntensity.MODERATE) }
        var formError by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { showLogSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Log Manual Snow Gauge", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(
                    value = depthText,
                    onValueChange = { depthText = it; formError = null },
                    label = { Text("Snow Accumulation (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snow_depth_input"),
                )
                Text("Intensity", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SnowIntensity.entries.forEach { option ->
                        FilterChip(
                            selected = selectedIntensity == option,
                            onClick = { selectedIntensity = option },
                            label = { Text(option.displayName) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it },
                        label = { Text("Start time (e.g. 04:15)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it },
                        label = { Text("Duration (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (surface, location detail)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (formError != null) {
                    Text(formError!!, color = AlertCoral, style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = {
                        val depth = depthText.toDoubleOrNull()
                        if (depth == null || depth !in 0.0..1000.0) {
                            formError = "Enter a valid snow depth between 0 and 1000 cm."
                            return@Button
                        }
                        val dur = durationText.toLongOrNull() ?: 0L
                        onLogRecord(
                            selectedLocation,
                            depth,
                            selectedIntensity,
                            startTimeText.ifBlank { null },
                            dur.coerceIn(0L, 10080L),
                            notesText.ifBlank { null },
                        )
                        showLogSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_snow_record_button"),
                ) {
                    Text("Save Measurement")
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    FrostedGlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.onGlassSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = glass.onGlassPrimary,
        )
    }
}
