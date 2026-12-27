package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationSoundOption
import com.example.data.model.SnowIntensity
import com.example.data.model.UserSettings
import com.example.notifications.SnowAlarmNotifier
import com.example.ui.components.FrostedGlassCard
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LocalSnowGlass
import com.example.ui.theme.ManualAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SnowAlarmScreen(
    selectedLocation: String,
    settings: UserSettings,
    lastCheckStatus: String?,
    onUpdateAlarm: (
        enabled: Boolean?,
        minIntensity: SnowIntensity?,
        sound: NotificationSoundOption?,
        snowStartAlert: Boolean?,
        manualOverrideAlert: Boolean?,
    ) -> Unit,
    onCheckNowForSnow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val glass = LocalSnowGlass.current
    var hasNotifPerm by remember {
        mutableStateOf(SnowAlarmNotifier.hasNotificationPermission(context))
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            onUpdateAlarm(true, null, null, null, null)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 820.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "SNOW ALARM",
                    style = MaterialTheme.typography.labelMedium,
                    color = IceCyan,
                )
                Text(
                    text = "Instant Snowfall Alerts",
                    style = MaterialTheme.typography.headlineLarge,
                    color = glass.onGlassPrimary,
                )
            }
        }

        // Primary Set Snow Alarm Card
        item {
            val shortCity = selectedLocation.substringBefore(",").uppercase().ifBlank { "SOPORE" }
            FrostedGlassCard(
                modifier = Modifier.fillMaxWidth(),
                strong = true,
                borderColor = if (settings.alarmEnabled) LiveEmerald.copy(alpha = 0.65f) else null,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (settings.alarmEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = "Snow Alarm status",
                            tint = if (settings.alarmEnabled) LiveEmerald else glass.onGlassSecondary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (settings.alarmEnabled) "Alarm Armed" else "Alarm Off",
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.onGlassPrimary,
                            )
                            Text(
                                text = "Alerts: \"IT'S SNOWING IN $shortCity!\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.onGlassSecondary,
                            )
                        }
                    }
                    Switch(
                        checked = settings.alarmEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onUpdateAlarm(wantEnable, null, null, null, null)
                            }
                        },
                        modifier = Modifier.testTag("snow_alarm_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onUpdateAlarm(true, null, null, null, null)
                                onCheckNowForSnow()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("set_snow_alarm_button"),
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Set & Check Now")
                    }
                    OutlinedButton(
                        onClick = { SnowAlarmNotifier.previewSound(context, settings.parsedSound) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preview_alarm_sound_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview alert tone")
                        Text("Tone")
                    }
                }

                if (!lastCheckStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = lastCheckStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceCyan,
                    )
                }
            }
        }

        // Confirmed Snowfall Guard Notice
        item {
            FrostedGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = IceCyan.copy(alpha = 0.45f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = IceCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Confirmed Snowfall Only",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.onGlassPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "SnowTracker never triggers confirmed snowfall alarms from forecasts alone. Alerts fire only from live observed snow conditions or verified SnowTracker Admin manual observations, and deduplicate repeat events.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.onGlassSecondary,
                )
            }
        }

        // Minimum Intensity Filter
        item {
            val allowedIntensities = listOf(
                SnowIntensity.LIGHT,
                SnowIntensity.MODERATE,
                SnowIntensity.HEAVY,
                SnowIntensity.BLIZZARD,
            )
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Minimum Snowfall Intensity",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.onGlassPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    allowedIntensities.forEach { level ->
                        FilterChip(
                            selected = settings.parsedMinIntensity == level,
                            onClick = { onUpdateAlarm(null, level, null, null, null) },
                            label = { Text(level.displayName) },
                            modifier = Modifier.testTag("intensity_chip_${level.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // Trigger Sources
        item {
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Trigger Conditions",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.onGlassPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Snowfall-start alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.onGlassPrimary,
                        )
                        Text(
                            text = "Live WeatherAPI observed snow begins",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.onGlassSecondary,
                        )
                    }
                    Switch(
                        checked = settings.snowStartAlert,
                        onCheckedChange = { onUpdateAlarm(null, null, null, it, null) },
                        modifier = Modifier.testTag("snow_start_alert_switch"),
                    )
                }
                HorizontalDivider(
                    color = glass.glassBorder.copy(alpha = 0.25f),
                    modifier = Modifier.padding(vertical = 10.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Admin manual observation alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.onGlassPrimary,
                        )
                        Text(
                            text = "When SnowTracker Admin confirms snow",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.onGlassSecondary,
                        )
                    }
                    Switch(
                        checked = settings.manualOverrideAlert,
                        onCheckedChange = { onUpdateAlarm(null, null, null, null, it) },
                        modifier = Modifier.testTag("manual_alert_switch"),
                    )
                }
            }
        }

        // Custom Notification Sounds
        item {
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = ManualAmber, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Notification Sound",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.onGlassPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                NotificationSoundOption.entries.forEach { sound ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            RadioButton(
                                selected = settings.parsedSound == sound,
                                onClick = { onUpdateAlarm(null, null, sound, null, null) },
                            )
                            Column {
                                Text(
                                    text = sound.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.onGlassPrimary,
                                )
                                Text(
                                    text = sound.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.onGlassSecondary,
                                )
                            }
                        }
                        IconButton(onClick = { SnowAlarmNotifier.previewSound(context, sound) }) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Preview ${sound.displayName}",
                                tint = IceCyan,
                            )
                        }
                    }
                }
            }
        }
    }
}
