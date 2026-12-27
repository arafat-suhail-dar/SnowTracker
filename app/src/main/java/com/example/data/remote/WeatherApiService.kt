package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.ApiSearchLocation
import com.example.data.model.WeatherApiCurrentResponse
import com.example.data.model.WeatherApiForecastResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface WeatherApiService {
    @GET("current.json")
    suspend fun getCurrentWeather(
        @Query("q") query: String,
        @Query("aqi") aqi: String = "no",
    ): WeatherApiCurrentResponse

    @GET("forecast.json")
    suspend fun getForecast(
        @Query("q") query: String,
        @Query("days") days: Int = 7,
        @Query("aqi") aqi: String = "no",
        @Query("alerts") alerts: String = "yes",
    ): WeatherApiForecastResponse

    @GET("search.json")
    suspend fun searchLocations(
        @Query("q") query: String,
    ): List<ApiSearchLocation>
}

object WeatherApiConfig {
    const val BASE_URL = "https://api.weatherapi.com/v1/"
    private const val PLACEHOLDER_KEY = "MY_WEATHER_API_KEY"

    fun sanitizedApiKey(raw: String = BuildConfig.WEATHER_API_KEY): String {
        val trimmed = raw.trim()
        // Reject placeholder, blank, or accidentally pasted curl/URL/query strings; never log raw values
        if (
            trimmed.isBlank() ||
            trimmed == PLACEHOLDER_KEY ||
            trimmed.contains("://") ||
            trimmed.contains('"') ||
            trimmed.contains('&') ||
            trimmed.any { it.isWhitespace() }
        ) {
            return ""
        }
        return trimmed
    }

    fun isConfigured(raw: String = BuildConfig.WEATHER_API_KEY): Boolean =
        sanitizedApiKey(raw).isNotBlank()
}

private class WeatherApiKeyInterceptor(
    private val apiKeyProvider: () -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val key = WeatherApiConfig.sanitizedApiKey(apiKeyProvider())
        if (key.isBlank()) {
            throw WeatherServiceError.MissingApiKey()
        }
        val original = chain.request()
        val authenticatedUrl = original.url.newBuilder()
            .setQueryParameter("key", key)
            .build()
        val request = original.newBuilder()
            .url(authenticatedUrl)
            .header("Accept", "application/json")
            .build()
        return chain.proceed(request)
    }
}

object WeatherApiClient {
    val service: WeatherApiService by lazy {
        createService()
    }

    fun createService(
        baseUrl: String = WeatherApiConfig.BASE_URL,
        apiKeyProvider: () -> String = { BuildConfig.WEATHER_API_KEY },
    ): WeatherApiService {
        val logging = HttpLoggingInterceptor().apply {
            // Never log URLs or query strings containing WEATHER_API_KEY
            level = HttpLoggingInterceptor.Level.NONE
        }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(WeatherApiKeyInterceptor(apiKeyProvider))
            .addInterceptor(logging)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WeatherApiService::class.java)
    }
}
