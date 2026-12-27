package com.example.data.repository

import com.example.data.model.ApiSearchLocation
import com.example.data.model.DEFAULT_SOPORE_LOCATION
import com.example.data.model.DailyPoint
import com.example.data.model.HourlyPoint
import com.example.data.model.MapStationReading
import com.example.data.model.SnowIntensity
import com.example.data.model.WeatherApiCurrentResponse
import com.example.data.model.WeatherApiForecastResponse
import com.example.data.model.WeatherConditionType
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.WeatherApiClient
import com.example.data.remote.WeatherApiConfig
import com.example.data.remote.WeatherApiService
import com.example.data.remote.WeatherErrorMapper
import com.example.data.remote.WeatherServiceError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

class WeatherRepository(
    private val api: WeatherApiService = WeatherApiClient.service,
    private val isApiKeyConfiguredProvider: () -> Boolean = { WeatherApiConfig.isConfigured() },
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class CachedForecast(
        val snapshot: WeatherSnapshot,
        val cachedAtMs: Long,
    )

    private val forecastCache = ConcurrentHashMap<String, CachedForecast>()

    fun isApiKeyConfigured(): Boolean = isApiKeyConfiguredProvider()

    fun getCachedForecast(query: String): WeatherSnapshot? {
        val key = normalizeQueryKey(query)
        return forecastCache[key]?.snapshot
    }

    fun clearCache() {
        forecastCache.clear()
    }

    suspend fun fetchCurrentWeather(query: String): Result<WeatherSnapshot> {
        val resolvedQuery = resolveQuery(query)
        if (!isApiKeyConfigured()) {
            return Result.failure(WeatherServiceError.MissingApiKey())
        }
        return try {
            val response = api.getCurrentWeather(query = resolvedQuery)
            Result.success(response.toCurrentSnapshot())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(WeatherErrorMapper.map(e, resolvedQuery))
        }
    }

    suspend fun fetchForecast(
        query: String,
        forceRefresh: Boolean = false,
    ): Result<WeatherSnapshot> {
        val resolvedQuery = resolveQuery(query)
        val cacheKey = normalizeQueryKey(resolvedQuery)

        if (!forceRefresh) {
            val cached = forecastCache[cacheKey]
            if (cached != null && (clockMs() - cached.cachedAtMs) < cacheTtlMs) {
                return Result.success(cached.snapshot)
            }
        }

        if (!isApiKeyConfigured()) {
            return Result.failure(WeatherServiceError.MissingApiKey())
        }

        return try {
            val response = api.getForecast(
                query = resolvedQuery,
                days = FORECAST_DAYS,
            )
            val snapshot = response.toDomainSnapshot()
            forecastCache[cacheKey] = CachedForecast(snapshot = snapshot, cachedAtMs = clockMs())
            Result.success(snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(WeatherErrorMapper.map(e, resolvedQuery))
        }
    }

    suspend fun searchLocations(query: String): Result<List<ApiSearchLocation>> {
        if (!isApiKeyConfigured()) {
            return Result.failure(WeatherServiceError.MissingApiKey())
        }
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            return Result.success(emptyList())
        }
        return try {
            val results = api.searchLocations(query = trimmed)
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(WeatherErrorMapper.map(e, trimmed))
        }
    }

    suspend fun fetchKashmirStations(activeQuery: String): Result<List<MapStationReading>> {
        if (!isApiKeyConfigured()) {
            return Result.failure(WeatherServiceError.MissingApiKey())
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
                            val r = api.getForecast(query = q, days = 1, alerts = "no")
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
                Result.failure(
                    WeatherServiceError.Unexpected("Unable to reach any regional weather stations right now.")
                )
            } else {
                Result.success(readings)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(WeatherErrorMapper.map(e, activeQuery))
        }
    }

    private fun resolveQuery(query: String): String =
        query.trim().ifBlank { DEFAULT_SOPORE_LOCATION }

    private fun normalizeQueryKey(query: String): String =
        resolveQuery(query).lowercase(Locale.US)

    private fun WeatherApiCurrentResponse.toCurrentSnapshot(): WeatherSnapshot {
        val condType = WeatherConditionType.fromWeatherApiCondition(
            current.condition.code,
            current.condition.text,
        )
        val intensity = SnowIntensity.fromWeatherApiCondition(
            current.condition.code,
            current.condition.text,
            current.precipMm,
        )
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
            todayForecastSnowCm = 0.0,
            todayChanceOfSnow = 0,
            todayMaxTempC = current.tempC,
            todayMinTempC = current.tempC,
            hourlyForecast = emptyList(),
            dailyForecast = emptyList(),
            alerts = emptyList(),
        )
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

        val currentHourEpochMs = parseWeatherHourFloorMs(location.localtime)
        val allHours = days.flatMap { it.hour }
        val filteredHours = if (currentHourEpochMs != null) {
            allHours.filter { hr ->
                val hrEpoch = parseWeatherHourFloorMs(hr.time)
                hrEpoch == null || hrEpoch >= currentHourEpochMs
            }
        } else {
            allHours
        }

        val upcomingHours = (if (filteredHours.isNotEmpty()) filteredHours else allHours)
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

        val dailyList = days.take(FORECAST_DAYS).mapIndexed { idx, day ->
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
                it.headline.orEmpty().ifBlank { it.event.orEmpty() }.ifBlank { null }
            },
        )
    }

    /**
     * WeatherAPI returns localtime as "yyyy-MM-dd H:mm" (single-digit hours unpadded)
     * and forecast hour.time as "yyyy-MM-dd HH:mm". Compare floored hour timestamps.
     */
    private fun parseWeatherHourFloorMs(rawDateTime: String): Long? {
        val trimmed = rawDateTime.trim()
        if (trimmed.isBlank()) return null
        val pattern = "yyyy-MM-dd H:mm"
        return try {
            val formatter = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = true
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = formatter.parse(trimmed) ?: return null
            val millis = parsed.time
            millis - (millis % 3_600_000L)
        } catch (_: Exception) {
            null
        }
    }

    private fun formatDayName(dateStr: String): String = try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("EEE", Locale.US)
        val d = inFmt.parse(dateStr)
        if (d != null) outFmt.format(d) else dateStr
    } catch (_: Exception) {
        dateStr
    }

    companion object {
        const val FORECAST_DAYS = 7
        const val DEFAULT_CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutes
    }
}
