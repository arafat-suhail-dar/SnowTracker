package com.example.data.repository

import com.example.data.model.DEFAULT_SOPORE_LOCATION
import com.example.data.model.JournalEntry
import com.example.data.model.NotificationSoundOption
import com.example.data.model.SnowIntensity
import com.example.data.model.SnowRecord
import com.example.data.model.ThemePreference
import com.example.data.model.USER_PREFERENCES_DOC_ID
import com.example.data.model.UserSettings
import com.example.data.model.WEATHER_STATUS_DOC_ID
import com.example.data.model.WeatherStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SnowTrackerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    // Read-only stream for shared status written by the companion SnowTracker Admin app
    fun observeWeatherStatus(): Flow<WeatherStatus?> = flow {
        val uid = requireUserId()
        val path = "weather_status/$WEATHER_STATUS_DOC_ID"
        emitAll(
            db.collection("weather_status").document(WEATHER_STATUS_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WeatherStatus::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeJournalEntries(userId: String): Flow<List<JournalEntry>> = flow {
        val path = "users/$userId/journal_entries"
        emitAll(
            db.collection("users").document(userId).collection("journal_entries")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        JournalEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    logStreamError(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSnowRecords(userId: String): Flow<List<SnowRecord>> = flow {
        val path = "users/$userId/snow_records"
        emitAll(
            db.collection("users").document(userId).collection("snow_records")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SnowRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    logStreamError(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserSettings(userId: String): Flow<UserSettings> = flow {
        val path = "users/$userId/settings/$USER_PREFERENCES_DOC_ID"
        emitAll(
            db.collection("users").document(userId).collection("settings")
                .document(USER_PREFERENCES_DOC_ID)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        ) ?: defaultSettings(userId)
                    } else {
                        defaultSettings(userId)
                    }
                }
                .catch { error ->
                    logStreamError(error, userId, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun addJournalEntry(
        locationName: String,
        dateLabel: String,
        timeLabel: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        notes: String?,
        photoUri: String?,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/journal_entries"
        return try {
            val uid = requireUserId()
            val validLocation = locationName.trim().take(120).ifBlank { DEFAULT_SOPORE_LOCATION }
            require(accumulationCm in 0.0..1000.0) { "Snow accumulation must be between 0 and 1000 cm." }
            val docRef = db.collection("users").document(uid).collection("journal_entries").document()
            docPath = docRef.path
            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("locationName", validLocation)
                put("dateLabel", dateLabel.trim().take(40))
                put("timeLabel", timeLabel.trim().take(20))
                put("accumulationCm", accumulationCm)
                put("intensity", intensity.name)
                put("notes", notes?.trim()?.take(1000)?.ifBlank { null })
                put("photoUri", photoUri?.trim()?.take(500)?.ifBlank { null })
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateJournalEntry(
        entryId: String,
        locationName: String,
        dateLabel: String,
        timeLabel: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        notes: String?,
        photoUri: String?,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/journal_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Entry ID must not be blank." }
            require(accumulationCm in 0.0..1000.0) { "Snow accumulation must be between 0 and 1000 cm." }
            val docRef = db.collection("users").document(uid).collection("journal_entries").document(entryId)
            docPath = docRef.path
            val updates = buildMap<String, Any> {
                put("locationName", locationName.trim().take(120).ifBlank { DEFAULT_SOPORE_LOCATION })
                put("dateLabel", dateLabel.trim().take(40))
                put("timeLabel", timeLabel.trim().take(20))
                put("accumulationCm", accumulationCm)
                put("intensity", intensity.name)
                notes?.trim()?.take(1000)?.let { put("notes", it) }
                photoUri?.trim()?.take(500)?.let { put("photoUri", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteJournalEntry(entryId: String): Result<Unit> {
        var docPath = "users/unauthenticated/journal_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Entry ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("journal_entries").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSnowRecord(
        locationName: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        dateKey: String,
        snowfallStartLabel: String?,
        durationMinutes: Long,
        notes: String?,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/snow_records"
        return try {
            val uid = requireUserId()
            require(accumulationCm in 0.0..1000.0) { "Snow accumulation must be between 0 and 1000 cm." }
            val clampedDuration = durationMinutes.coerceIn(0L, 10080L)
            val docRef = db.collection("users").document(uid).collection("snow_records").document()
            docPath = docRef.path
            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("locationName", locationName.trim().take(120).ifBlank { DEFAULT_SOPORE_LOCATION })
                put("accumulationCm", accumulationCm)
                put("intensity", intensity.name)
                put("dateKey", dateKey.trim().take(20))
                put("snowfallStartLabel", snowfallStartLabel?.trim()?.take(40)?.ifBlank { null })
                put("durationMinutes", clampedDuration)
                put("notes", notes?.trim()?.take(500)?.ifBlank { null })
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSnowRecord(recordId: String): Result<Unit> {
        var docPath = "users/unauthenticated/snow_records/$recordId"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank()) { "Record ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("snow_records").document(recordId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserSettings(settings: UserSettings): Result<Unit> {
        var docPath = "users/unauthenticated/settings/$USER_PREFERENCES_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("settings").document(USER_PREFERENCES_DOC_ID)
            docPath = docRef.path
            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("selectedLocation", settings.selectedLocation.trim().take(120).ifBlank { DEFAULT_SOPORE_LOCATION })
                put("themeMode", ThemePreference.fromRaw(settings.themeMode).name)
                put("alarmEnabled", settings.alarmEnabled)
                put("minIntensity", settings.parsedMinIntensity.takeIf { it.rank >= 1 }?.name ?: SnowIntensity.LIGHT.name)
                put("notificationSound", NotificationSoundOption.fromRaw(settings.notificationSound).name)
                put("snowStartAlert", settings.snowStartAlert)
                put("manualOverrideAlert", settings.manualOverrideAlert)
                put("lastAlertedEventKey", settings.lastAlertedEventKey?.trim()?.take(120))
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        expectedUid: String,
        op: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    private fun defaultSettings(userId: String) = UserSettings(
        id = USER_PREFERENCES_DOC_ID,
        userId = userId,
        selectedLocation = DEFAULT_SOPORE_LOCATION,
        themeMode = ThemePreference.DARK.name,
        alarmEnabled = false,
        minIntensity = SnowIntensity.LIGHT.name,
        notificationSound = NotificationSoundOption.DEFAULT.name,
        snowStartAlert = true,
        manualOverrideAlert = true,
        lastAlertedEventKey = "",
    )
}
