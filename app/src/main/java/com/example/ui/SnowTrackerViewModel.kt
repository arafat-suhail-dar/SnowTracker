package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApiSearchLocation
import com.example.data.model.DEFAULT_SOPORE_LOCATION
import com.example.data.model.JournalEntry
import com.example.data.model.MapStationReading
import com.example.data.model.NotificationSoundOption
import com.example.data.model.SnowIntensity
import com.example.data.model.SnowRecord
import com.example.data.model.ThemePreference
import com.example.data.model.UserSettings
import com.example.data.model.WeatherConditionType
import com.example.data.model.WeatherMode
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeatherStatus
import com.example.data.remote.WeatherServiceError
import com.example.data.repository.SnowTrackerRepository
import com.example.data.repository.WeatherRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(
        val message: String,
        val errorTitle: String = "Unable to Load Weather",
        val isMissingApiKey: Boolean = false,
        val isRetryable: Boolean = true,
    ) : UiState<Nothing>
}

data class SnowAlertEvent(
    val eventKey: String,
    val locationName: String,
    val message: String,
    val soundOption: NotificationSoundOption,
)

class SnowTrackerViewModel(
    private val weatherRepo: WeatherRepository,
    private val firestoreRepo: SnowTrackerRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _selectedLocation = MutableStateFlow(DEFAULT_SOPORE_LOCATION)
    val selectedLocation: StateFlow<String> = _selectedLocation.asStateFlow()

    private val _weatherState = MutableStateFlow<UiState<WeatherSnapshot>>(UiState.Loading)
    val weatherState: StateFlow<UiState<WeatherSnapshot>> = _weatherState.asStateFlow()

    private val _searchResults = MutableStateFlow<List<ApiSearchLocation>>(emptyList())
    val searchResults: StateFlow<List<ApiSearchLocation>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _mapStationsState = MutableStateFlow<UiState<List<MapStationReading>>>(UiState.Loading)
    val mapStationsState: StateFlow<UiState<List<MapStationReading>>> = _mapStationsState.asStateFlow()

    private val _alertEvents = MutableSharedFlow<SnowAlertEvent>(extraBufferCapacity = 4)
    val alertEvents: SharedFlow<SnowAlertEvent> = _alertEvents.asSharedFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    private val _isRefreshingWeather = MutableStateFlow(false)
    val isRefreshingWeather: StateFlow<Boolean> = _isRefreshingWeather.asStateFlow()

    private val _weatherRefreshError = MutableStateFlow<WeatherServiceError?>(null)
    val weatherRefreshError: StateFlow<WeatherServiceError?> = _weatherRefreshError.asStateFlow()

    private val _lastAlarmCheckStatus = MutableStateFlow<String?>(null)
    val lastAlarmCheckStatus: StateFlow<String?> = _lastAlarmCheckStatus.asStateFlow()

    fun dismissRefreshError() {
        _weatherRefreshError.value = null
    }

    private var searchJob: Job? = null
    private var initialLocationSynced = false

    val weatherStatusState: StateFlow<UiState<WeatherStatus?>> = firestoreRepo.observeWeatherStatus()
        .map<WeatherStatus?, UiState<WeatherStatus?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = error.unwrapFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing weather_status", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Unable to sync weather mode status"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val journalState: StateFlow<UiState<List<JournalEntry>>> = firestoreRepo.observeJournalEntries(currentUserId)
        .map<List<JournalEntry>, UiState<List<JournalEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = error.unwrapFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing journal_entries", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load Snow Journal"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val snowRecordsState: StateFlow<UiState<List<SnowRecord>>> = firestoreRepo.observeSnowRecords(currentUserId)
        .map<List<SnowRecord>, UiState<List<SnowRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = error.unwrapFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing snow_records", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load snow gauge records"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val settingsState: StateFlow<UserSettings> = firestoreRepo.observeUserSettings(currentUserId)
        .catch { error ->
            val fsError = error.unwrapFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing settings", fsError ?: error)
            emit(UserSettings(userId = currentUserId, selectedLocation = DEFAULT_SOPORE_LOCATION))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserSettings(userId = currentUserId, selectedLocation = DEFAULT_SOPORE_LOCATION),
        )

    // Effective sky condition combining Manual Admin override (when enabled) or live WeatherAPI observation
    val effectiveCondition: StateFlow<WeatherConditionType> = combine(
        weatherState,
        weatherStatusState,
    ) { liveState, adminState ->
        val manual = (adminState as? UiState.Success)?.data
        if (manual != null && manual.parsedMode == WeatherMode.MANUAL) {
            manual.parsedCondition
        } else {
            (liveState as? UiState.Success)?.data?.conditionType ?: WeatherConditionType.SNOWING
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = WeatherConditionType.SNOWING,
    )

    init {
        refreshWeather(DEFAULT_SOPORE_LOCATION)
        viewModelScope.launch {
            settingsState.collect { prefs ->
                if (!initialLocationSynced && prefs.userId.isNotBlank()) {
                    initialLocationSynced = true
                    if (prefs.selectedLocation.isNotBlank() && prefs.selectedLocation != _selectedLocation.value) {
                        _selectedLocation.value = prefs.selectedLocation
                        refreshWeather(prefs.selectedLocation)
                    }
                }
            }
        }
        // Automatically evaluate confirmed manual overrides for Snow Alarm (never forecasts!)
        viewModelScope.launch {
            combine(weatherStatusState, settingsState) { statusState, prefs -> statusState to prefs }
                .collect { (statusState, prefs) ->
                    val status = (statusState as? UiState.Success)?.data ?: return@collect
                    if (status.parsedMode == WeatherMode.MANUAL && prefs.alarmEnabled && prefs.manualOverrideAlert) {
                        evaluateConfirmedSnowAlarm(
                            isSnowing = status.parsedCondition in setOf(
                                WeatherConditionType.SNOWING,
                                WeatherConditionType.HEAVY_SNOW,
                            ),
                            intensity = status.parsedIntensity,
                            locationName = status.locationName,
                            eventKey = "manual_${status.updatedAt?.seconds ?: 0L}_${status.condition}_${status.snowfallIntensity}",
                            description = status.notes?.ifBlank { null }
                                ?: "Manual observation: ${status.parsedCondition.displayName} (${status.snowAccumulationCm} cm depth).",
                            prefs = prefs,
                        )
                    }
                }
        }
    }

    fun refreshWeather(
        location: String = _selectedLocation.value,
        forceRefresh: Boolean = false,
    ) {
        viewModelScope.launch {
            _isRefreshingWeather.value = true
            _weatherRefreshError.value = null
            val hasExistingSuccess = _weatherState.value is UiState.Success
            if (!hasExistingSuccess) {
                _weatherState.value = UiState.Loading
            }
            val result = weatherRepo.fetchForecast(location, forceRefresh = forceRefresh)
            result.onSuccess { snapshot ->
                _weatherState.value = UiState.Success(snapshot)
                _weatherRefreshError.value = null
                // Evaluate confirmed live snowfall alarm (strictly observed current weather, never forecasts!)
                val prefs = settingsState.value
                if (prefs.alarmEnabled && prefs.snowStartAlert) {
                    val eventDateKey = snapshot.observedUpdatedAt.take(10)
                    evaluateConfirmedSnowAlarm(
                        isSnowing = snapshot.isObservedSnowing,
                        intensity = snapshot.snowfallIntensity,
                        locationName = snapshot.fullLocationLabel,
                        eventKey = "live_${snapshot.locationName}_${eventDateKey}_${snapshot.conditionCode}",
                        description = "Live observation: ${snapshot.conditionText} at ${"%.1f".format(snapshot.tempC)}°C.",
                        prefs = prefs,
                    )
                }
            }.onFailure { err ->
                val serviceError = err as? WeatherServiceError
                    ?: WeatherServiceError.Unexpected(err.message ?: "Unable to fetch live weather from WeatherAPI.com")
                if (hasExistingSuccess) {
                    // Keep valid cached weather visible and show a retryable banner
                    _weatherRefreshError.value = serviceError
                } else {
                    _weatherState.value = UiState.Error(
                        message = serviceError.message,
                        errorTitle = serviceError.title,
                        isMissingApiKey = serviceError is WeatherServiceError.MissingApiKey,
                        isRetryable = serviceError.isRetryable,
                    )
                }
            }
            _isRefreshingWeather.value = false
        }
    }

    fun selectLocation(query: String) {
        val cleaned = query.trim().ifBlank { DEFAULT_SOPORE_LOCATION }
        val locationChanged = !cleaned.equals(_selectedLocation.value, ignoreCase = true)
        _selectedLocation.value = cleaned
        if (locationChanged) {
            _weatherState.value = UiState.Loading
            _weatherRefreshError.value = null
        }
        refreshWeather(cleaned, forceRefresh = locationChanged)
        loadMapStations(cleaned)
        viewModelScope.launch {
            val updated = settingsState.value.copy(
                userId = currentUserId,
                selectedLocation = cleaned,
            )
            firestoreRepo.saveUserSettings(updated)
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            _searchError.value = null
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(320L)
            _isSearching.value = true
            _searchError.value = null
            weatherRepo.searchLocations(query)
                .onSuccess { _searchResults.value = it }
                .onFailure { _searchError.value = it.message ?: "Search failed" }
            _isSearching.value = false
        }
    }

    fun loadMapStations(activeLocation: String = _selectedLocation.value) {
        viewModelScope.launch {
            _mapStationsState.value = UiState.Loading
            weatherRepo.fetchKashmirStations(activeLocation)
                .onSuccess { _mapStationsState.value = UiState.Success(it) }
                .onFailure { err ->
                    val serviceError = err as? WeatherServiceError
                    _mapStationsState.value = UiState.Error(
                        message = serviceError?.message ?: err.message ?: "Unable to load regional weather stations.",
                        errorTitle = serviceError?.title ?: "Stations Unavailable",
                        isMissingApiKey = serviceError is WeatherServiceError.MissingApiKey,
                        isRetryable = serviceError?.isRetryable ?: true,
                    )
                }
        }
    }

    fun updateThemeMode(mode: ThemePreference) {
        viewModelScope.launch {
            val updated = settingsState.value.copy(userId = currentUserId, themeMode = mode.name)
            firestoreRepo.saveUserSettings(updated).onFailure {
                _feedbackMessages.tryEmit("Failed to save theme preference.")
            }
        }
    }

    fun updateAlarmSettings(
        enabled: Boolean? = null,
        minIntensity: SnowIntensity? = null,
        sound: NotificationSoundOption? = null,
        snowStartAlert: Boolean? = null,
        manualOverrideAlert: Boolean? = null,
    ) {
        viewModelScope.launch {
            val current = settingsState.value
            val updated = current.copy(
                userId = currentUserId,
                alarmEnabled = enabled ?: current.alarmEnabled,
                minIntensity = minIntensity?.name ?: current.minIntensity,
                notificationSound = sound?.name ?: current.notificationSound,
                snowStartAlert = snowStartAlert ?: current.snowStartAlert,
                manualOverrideAlert = manualOverrideAlert ?: current.manualOverrideAlert,
            )
            firestoreRepo.saveUserSettings(updated).onFailure {
                _feedbackMessages.tryEmit("Unable to save Snow Alarm settings.")
            }
        }
    }

    fun checkNowForConfirmedSnow() {
        viewModelScope.launch {
            val prefs = settingsState.value
            val manual = (weatherStatusState.value as? UiState.Success)?.data
            val timeStamp = SimpleDateFormat("HH:mm", Locale.US).format(Date())

            if (manual != null && manual.parsedMode == WeatherMode.MANUAL && prefs.manualOverrideAlert) {
                val isSnow = manual.parsedCondition in setOf(
                    WeatherConditionType.SNOWING,
                    WeatherConditionType.HEAVY_SNOW,
                )
                if (isSnow && manual.parsedIntensity.rank >= prefs.parsedMinIntensity.rank) {
                    val eventKey = "manual_${manual.updatedAt?.seconds ?: 0L}_${manual.condition}_${manual.snowfallIntensity}"
                    _lastAlarmCheckStatus.value = "Confirmed manual snowfall in ${manual.locationName.substringBefore(",")} ($timeStamp)."
                    _alertEvents.tryEmit(
                        SnowAlertEvent(
                            eventKey = eventKey,
                            locationName = manual.locationName,
                            message = manual.notes?.ifBlank { null }
                                ?: "Confirmed ${manual.parsedCondition.displayName} • ${manual.snowAccumulationCm} cm depth.",
                            soundOption = prefs.parsedSound,
                        )
                    )
                    return@launch
                }
            }

            weatherRepo.fetchForecast(_selectedLocation.value, forceRefresh = true)
                .onSuccess { snapshot ->
                    _weatherState.value = UiState.Success(snapshot)
                    if (snapshot.isObservedSnowing && snapshot.snowfallIntensity.rank >= prefs.parsedMinIntensity.rank) {
                        val key = "live_${snapshot.locationName}_${snapshot.observedUpdatedAt.take(10)}_${snapshot.conditionCode}"
                        _lastAlarmCheckStatus.value = "Confirmed live snowfall in ${snapshot.locationName} ($timeStamp)!"
                        _alertEvents.tryEmit(
                            SnowAlertEvent(
                                eventKey = key,
                                locationName = snapshot.fullLocationLabel,
                                message = "Observed ${snapshot.conditionText} • ${"%.1f".format(snapshot.tempC)}°C (live API).",
                                soundOption = prefs.parsedSound,
                            )
                        )
                    } else {
                        _lastAlarmCheckStatus.value = "Checked at $timeStamp: No confirmed snowfall meeting '${prefs.parsedMinIntensity.displayName}' threshold in ${snapshot.locationName}."
                    }
                }
                .onFailure { err ->
                    _lastAlarmCheckStatus.value = "Check failed at $timeStamp: ${err.message}"
                }
        }
    }

    private fun evaluateConfirmedSnowAlarm(
        isSnowing: Boolean,
        intensity: SnowIntensity,
        locationName: String,
        eventKey: String,
        description: String,
        prefs: UserSettings,
    ) {
        if (!isSnowing) return
        if (intensity.rank < prefs.parsedMinIntensity.rank) return
        if (prefs.lastAlertedEventKey == eventKey) return

        viewModelScope.launch {
            val saved = firestoreRepo.saveUserSettings(
                prefs.copy(userId = currentUserId, lastAlertedEventKey = eventKey)
            )
            if (saved.isSuccess) {
                _alertEvents.tryEmit(
                    SnowAlertEvent(
                        eventKey = eventKey,
                        locationName = locationName,
                        message = description,
                        soundOption = prefs.parsedSound,
                    )
                )
            }
        }
    }

    fun addJournalEntry(
        locationName: String,
        dateLabel: String,
        timeLabel: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        notes: String?,
        photoUri: String?,
    ) {
        viewModelScope.launch {
            firestoreRepo.addJournalEntry(
                locationName = locationName,
                dateLabel = dateLabel,
                timeLabel = timeLabel,
                accumulationCm = accumulationCm,
                intensity = intensity,
                notes = notes,
                photoUri = photoUri,
            ).onSuccess {
                _feedbackMessages.tryEmit("Snow Journal entry saved.")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "Failed to save journal entry.")
            }
        }
    }

    fun updateJournalEntry(
        entryId: String,
        locationName: String,
        dateLabel: String,
        timeLabel: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        notes: String?,
        photoUri: String?,
    ) {
        viewModelScope.launch {
            firestoreRepo.updateJournalEntry(
                entryId = entryId,
                locationName = locationName,
                dateLabel = dateLabel,
                timeLabel = timeLabel,
                accumulationCm = accumulationCm,
                intensity = intensity,
                notes = notes,
                photoUri = photoUri,
            ).onSuccess {
                _feedbackMessages.tryEmit("Journal entry updated.")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "Failed to update entry.")
            }
        }
    }

    fun deleteJournalEntry(entryId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteJournalEntry(entryId)
                .onSuccess { _feedbackMessages.tryEmit("Journal entry removed.") }
                .onFailure { _feedbackMessages.tryEmit("Failed to delete entry.") }
        }
    }

    fun addSnowRecord(
        locationName: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        snowfallStartLabel: String?,
        durationMinutes: Long,
        notes: String?,
    ) {
        viewModelScope.launch {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            firestoreRepo.addSnowRecord(
                locationName = locationName,
                accumulationCm = accumulationCm,
                intensity = intensity,
                dateKey = todayKey,
                snowfallStartLabel = snowfallStartLabel,
                durationMinutes = durationMinutes,
                notes = notes,
            ).onSuccess {
                _feedbackMessages.tryEmit("Manual snow gauge reading logged.")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "Failed to log snow reading.")
            }
        }
    }

    fun deleteSnowRecord(recordId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSnowRecord(recordId)
                .onSuccess { _feedbackMessages.tryEmit("Gauge reading deleted.") }
                .onFailure { _feedbackMessages.tryEmit("Failed to delete gauge reading.") }
        }
    }

    private fun Throwable.unwrapFirestoreException(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "SnowTrackerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
