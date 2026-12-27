package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiSearchLocation
import com.example.data.model.DEFAULT_SOPORE_LOCATION
import com.example.data.model.WeatherConditionType
import com.example.data.model.WeatherMode
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeatherStatus
import com.example.data.remote.WeatherServiceError
import com.example.ui.UiState
import com.example.ui.components.DataSourceBadge
import com.example.ui.components.DataTypeChip
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.IntensityBadge
import com.example.ui.components.TemperatureRangeBar
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LocalSnowGlass
import com.example.ui.theme.ManualAmber
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherDashboardScreen(
    selectedLocation: String,
    weatherState: UiState<WeatherSnapshot>,
    adminStatus: WeatherStatus?,
    isRefreshing: Boolean,
    refreshError: WeatherServiceError?,
    searchResults: List<ApiSearchLocation>,
    isSearching: Boolean,
    searchError: String?,
    isDarkTheme: Boolean,
    onRefresh: () -> Unit,
    onDismissRefreshError: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectLocation: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenAccountDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    var showSearchSheet by remember { mutableStateOf(false) }
    val isManualMode = adminStatus?.parsedMode == WeatherMode.MANUAL

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Location + Theme + Search + Refresh + Profile
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SnowTracker",
                            style = MaterialTheme.typography.labelMedium,
                            color = IceCyan,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { showSearchSheet = true }
                                .padding(vertical = 2.dp)
                                .testTag("location_selector_row"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Selected location",
                                tint = glass.onGlassPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = selectedLocation.substringBefore(",").ifBlank { "Sopore" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = glass.onGlassPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showSearchSheet = true },
                            modifier = Modifier.testTag("search_location_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search locations",
                                tint = glass.onGlassPrimary,
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("refresh_weather_button"),
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = IceCyan,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh live weather",
                                    tint = glass.onGlassPrimary,
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("toggle_theme_button"),
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle light or dark theme",
                                tint = glass.onGlassPrimary,
                            )
                        }
                        Surface(
                            onClick = onOpenAccountDialog,
                            shape = RoundedCornerShape(50),
                            color = glass.glassFillStrong,
                            modifier = Modifier.testTag("account_button"),
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AcUnit,
                                    contentDescription = "Account and settings",
                                    tint = IceCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Data Source Badge + Last Updated Timestamp
            item {
                val updatedLabel = if (isManualMode && adminStatus?.updatedAt != null) {
                    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.US)
                    "Updated ${fmt.format(adminStatus.updatedAt.toDate())}"
                } else {
                    (weatherState as? UiState.Success)?.data?.observedUpdatedAt
                        ?.takeIf { it.isNotBlank() }?.let { "Observed $it" }
                        ?: "Awaiting observation"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DataSourceBadge(
                        isManual = isManualMode,
                        modifier = Modifier.testTag("data_source_badge"),
                    )
                    Text(
                        text = updatedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.onGlassSecondary,
                    )
                }
            }

            // Slim live-refresh progress indicator when cached data is already displayed
            if (isRefreshing && weatherState is UiState.Success) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_refreshing_banner"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = IceCyan,
                            trackColor = glass.glassFill,
                        )
                        Text(
                            text = "Refreshing live WeatherAPI.com data...",
                            style = MaterialTheme.typography.labelSmall,
                            color = IceCyan,
                        )
                    }
                }
            }

            // Non-destructive refresh error banner (keeps valid cached weather visible)
            if (refreshError != null && weatherState is UiState.Success) {
                item {
                    FrostedGlassCard(
                        borderColor = AlertCoral.copy(alpha = 0.65f),
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_refresh_error_banner"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = AlertCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = refreshError.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onGlassPrimary,
                                )
                                Text(
                                    text = refreshError.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.onGlassSecondary,
                                )
                            }
                            IconButton(
                                onClick = onDismissRefreshError,
                                modifier = Modifier.testTag("dismiss_refresh_error_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = glass.onGlassSecondary,
                                )
                            }
                        }
                        if (refreshError.isRetryable) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("retry_refresh_button"),
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // Manual Admin Override Banner (written via companion SnowTracker Admin app)
            if (isManualMode && adminStatus != null) {
                item {
                    FrostedGlassCard(
                        borderColor = ManualAmber.copy(alpha = 0.7f),
                        strong = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_override_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Admin Ground Observation",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ManualAmber,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${"%.1f".format(adminStatus.temperatureC)}°C • ${adminStatus.parsedCondition.displayName}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = glass.onGlassPrimary,
                                )
                            }
                            IntensityBadge(intensity = adminStatus.parsedIntensity)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            MetricMini(label = "SNOW DEPTH", value = "${"%.1f".format(adminStatus.snowAccumulationCm)} cm")
                            if (!adminStatus.snowfallStartTime.isNullOrBlank()) {
                                MetricMini(label = "STARTED", value = adminStatus.snowfallStartTime)
                            }
                        }
                        if (!adminStatus.notes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = adminStatus.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.onGlassSecondary,
                            )
                        }
                    }
                }
            }

            // Live API State Handling (Never Fake Data!)
            when (weatherState) {
                is UiState.Loading -> {
                    item {
                        FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(color = IceCyan)
                                Text(
                                    text = "Fetching live conditions from WeatherAPI.com...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.onGlassSecondary,
                                )
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        FrostedGlassCard(
                            borderColor = AlertCoral.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weather_error_card"),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = AlertCoral,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = weatherState.errorTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.onGlassPrimary,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = weatherState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.onGlassSecondary,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("retry_weather_button"),
                            ) {
                                Text(if (weatherState.isMissingApiKey) "Recheck API Key" else "Retry Live Fetch")
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val data = weatherState.data
                    val heroTemp = if (isManualMode && adminStatus != null) {
                        adminStatus.temperatureC
                    } else {
                        data.tempC
                    }
                    val heroCond = if (isManualMode && adminStatus != null) {
                        adminStatus.parsedCondition
                    } else {
                        data.conditionType
                    }
                    val heroCondText = if (isManualMode && adminStatus != null) {
                        adminStatus.parsedCondition.displayName
                    } else {
                        data.conditionText
                    }

                    // Main Hero Readout
                    item {
                        FrostedGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(30.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    DataTypeChip(isForecast = false)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${"%.0f".format(heroTemp)}°",
                                        style = MaterialTheme.typography.displayLarge,
                                        color = glass.onGlassPrimary,
                                    )
                                    Text(
                                        text = heroCondText,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = IceCyan,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Feels like ${"%.1f".format(data.feelsLikeC)}°C  •  H ${"%.0f".format(data.todayMaxTempC)}°  L ${"%.0f".format(data.todayMinTempC)}°",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.onGlassSecondary,
                                    )
                                }
                                Icon(
                                    imageVector = weatherConditionIcon(heroCond),
                                    contentDescription = heroCondText,
                                    tint = IceCyan,
                                    modifier = Modifier.size(68.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = data.fullLocationLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.onGlassSecondary,
                            )
                        }
                    }

                    // Active WeatherAPI Alerts (if any)
                    if (data.alerts.isNotEmpty()) {
                        item {
                            FrostedGlassCard(
                                borderColor = AlertCoral.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = "Weather Alert",
                                        tint = AlertCoral,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = data.alerts.first(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.onGlassPrimary,
                                    )
                                }
                            }
                        }
                    }

                    // Live Observed Telemetry Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TelemetryTile(
                                    icon = Icons.Rounded.WaterDrop,
                                    label = "HUMIDITY",
                                    value = "${data.humidityPercent}%",
                                    sub = "Cloud ${data.cloudCoverPercent}%",
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryTile(
                                    icon = Icons.Rounded.Air,
                                    label = "WIND",
                                    value = "${"%.1f".format(data.windKph)} km/h",
                                    sub = "Dir ${data.windDir}",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TelemetryTile(
                                    icon = Icons.Rounded.Visibility,
                                    label = "VISIBILITY",
                                    value = "${"%.1f".format(data.visibilityKm)} km",
                                    sub = "UV ${"%.1f".format(data.uvIndex)}",
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryTile(
                                    icon = Icons.Rounded.Grain,
                                    label = "PRECIPITATION",
                                    value = "${"%.1f".format(data.precipMm)} mm",
                                    sub = "Snow fcst ${"%.1f".format(data.todayForecastSnowCm)} cm",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TelemetryTile(
                                    icon = Icons.Rounded.Compress,
                                    label = "PRESSURE",
                                    value = "${"%.0f".format(data.pressureMb)} mb",
                                    sub = "Observed API",
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryTile(
                                    icon = Icons.Rounded.AcUnit,
                                    label = "SNOW CHANCE",
                                    value = "${data.todayChanceOfSnow}%",
                                    sub = "Today forecast",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Hourly Forecast Strip (explicitly badged FORECAST)
                    if (data.hourlyForecast.isNotEmpty()) {
                        item {
                            FrostedGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Hourly Outlook",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = glass.onGlassPrimary,
                                    )
                                    DataTypeChip(isForecast = true)
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(data.hourlyForecast, key = { it.fullTime }) { hr ->
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = glass.glassFillStrong.copy(alpha = 0.65f),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .width(68.dp)
                                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = hr.timeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = glass.onGlassSecondary,
                                                )
                                                Icon(
                                                    imageVector = weatherConditionIcon(hr.conditionType),
                                                    contentDescription = hr.conditionText,
                                                    tint = IceCyan,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                                Text(
                                                    text = "${"%.0f".format(hr.tempC)}°",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = glass.onGlassPrimary,
                                                )
                                                Text(
                                                    text = if (hr.chanceOfSnow >= hr.chanceOfRain && hr.chanceOfSnow > 0) {
                                                        "❄ ${hr.chanceOfSnow}%"
                                                    } else if (hr.chanceOfRain > 0) {
                                                        "💧 ${hr.chanceOfRain}%"
                                                    } else {
                                                        "—"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = IceCyan,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 7-Day Forecast List (explicitly badged FORECAST)
                    if (data.dailyForecast.isNotEmpty()) {
                        item {
                            val weekMin = data.dailyForecast.minOf { it.minTempC }
                            val weekMax = data.dailyForecast.maxOf { it.maxTempC }
                            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${data.dailyForecast.size}-Day Forecast",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = glass.onGlassPrimary,
                                    )
                                    DataTypeChip(isForecast = true)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                data.dailyForecast.forEachIndexed { idx, day ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = glass.glassBorder.copy(alpha = 0.2f),
                                            modifier = Modifier.padding(vertical = 8.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = day.dayLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = glass.onGlassPrimary,
                                            modifier = Modifier.width(54.dp),
                                        )
                                        Icon(
                                            imageVector = weatherConditionIcon(day.conditionType),
                                            contentDescription = day.conditionText,
                                            tint = IceCyan,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (day.chanceOfSnow > 0) {
                                                "${day.chanceOfSnow}%"
                                            } else {
                                                "${day.chanceOfRain}%"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (day.chanceOfSnow > 0) IceCyan else glass.onGlassSecondary,
                                            modifier = Modifier.width(34.dp),
                                        )
                                        Text(
                                            text = "${"%.0f".format(day.minTempC)}°",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = glass.onGlassSecondary,
                                            modifier = Modifier.width(30.dp),
                                        )
                                        TemperatureRangeBar(
                                            minTemp = day.minTempC,
                                            maxTemp = day.maxTempC,
                                            weekMin = weekMin,
                                            weekMax = weekMax,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 6.dp),
                                        )
                                        Text(
                                            text = "${"%.0f".format(day.maxTempC)}°",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = glass.onGlassPrimary,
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

    if (showSearchSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var query by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = {
                showSearchSheet = false
                onSearchQueryChange("")
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Search Location",
                    style = MaterialTheme.typography.headlineMedium,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onSearchQueryChange(it)
                    },
                    placeholder = { Text("City, town, or coordinates...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("location_search_input"),
                )
                Surface(
                    onClick = {
                        onSelectLocation(DEFAULT_SOPORE_LOCATION)
                        showSearchSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_sopore_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = DEFAULT_SOPORE_LOCATION,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
                if (!searchError.isNullOrBlank()) {
                    Text(
                        text = searchError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertCoral,
                    )
                }
                searchResults.forEach { suggestion ->
                    Surface(
                        onClick = {
                            onSelectLocation(suggestion.displayLabel())
                            showSearchSheet = false
                            onSearchQueryChange("")
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = suggestion.displayLabel(),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    FrostedGlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IceCyan,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = glass.onGlassSecondary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = glass.onGlassPrimary,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.onGlassSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    val glass = LocalSnowGlass.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.onGlassSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = glass.onGlassPrimary,
        )
    }
}

fun weatherConditionIcon(condition: WeatherConditionType): ImageVector = when (condition) {
    WeatherConditionType.CLEAR, WeatherConditionType.NOT_SNOWING -> Icons.Rounded.WbSunny
    WeatherConditionType.CLOUDY -> Icons.Rounded.Cloud
    WeatherConditionType.RAINING -> Icons.Rounded.WaterDrop
    WeatherConditionType.SNOWING -> Icons.Rounded.CloudQueue
    WeatherConditionType.HEAVY_SNOW -> Icons.Rounded.AcUnit
}
