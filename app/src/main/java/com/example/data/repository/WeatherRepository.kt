package com.example.data.repository

import com.example.BuildConfig
import com.example.data.model.ApiSearchLocation
import com.example.data.model.DailyPoint
import com.example.data.model.HourlyPoint
import com.example.data.model.MapStationReading
import com.example.data.model.SnowIntensity
import com.example.data.model.WeatherApiForecastResponse
import com.example.data.model.WeatherConditionType
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.WeatherApiClient
import com.example.data.remote.WeatherApiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.text.SimpleDateFormat
import java.util.Locale

class MissingWeatherApiKeyException : IllegalStateException(
    "WEATHER_API_KEY is not configured. Add it in the Secrets panel in AI Studio to load live WeatherAPI.com data."
)

class WeatherRepository(
    private val api: WeatherApiService = WeatherApiClient.service,
) {
    private val apiKey: String
        get() = BuildConfig.WEATHER_API_KEY.trim()

    fun isApiKeyConfigured(): Boolean =
        apiKey.isNotBlank() && apiKey != "MY_WEATHER_API_KEY"

    suspend fun fetchForecast(query: String): Result<WeatherSnapshot> {
        if (!isApiKeyConfigured()) {
            return Result.failure(MissingWeatherApiKeyException())
        }
        return try {
            val response = api.getForecast(
                apiKey = apiKey,
                query = query.trim().ifBlank { "Sopore, Jammu and Kashmir, India" },
                days = 7,
            )
            Result.success(response.toDomainSnapshot())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchLocations(query: String): Result<List<ApiSearchLocation>> {
        if (!isApiKeyConfigured()) {
            return Result.failure(MissingWeatherApiKeyException())
        }
        if (query.trim().length < 2) {
            return Result.success(emptyList())
        }
        return try {
            val results = api.searchLocations(apiKey = apiKey, query = query.trim())
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchKashmirStations(activeQuery: String): Result<List<MapStationReading>> {
        if (!isApiKeyConfigured()) {
            return Result.failure(MissingWeatherApiKeyException())
        }
        val baseStations = listOf(
            "Sopore, Jammu and Kashmir, India",
            "Srinagar, Jammu and Kashmir, India",
            "Baramulla, Jammu and Kashmir, India",
            "Gulmarg, Jammu and Kashmir, India",
            "Handwara, Jammu and Kashmir, India",
            "Kupwara, Jammu and Kashmir, India",
        )
        val queries = buildList {
            val trimmed = activeQuery.trim()
            if (trimmed.isNotBlank() && baseStations.none { it.equals(trimmed, ignoreCase = true) }) {
                add(trimmed)
            }
            addAll(baseStations)
        }
        return try {
            val readings = coroutineScope {
                queries.map { q ->
                    async {
                        try {
                            val r = api.getForecast(apiKey = apiKey, query = q, days = 1, alerts = "no")
                            val firstDay = r.forecast?.forecastDay?.firstOrNull()?.day
                            MapStationReading(
                                id = "${r.location.name}_${r.location.lat}_${r.location.lon}",
                                query = q,
                                displayName = r.location.name,
                                lat = r.location.lat,
                                lon = r.location.lon,
                                tempC = r.current.tempC,
                                conditionText = r.current.condition.text,
                                conditionType = WeatherConditionType.fromWeatherApiCondition(
                                    r.current.condition.code,
                                    r.current.condition.text,
                                ),
                                precipMm = r.current.precipMm,
                                forecastSnowCm = firstDay?.totalSnowCm ?: 0.0,
                                chanceOfSnow = firstDay?.chanceOfSnow ?: 0,
                                windKph = r.current.windKph,
                                humidityPercent = r.current.humidity,
                                observedUpdatedAt = r.current.lastUpdated,
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            if (readings.isEmpty()) {
                Result.failure(IllegalStateException("Unable to reach weather stations right now."))
            } else {
                Result.success(readings)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun WeatherApiForecastResponse.toDomainSnapshot(): WeatherSnapshot {
        val condType = WeatherConditionType.fromWeatherApiCondition(
            current.condition.code,
            current.condition.text,
        )
        val intensity = SnowIntensity.fromWeatherApiCondition(
            current.condition.code,
            current.condition.text,
            current.precipMm,
        )
        val days = forecast?.forecastDay.orEmpty()
        val today = days.firstOrNull()
        val localHourPrefix = location.localtime.take(13) // "yyyy-MM-dd HH"

        val upcomingHours = days.flatMap { it.hour }
            .filter { hr -> hr.time >= localHourPrefix }
            .take(24)
            .map { hr ->
                HourlyPoint(
                    timeLabel = hr.time.substringAfter(" ", hr.time),
                    fullTime = hr.time,
                    tempC = hr.tempC,
                    conditionText = hr.condition.text,
                    conditionType = WeatherConditionType.fromWeatherApiCondition(
                        hr.condition.code,
                        hr.condition.text,
                    ),
                    chanceOfSnow = hr.chanceOfSnow,
                    chanceOfRain = hr.chanceOfRain,
                    snowCm = hr.snowCm,
                    precipMm = hr.precipMm,
                )
            }

        val dailyList = days.mapIndexed { idx, day ->
            DailyPoint(
                date = day.date,
                dayLabel = if (idx == 0) "Today" else formatDayName(day.date),
                minTempC = day.day.minTempC,
                maxTempC = day.day.maxTempC,
                conditionText = day.day.condition.text,
                conditionType = WeatherConditionType.fromWeatherApiCondition(
                    day.day.condition.code,
                    day.day.condition.text,
                ),
                chanceOfSnow = day.day.chanceOfSnow,
                chanceOfRain = day.day.chanceOfRain,
                totalSnowCm = day.day.totalSnowCm,
                totalPrecipMm = day.day.totalPrecipMm,
            )
        }

        return WeatherSnapshot(
            locationName = location.name,
            region = location.region,
            country = location.country,
            lat = location.lat,
            lon = location.lon,
            localTime = location.localtime,
            observedUpdatedAt = current.lastUpdated,
            tempC = current.tempC,
            feelsLikeC = current.feelsLikeC,
            conditionText = current.condition.text,
            conditionCode = current.condition.code,
            conditionType = condType,
            snowfallIntensity = intensity,
            humidityPercent = current.humidity,
            windKph = current.windKph,
            windDir = current.windDir,
            visibilityKm = current.visKm,
            pressureMb = current.pressureMb,
            precipMm = current.precipMm,
            cloudCoverPercent = current.cloud,
            uvIndex = current.uv,
            todayForecastSnowCm = today?.day?.totalSnowCm ?: 0.0,
            todayChanceOfSnow = today?.day?.chanceOfSnow ?: 0,
            todayMaxTempC = today?.day?.maxTempC ?: current.tempC,
            todayMinTempC = today?.day?.minTempC ?: current.tempC,
            hourlyForecast = upcomingHours,
            dailyForecast = dailyList,
            alerts = alerts?.alert.orEmpty().mapNotNull {
                it.headline.ifBlank { it.event }.ifBlank { null }
            },
        )
    }

    private fun formatDayName(dateStr: String): String = try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("EEE", Locale.US)
        val d = inFmt.parse(dateStr)
        if (d != null) outFmt.format(d) else dateStr
    } catch (_: Exception) {
        dateStr
    }
}
