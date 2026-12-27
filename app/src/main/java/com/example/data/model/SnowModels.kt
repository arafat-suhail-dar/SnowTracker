package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WeatherMode(val label: String) {
    AUTOMATIC("AUTOMATIC"),
    MANUAL("MANUAL");

    companion object {
        fun fromRaw(raw: String?): WeatherMode =
            entries.firstOrNull { it.name == raw } ?: AUTOMATIC
    }
}

enum class WeatherConditionType(val displayName: String) {
    CLEAR("Clear Winter Sky"),
    NOT_SNOWING("Not Snowing"),
    CLOUDY("Cloudy"),
    RAINING("Rain"),
    SNOWING("Snowing"),
    HEAVY_SNOW("Heavy Snow");

    companion object {
        fun fromRaw(raw: String?): WeatherConditionType =
            entries.firstOrNull { it.name == raw } ?: CLEAR

        fun fromWeatherApiCondition(code: Int, text: String): WeatherConditionType {
            val lower = text.lowercase()
            return when {
                code in setOf(1222, 1225, 1258, 1282, 1117, 1114) ||
                    lower.contains("heavy snow") ||
                    lower.contains("blizzard") -> HEAVY_SNOW

                code in setOf(
                    1066, 1210, 1213, 1216, 1219, 1255, 1279,
                    1069, 1204, 1207, 1237, 1249, 1252, 1261, 1264,
                ) || lower.contains("snow") || lower.contains("sleet") || lower.contains("ice pellet") -> SNOWING

                code in setOf(
                    1063, 1150, 1153, 1168, 1171, 1180, 1183, 1186, 1189,
                    1192, 1195, 1198, 1201, 1240, 1243, 1246, 1273, 1276,
                ) || lower.contains("rain") || lower.contains("drizzle") -> RAINING

                code in setOf(1003, 1006, 1009, 1030, 1135, 1147) ||
                    lower.contains("cloud") || lower.contains("overcast") ||
                    lower.contains("mist") || lower.contains("fog") -> CLOUDY

                else -> CLEAR
            }
        }
    }
}

enum class SnowIntensity(val displayName: String, val rank: Int) {
    NONE("None", 0),
    LIGHT("Light", 1),
    MODERATE("Moderate", 2),
    HEAVY("Heavy", 3),
    BLIZZARD("Blizzard", 4);

    companion object {
        fun fromRaw(raw: String?): SnowIntensity =
            entries.firstOrNull { it.name == raw } ?: NONE

        fun fromWeatherApiCondition(code: Int, text: String, precipMm: Double): SnowIntensity {
            val lower = text.lowercase()
            val isSnow = WeatherConditionType.fromWeatherApiCondition(code, text) in
                setOf(WeatherConditionType.SNOWING, WeatherConditionType.HEAVY_SNOW)
            if (!isSnow) return NONE
            return when {
                lower.contains("blizzard") || code == 1117 -> BLIZZARD
                lower.contains("heavy snow") || code in setOf(1222, 1225, 1258, 1282) || precipMm >= 5.0 -> HEAVY
                lower.contains("moderate snow") || code in setOf(1216, 1219) || precipMm >= 1.5 -> MODERATE
                else -> LIGHT
            }
        }
    }
}

enum class ThemePreference(val displayName: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class NotificationSoundOption(val displayName: String, val subtitle: String) {
    DEFAULT("Default Alert", "System notification sound"),
    WINTER_CHIME("Winter Chime", "Crisp high notification ring"),
    GENTLE_FROST("Gentle Frost", "Soft subtle alert chime"),
    STORM_SIREN("Storm Alarm", "Urgent alarm ringtone");

    companion object {
        fun fromRaw(raw: String?): NotificationSoundOption =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

@Keep
@IgnoreExtraProperties
data class WeatherStatus(
    @DocumentId val id: String = "",
    val mode: String = WeatherMode.AUTOMATIC.name,
    val condition: String = WeatherConditionType.CLEAR.name,
    val snowfallIntensity: String = SnowIntensity.NONE.name,
    val snowAccumulationCm: Double = 0.0,
    val temperatureC: Double = 0.0,
    val locationName: String = DEFAULT_SOPORE_LOCATION,
    val snowfallStartTime: String? = null,
    val notes: String? = null,
    val updatedByEmail: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedMode: WeatherMode get() = WeatherMode.fromRaw(mode)
    val parsedCondition: WeatherConditionType get() = WeatherConditionType.fromRaw(condition)
    val parsedIntensity: SnowIntensity get() = SnowIntensity.fromRaw(snowfallIntensity)
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val locationName: String = DEFAULT_SOPORE_LOCATION,
    val dateLabel: String = "",
    val timeLabel: String = "",
    val accumulationCm: Double = 0.0,
    val intensity: String = SnowIntensity.NONE.name,
    val notes: String? = null,
    val photoUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedIntensity: SnowIntensity get() = SnowIntensity.fromRaw(intensity)
}

@Keep
@IgnoreExtraProperties
data class SnowRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val locationName: String = DEFAULT_SOPORE_LOCATION,
    val accumulationCm: Double = 0.0,
    val intensity: String = SnowIntensity.NONE.name,
    val dateKey: String = "",
    val snowfallStartLabel: String? = null,
    val durationMinutes: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedIntensity: SnowIntensity get() = SnowIntensity.fromRaw(intensity)
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val selectedLocation: String = DEFAULT_SOPORE_LOCATION,
    val themeMode: String = ThemePreference.DARK.name,
    val alarmEnabled: Boolean = false,
    val minIntensity: String = SnowIntensity.LIGHT.name,
    val notificationSound: String = NotificationSoundOption.DEFAULT.name,
    val snowStartAlert: Boolean = true,
    val manualOverrideAlert: Boolean = true,
    val lastAlertedEventKey: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedTheme: ThemePreference get() = ThemePreference.fromRaw(themeMode)
    val parsedMinIntensity: SnowIntensity get() = SnowIntensity.fromRaw(minIntensity)
    val parsedSound: NotificationSoundOption get() = NotificationSoundOption.fromRaw(notificationSound)
}

const val DEFAULT_SOPORE_LOCATION = "Sopore, Jammu and Kashmir, India"
const val WEATHER_STATUS_DOC_ID = "current"
const val USER_PREFERENCES_DOC_ID = "preferences"
