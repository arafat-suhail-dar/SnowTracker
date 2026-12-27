package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WeatherApiCurrentResponse(
    @Json(name = "location") val location: ApiLocation,
    @Json(name = "current") val current: ApiCurrent,
)

@JsonClass(generateAdapter = true)
data class WeatherApiForecastResponse(
    @Json(name = "location") val location: ApiLocation,
    @Json(name = "current") val current: ApiCurrent,
    @Json(name = "forecast") val forecast: ApiForecast? = null,
    @Json(name = "alerts") val alerts: ApiAlertsWrapper? = null,
)

@JsonClass(generateAdapter = true)
data class ApiLocation(
    @Json(name = "name") val name: String,
    @Json(name = "region") val region: String = "",
    @Json(name = "country") val country: String = "",
    @Json(name = "lat") val lat: Double = 0.0,
    @Json(name = "lon") val lon: Double = 0.0,
    @Json(name = "localtime") val localtime: String = "",
)

@JsonClass(generateAdapter = true)
data class ApiCondition(
    @Json(name = "text") val text: String = "",
    @Json(name = "icon") val icon: String = "",
    @Json(name = "code") val code: Int = 1000,
)

@JsonClass(generateAdapter = true)
data class ApiCurrent(
    @Json(name = "last_updated") val lastUpdated: String = "",
    @Json(name = "temp_c") val tempC: Double = 0.0,
    @Json(name = "feelslike_c") val feelsLikeC: Double = 0.0,
    @Json(name = "is_day") val isDay: Int = 1,
    @Json(name = "condition") val condition: ApiCondition = ApiCondition(),
    @Json(name = "wind_kph") val windKph: Double = 0.0,
    @Json(name = "wind_dir") val windDir: String = "",
    @Json(name = "pressure_mb") val pressureMb: Double = 0.0,
    @Json(name = "precip_mm") val precipMm: Double = 0.0,
    @Json(name = "humidity") val humidity: Int = 0,
    @Json(name = "cloud") val cloud: Int = 0,
    @Json(name = "vis_km") val visKm: Double = 0.0,
    @Json(name = "uv") val uv: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class ApiForecast(
    @Json(name = "forecastday") val forecastDay: List<ApiForecastDay> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ApiForecastDay(
    @Json(name = "date") val date: String,
    @Json(name = "day") val day: ApiDaySummary,
    @Json(name = "hour") val hour: List<ApiHour> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ApiDaySummary(
    @Json(name = "maxtemp_c") val maxTempC: Double = 0.0,
    @Json(name = "mintemp_c") val minTempC: Double = 0.0,
    @Json(name = "totalprecip_mm") val totalPrecipMm: Double = 0.0,
    @Json(name = "totalsnow_cm") val totalSnowCm: Double = 0.0,
    @Json(name = "daily_chance_of_rain") val chanceOfRain: Int = 0,
    @Json(name = "daily_chance_of_snow") val chanceOfSnow: Int = 0,
    @Json(name = "avghumidity") val avgHumidity: Int = 0,
    @Json(name = "maxwind_kph") val maxWindKph: Double = 0.0,
    @Json(name = "condition") val condition: ApiCondition = ApiCondition(),
)

@JsonClass(generateAdapter = true)
data class ApiHour(
    @Json(name = "time") val time: String,
    @Json(name = "temp_c") val tempC: Double = 0.0,
    @Json(name = "condition") val condition: ApiCondition = ApiCondition(),
    @Json(name = "precip_mm") val precipMm: Double = 0.0,
    @Json(name = "snow_cm") val snowCm: Double = 0.0,
    @Json(name = "chance_of_rain") val chanceOfRain: Int = 0,
    @Json(name = "chance_of_snow") val chanceOfSnow: Int = 0,
    @Json(name = "wind_kph") val windKph: Double = 0.0,
    @Json(name = "humidity") val humidity: Int = 0,
)

@JsonClass(generateAdapter = true)
data class ApiAlertsWrapper(
    @Json(name = "alert") val alert: List<ApiAlert> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ApiAlert(
    @Json(name = "headline") val headline: String? = null,
    @Json(name = "event") val event: String? = null,
    @Json(name = "desc") val desc: String? = null,
)

@JsonClass(generateAdapter = true)
data class ApiSearchLocation(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "name") val name: String,
    @Json(name = "region") val region: String = "",
    @Json(name = "country") val country: String = "",
    @Json(name = "lat") val lat: Double = 0.0,
    @Json(name = "lon") val lon: Double = 0.0,
) {
    fun displayLabel(): String = buildList {
        add(name)
        if (region.isNotBlank()) add(region)
        if (country.isNotBlank()) add(country)
    }.joinToString(", ")
}

// Clean UI domain snapshots
data class WeatherSnapshot(
    val locationName: String,
    val region: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val localTime: String,
    val observedUpdatedAt: String,
    val tempC: Double,
    val feelsLikeC: Double,
    val conditionText: String,
    val conditionCode: Int,
    val conditionType: WeatherConditionType,
    val snowfallIntensity: SnowIntensity,
    val humidityPercent: Int,
    val windKph: Double,
    val windDir: String,
    val visibilityKm: Double,
    val pressureMb: Double,
    val precipMm: Double,
    val cloudCoverPercent: Int,
    val uvIndex: Double,
    val todayForecastSnowCm: Double,
    val todayChanceOfSnow: Int,
    val todayMaxTempC: Double,
    val todayMinTempC: Double,
    val hourlyForecast: List<HourlyPoint>,
    val dailyForecast: List<DailyPoint>,
    val alerts: List<String>,
) {
    val fullLocationLabel: String
        get() = buildList {
            add(locationName)
            if (region.isNotBlank()) add(region)
            if (country.isNotBlank()) add(country)
        }.joinToString(", ")

    val isObservedSnowing: Boolean
        get() = conditionType == WeatherConditionType.SNOWING ||
            conditionType == WeatherConditionType.HEAVY_SNOW
}

data class HourlyPoint(
    val timeLabel: String,
    val fullTime: String,
    val tempC: Double,
    val conditionText: String,
    val conditionType: WeatherConditionType,
    val chanceOfSnow: Int,
    val chanceOfRain: Int,
    val snowCm: Double,
    val precipMm: Double,
)

data class DailyPoint(
    val date: String,
    val dayLabel: String,
    val minTempC: Double,
    val maxTempC: Double,
    val conditionText: String,
    val conditionType: WeatherConditionType,
    val chanceOfSnow: Int,
    val chanceOfRain: Int,
    val totalSnowCm: Double,
    val totalPrecipMm: Double,
)

data class MapStationReading(
    val id: String,
    val query: String,
    val displayName: String,
    val lat: Double,
    val lon: Double,
    val tempC: Double,
    val conditionText: String,
    val conditionType: WeatherConditionType,
    val precipMm: Double,
    val forecastSnowCm: Double,
    val chanceOfSnow: Int,
    val windKph: Double,
    val humidityPercent: Int,
    val observedUpdatedAt: String,
)
