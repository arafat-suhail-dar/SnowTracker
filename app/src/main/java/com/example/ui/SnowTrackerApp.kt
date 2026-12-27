package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemePreference
import com.example.notifications.SnowAlarmNotifier
import com.example.ui.auth.signOutUser
import com.example.ui.components.DynamicWeatherBackground
import com.example.ui.screens.SnowAlarmScreen
import com.example.ui.screens.SnowJournalScreen
import com.example.ui.screens.SnowfallTrackerScreen
import com.example.ui.screens.WeatherDashboardScreen
import com.example.ui.screens.WeatherMapScreen
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LocalSnowGlass
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class SnowTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    WEATHER("Weather", Icons.Rounded.Cloud, Icons.Outlined.Cloud),
    SNOWFALL("Snowfall", Icons.Rounded.AcUnit, Icons.Outlined.AcUnit),
    ALARM("Alarm", Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    JOURNAL("Journal", Icons.Rounded.Book, Icons.Outlined.Book),
    MAP("Map", Icons.Rounded.Map, Icons.Outlined.Map),
}

@Composable
fun SnowTrackerApp(
    viewModel: SnowTrackerViewModel,
    isDarkTheme: Boolean,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = LocalSnowGlass.current

    var currentTab by remember { mutableStateOf(SnowTab.WEATHER) }
    var showAccountDialog by remember { mutableStateOf(false) }

    val selectedLocation by viewModel.selectedLocation.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val weatherStatusState by viewModel.weatherStatusState.collectAsStateWithLifecycle()
    val journalState by viewModel.journalState.collectAsStateWithLifecycle()
    val snowRecordsState by viewModel.snowRecordsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val effectiveCondition by viewModel.effectiveCondition.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val searchError by viewModel.searchError.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshingWeather.collectAsStateWithLifecycle()
    val weatherRefreshError by viewModel.weatherRefreshError.collectAsStateWithLifecycle()
    val mapStationsState by viewModel.mapStationsState.collectAsStateWithLifecycle()
    val lastAlarmCheckStatus by viewModel.lastAlarmCheckStatus.collectAsStateWithLifecycle()

    val adminStatus = (weatherStatusState as? UiState.Success)?.data

    // Back handler returns secondary tabs to Weather dashboard before exiting app
    if (currentTab != SnowTab.WEATHER) {
        BackHandler { currentTab = SnowTab.WEATHER }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.alertEvents.collect { event ->
            val posted = SnowAlarmNotifier.sendConfirmedSnowAlert(
                context = context,
                locationName = event.locationName,
                bodyText = event.message,
                soundOption = event.soundOption,
            )
            val shortCity = event.locationName.substringBefore(",").uppercase()
            snackbarHostState.showSnackbar(
                if (posted) "Snow Alarm triggered: IT'S SNOWING IN $shortCity!"
                else "Snow detected in $shortCity — enable notifications to receive background alerts."
            )
        }
    }

    DynamicWeatherBackground(condition = effectiveCondition) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = glass.navBarContainer,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        SnowTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentTab,
                        label = "tab_crossfade",
                    ) { tab ->
                        when (tab) {
                            SnowTab.WEATHER -> WeatherDashboardScreen(
                                selectedLocation = selectedLocation,
                                weatherState = weatherState,
                                adminStatus = adminStatus,
                                isRefreshing = isRefreshing,
                                refreshError = weatherRefreshError,
                                searchResults = searchResults,
                                isSearching = isSearching,
                                searchError = searchError,
                                isDarkTheme = isDarkTheme,
                                onRefresh = { viewModel.refreshWeather(forceRefresh = true) },
                                onDismissRefreshError = { viewModel.dismissRefreshError() },
                                onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                                onSelectLocation = { viewModel.selectLocation(it) },
                                onToggleTheme = {
                                    val next = if (isDarkTheme) ThemePreference.LIGHT else ThemePreference.DARK
                                    viewModel.updateThemeMode(next)
                                },
                                onOpenAccountDialog = { showAccountDialog = true },
                            )

                            SnowTab.SNOWFALL -> SnowfallTrackerScreen(
                                selectedLocation = selectedLocation,
                                weatherState = weatherState,
                                adminStatus = adminStatus,
                                recordsState = snowRecordsState,
                                onLogRecord = { loc, cm, intensity, start, dur, notes ->
                                    viewModel.addSnowRecord(loc, cm, intensity, start, dur, notes)
                                },
                                onDeleteRecord = { viewModel.deleteSnowRecord(it) },
                            )

                            SnowTab.ALARM -> SnowAlarmScreen(
                                selectedLocation = selectedLocation,
                                settings = settings,
                                lastCheckStatus = lastAlarmCheckStatus,
                                onUpdateAlarm = { enabled, minInt, sound, startAlert, manualAlert ->
                                    viewModel.updateAlarmSettings(enabled, minInt, sound, startAlert, manualAlert)
                                },
                                onCheckNowForSnow = { viewModel.checkNowForConfirmedSnow() },
                            )

                            SnowTab.JOURNAL -> SnowJournalScreen(
                                selectedLocation = selectedLocation,
                                journalState = journalState,
                                onAddEntry = { loc, date, time, cm, intensity, notes, photo ->
                                    viewModel.addJournalEntry(loc, date, time, cm, intensity, notes, photo)
                                },
                                onUpdateEntry = { id, loc, date, time, cm, intensity, notes, photo ->
                                    viewModel.updateJournalEntry(id, loc, date, time, cm, intensity, notes, photo)
                                },
                                onDeleteEntry = { viewModel.deleteJournalEntry(it) },
                            )

                            SnowTab.MAP -> WeatherMapScreen(
                                selectedLocation = selectedLocation,
                                stationsState = mapStationsState,
                                onLoadStations = { viewModel.loadMapStations(selectedLocation) },
                                onSetActiveLocation = {
                                    viewModel.selectLocation(it)
                                    currentTab = SnowTab.WEATHER
                                },
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (useNavRail) 16.dp else 92.dp, start = 16.dp, end = 16.dp),
                    )
                }
            }

            if (!useNavRail) {
                NavigationBar(
                    containerColor = glass.navBarContainer,
                    windowInsets = WindowInsets.navigationBars,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    SnowTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                        )
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        val user = Firebase.auth.currentUser
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("SnowTracker Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = user?.displayName ?: "Signed-in User",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = user?.email ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceCyan,
                    )
                    Text(
                        text = "Manual weather overrides are managed from the separate SnowTracker Admin companion app.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccountDialog = false
                        signOutUser(credentialManager, scope, onSignedOut)
                    },
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}
