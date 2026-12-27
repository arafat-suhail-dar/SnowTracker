package com.example

import com.example.data.model.ApiAlert
import com.example.data.model.ApiAlertsWrapper
import com.example.data.model.ApiCondition
import com.example.data.model.ApiCurrent
import com.example.data.model.ApiDaySummary
import com.example.data.model.ApiForecast
import com.example.data.model.ApiForecastDay
import com.example.data.model.ApiHour
import com.example.data.model.ApiLocation
import com.example.data.model.ApiSearchLocation
import com.example.data.model.SnowIntensity
import com.example.data.model.WeatherApiCurrentResponse
import com.example.data.model.WeatherApiForecastResponse
import com.example.data.model.WeatherConditionType
import com.example.data.remote.WeatherApiConfig
import com.example.data.remote.WeatherApiService
import com.example.data.remote.WeatherErrorMapper
import com.example.data.remote.WeatherServiceError
import com.example.data.repository.WeatherRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class WeatherServiceModuleTest {

    private class FakeWeatherApiService(
        var currentProvider: (String) -> WeatherApiCurrentResponse = { buildCurrentResponse() },
        var forecastProvider: (String, Int) -> WeatherApiForecastResponse = { _, days -> buildForecastResponse(days) },
        var searchProvider: (String) -> List<ApiSearchLocation> = { emptyList() },
    ) : WeatherApiService {
        var currentCalls = 0
        var forecastCalls = 0
        var searchCalls = 0

        override suspend fun getCurrentWeather(query: String, aqi: String): WeatherApiCurrentResponse {
            currentCalls++
            return currentProvider(query)
        }

        override suspend fun getForecast(
            query: String,
            days: Int,
            aqi: String,
            alerts: String,
        ): WeatherApiForecastResponse {
            forecastCalls++
            return forecastProvider(query, days)
        }

        override suspend fun searchLocations(query: String): List<ApiSearchLocation> {
            searchCalls++
            return searchProvider(query)
        }
    }

    @Test
    fun sanitizedApiKey_rejectsBlankAndPlaceholder_andTrimsValidKey() {
        assertEquals("", WeatherApiConfig.sanitizedApiKey(""))
        assertEquals("", WeatherApiConfig.sanitizedApiKey("   "))
        assertEquals("", WeatherApiConfig.sanitizedApiKey("MY_WEATHER_API_KEY"))
        assertEquals("", WeatherApiConfig.sanitizedApiKey("  MY_WEATHER_API_KEY  "))
        assertEquals("", WeatherApiConfig.sanitizedApiKey("""curl "https://api.weatherapi.com/v1/forecast.json?key=sample&q=London""""))
        assertEquals("", WeatherApiConfig.sanitizedApiKey("sample123&q"))
        assertFalse(WeatherApiConfig.isConfigured("MY_WEATHER_API_KEY"))
        assertFalse(WeatherApiConfig.isConfigured("   "))
        assertFalse(WeatherApiConfig.isConfigured("""curl "https://api.weatherapi.com""""))

        assertEquals("abc123token", WeatherApiConfig.sanitizedApiKey("  abc123token \n"))
        assertTrue(WeatherApiConfig.isConfigured("abc123token"))
    }

    @Test
    fun fetchForecast_mapsCurrentRolling24HoursWithSingleDigitHour_and7Days() = runTest {
        val fakeApi = FakeWeatherApiService()
        val repository = WeatherRepository(
            api = fakeApi,
            isApiKeyConfiguredProvider = { true },
            clockMs = { 1_000L },
        )

        val result = repository.fetchForecast("Sopore, Jammu and Kashmir, India")

        assertTrue(result.isSuccess)
        val snapshot = result.getOrThrow()
        assertEquals("Sopore", snapshot.locationName)
        assertEquals(-2.5, snapshot.tempC, 0.001)
        assertEquals(WeatherConditionType.HEAVY_SNOW, snapshot.conditionType)
        assertEquals(SnowIntensity.HEAVY, snapshot.snowfallIntensity)
        assertEquals(7, snapshot.dailyForecast.size)
        assertEquals("Today", snapshot.dailyForecast.first().dayLabel)
        assertEquals(24, snapshot.hourlyForecast.size)
        // localtime is "2026-12-26 5:30" so 05:00 must be kept as first upcoming hour
        assertEquals("2026-12-26 05:00", snapshot.hourlyForecast.first().fullTime)
        assertEquals("05:00", snapshot.hourlyForecast.first().timeLabel)
        assertEquals(1, snapshot.alerts.size)
        assertEquals(1, fakeApi.forecastCalls)
    }

    @Test
    fun fetchForecast_andCurrentWeather_returnMissingApiKey_whenUnconfigured() = runTest {
        val fakeApi = FakeWeatherApiService()
        val repository = WeatherRepository(
            api = fakeApi,
            isApiKeyConfiguredProvider = { false },
        )

        val forecastResult = repository.fetchForecast("Sopore")
        val currentResult = repository.fetchCurrentWeather("Sopore")

        assertTrue(forecastResult.isFailure)
        assertTrue(forecastResult.exceptionOrNull() is WeatherServiceError.MissingApiKey)
        assertFalse((forecastResult.exceptionOrNull() as WeatherServiceError).isRetryable)

        assertTrue(currentResult.isFailure)
        assertTrue(currentResult.exceptionOrNull() is WeatherServiceError.MissingApiKey)
        assertEquals(0, fakeApi.forecastCalls)
        assertEquals(0, fakeApi.currentCalls)
    }

    @Test
    fun fetchCurrentWeather_hitsCurrentEndpoint_andMapsObservedSnowIntensity() = runTest {
        val fakeApi = FakeWeatherApiService(
            currentProvider = {
                buildCurrentResponse(
                    code = 1219,
                    text = "Moderate snow",
                    precipMm = 2.4,
                    tempC = -1.0,
                )
            },
        )
        val repository = WeatherRepository(
            api = fakeApi,
            isApiKeyConfiguredProvider = { true },
        )

        val result = repository.fetchCurrentWeather("Sopore")

        assertTrue(result.isSuccess)
        val snapshot = result.getOrThrow()
        assertEquals(1, fakeApi.currentCalls)
        assertEquals(0, fakeApi.forecastCalls)
        assertEquals("Sopore", snapshot.locationName)
        assertEquals(WeatherConditionType.SNOWING, snapshot.conditionType)
        assertEquals(SnowIntensity.MODERATE, snapshot.snowfallIntensity)
        assertTrue(snapshot.isObservedSnowing)
        assertTrue(snapshot.hourlyForecast.isEmpty())
        assertTrue(snapshot.dailyForecast.isEmpty())
    }

    @Test
    fun fetchForecast_usesTtlCache_refetchesAfterExpiry_andBypassesOnForceRefresh() = runTest {
        var nowMs = 10_000L
        val ttlMs = 5 * 60 * 1000L
        val fakeApi = FakeWeatherApiService()
        val repository = WeatherRepository(
            api = fakeApi,
            isApiKeyConfiguredProvider = { true },
            cacheTtlMs = ttlMs,
            clockMs = { nowMs },
        )

        assertNull(repository.getCachedForecast("Sopore"))

        // Initial fetch populates cache
        assertTrue(repository.fetchForecast("Sopore").isSuccess)
        assertEquals(1, fakeApi.forecastCalls)
        assertNotNull(repository.getCachedForecast("sopore"))

        // Within TTL returns cached data without network call
        nowMs += ttlMs - 1_000L
        assertTrue(repository.fetchForecast("sopore").isSuccess)
        assertEquals(1, fakeApi.forecastCalls)

        // forceRefresh bypasses valid cache
        assertTrue(repository.fetchForecast("Sopore", forceRefresh = true).isSuccess)
        assertEquals(2, fakeApi.forecastCalls)

        // Advance past TTL triggers new fetch
        nowMs += ttlMs + 1L
        assertTrue(repository.fetchForecast("Sopore").isSuccess)
        assertEquals(3, fakeApi.forecastCalls)
    }

    @Test
    fun errorMapper_mapsWeatherApiErrorsAndNetworkFailures() {
        val locationNotFound = WeatherErrorMapper.map(
            httpException(400, """{"error":{"code":1006,"message":"No matching location found."}}"""),
            query = "NowhereCity",
        )
        assertTrue(locationNotFound is WeatherServiceError.LocationNotFound)
        assertEquals(1006, locationNotFound.apiErrorCode)
        assertFalse(locationNotFound.isRetryable)

        val invalidKey = WeatherErrorMapper.map(
            httpException(401, """{"error":{"code":2006,"message":"API key is invalid."}}"""),
        )
        assertTrue(invalidKey is WeatherServiceError.InvalidApiKey)
        assertEquals(2006, invalidKey.apiErrorCode)
        assertFalse(invalidKey.isRetryable)

        val quotaExceeded = WeatherErrorMapper.map(
            httpException(403, """{"error":{"code":2007,"message":"API key has exceeded calls per month quota."}}"""),
        )
        assertTrue(quotaExceeded is WeatherServiceError.QuotaExceeded)
        assertEquals(2007, quotaExceeded.apiErrorCode)
        assertFalse(quotaExceeded.isRetryable)

        val serverError = WeatherErrorMapper.map(httpException(503, "Service Unavailable"))
        assertTrue(serverError is WeatherServiceError.ServerUnavailable)
        assertEquals(503, serverError.httpCode)
        assertTrue(serverError.isRetryable)

        val offline = WeatherErrorMapper.map(UnknownHostException("api.weatherapi.com"))
        assertTrue(offline is WeatherServiceError.NetworkUnavailable)
        assertTrue(offline.isRetryable)

        val timeout = WeatherErrorMapper.map(SocketTimeoutException("timeout"))
        assertTrue(timeout is WeatherServiceError.Timeout)
        assertTrue(timeout.isRetryable)
    }

    @Test
    fun fetchForecast_mapsThrownHttpExceptionIntoTypedError() = runTest {
        val fakeApi = FakeWeatherApiService(
            forecastProvider = { _, _ ->
                throw httpException(401, """{"error":{"code":2006,"message":"API key is invalid."}}""")
            },
        )
        val repository = WeatherRepository(
            api = fakeApi,
            isApiKeyConfiguredProvider = { true },
        )

        val result = repository.fetchForecast("Sopore")

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue(error is WeatherServiceError.InvalidApiKey)
        assertEquals("API key is invalid.", error?.message)
    }

    @Test
    fun forecastJson_deserializesWithNullableAlertFields() {
        val sampleJson = """
            {
              "location": {
                "name": "London",
                "region": "City of London, Greater London",
                "country": "United Kingdom",
                "lat": 51.5171,
                "lon": -0.1062,
                "localtime": "2026-12-27 12:55"
              },
              "current": {
                "last_updated": "2026-12-27 12:45",
                "temp_c": 6.2,
                "feelslike_c": 3.8,
                "is_day": 1,
                "condition": { "text": "Partly cloudy", "icon": "//cdn.weatherapi.com/weather/64x64/day/116.png", "code": 1003 },
                "wind_kph": 15.1,
                "wind_dir": "SW",
                "pressure_mb": 1012.0,
                "precip_mm": 0.0,
                "humidity": 81,
                "cloud": 50,
                "vis_km": 10.0,
                "uv": 1.0
              },
              "forecast": {
                "forecastday": [
                  {
                    "date": "2026-12-27",
                    "day": {
                      "maxtemp_c": 8.0,
                      "mintemp_c": 3.5,
                      "totalprecip_mm": 0.2,
                      "totalsnow_cm": 0.0,
                      "daily_chance_of_rain": 40,
                      "daily_chance_of_snow": 0,
                      "condition": { "text": "Partly cloudy", "code": 1003 }
                    },
                    "hour": [
                      {
                        "time": "2026-12-27 12:00",
                        "temp_c": 6.2,
                        "condition": { "text": "Partly cloudy", "code": 1003 },
                        "precip_mm": 0.0,
                        "snow_cm": 0.0,
                        "chance_of_rain": 10,
                        "chance_of_snow": 0
                      }
                    ]
                  }
                ]
              },
              "alerts": {
                "alert": [
                  { "headline": null, "event": "Frost Advisory", "desc": null }
                ]
              }
            }
        """.trimIndent()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(WeatherApiForecastResponse::class.java)
        val parsed = adapter.fromJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("London", parsed?.location?.name)
        assertEquals("Frost Advisory", parsed?.alerts?.alert?.firstOrNull()?.event)
        assertNull(parsed?.alerts?.alert?.firstOrNull()?.headline)
    }

    private fun httpException(code: Int, body: String): HttpException {
        val errorBody = body.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<String>(code, errorBody))
    }

    companion object {
        private fun buildCurrentResponse(
            code: Int = 1225,
            text: String = "Heavy snow",
            precipMm: Double = 6.2,
            tempC: Double = -2.5,
        ): WeatherApiCurrentResponse = WeatherApiCurrentResponse(
            location = ApiLocation(
                name = "Sopore",
                region = "Jammu and Kashmir",
                country = "India",
                lat = 34.30,
                lon = 74.47,
                localtime = "2026-12-26 5:30",
            ),
            current = ApiCurrent(
                lastUpdated = "2026-12-26 05:15",
                tempC = tempC,
                feelsLikeC = tempC - 3.0,
                condition = ApiCondition(text = text, code = code),
                windKph = 14.0,
                windDir = "NW",
                pressureMb = 1018.0,
                precipMm = precipMm,
                humidity = 88,
                cloud = 95,
                visKm = 2.0,
                uv = 0.0,
            ),
        )

        private fun buildForecastResponse(days: Int): WeatherApiForecastResponse {
            val baseDates = listOf(
                "2026-12-26",
                "2026-12-27",
                "2026-12-28",
                "2026-12-29",
                "2026-12-30",
                "2026-12-31",
                "2027-01-01",
            )
            val forecastDays = baseDates.take(days).mapIndexed { dayIndex, date ->
                val hours = (0..23).map { hour ->
                    val paddedHour = hour.toString().padStart(2, '0')
                    ApiHour(
                        time = "$date $paddedHour:00",
                        tempC = -3.0 + (hour % 6) * 0.5,
                        condition = ApiCondition(text = "Light snow", code = 1213),
                        precipMm = 0.8,
                        snowCm = 0.5,
                        chanceOfSnow = 70,
                    )
                }
                ApiForecastDay(
                    date = date,
                    day = ApiDaySummary(
                        maxTempC = 1.0 + dayIndex,
                        minTempC = -5.0 + dayIndex,
                        totalPrecipMm = 4.5,
                        totalSnowCm = 8.0,
                        chanceOfSnow = 85,
                        condition = ApiCondition(text = "Moderate snow", code = 1219),
                    ),
                    hour = hours,
                )
            }
            val current = buildCurrentResponse()
            return WeatherApiForecastResponse(
                location = current.location,
                current = current.current,
                forecast = ApiForecast(forecastDay = forecastDays),
                alerts = ApiAlertsWrapper(
                    alert = listOf(ApiAlert(headline = "Heavy snow advisory for Baramulla district")),
                ),
            )
        }
    }
}
