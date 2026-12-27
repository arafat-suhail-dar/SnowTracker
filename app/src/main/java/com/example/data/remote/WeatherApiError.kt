package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.json.JSONException
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@JsonClass(generateAdapter = true)
data class WeatherApiErrorEnvelope(
    @Json(name = "error") val error: WeatherApiErrorBody? = null,
)

@JsonClass(generateAdapter = true)
data class WeatherApiErrorBody(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "message") val message: String = "",
)

sealed class WeatherServiceError(
    override val message: String,
    val title: String,
    val isRetryable: Boolean,
    val httpCode: Int? = null,
    val apiErrorCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {

    class MissingApiKey : WeatherServiceError(
        message = "WEATHER_API_KEY is missing or invalid. Enter only your WeatherAPI.com key (no curl command, URL, quotes, or &q) in the Secrets panel in AI Studio.",
        title = "WeatherAPI Key Required",
        isRetryable = false,
    )

    class InvalidApiKey(
        apiMessage: String? = null,
        httpCode: Int? = 401,
        apiErrorCode: Int? = 2006,
        cause: Throwable? = null,
    ) : WeatherServiceError(
        message = apiMessage?.takeIf { it.isNotBlank() }
            ?: "WeatherAPI rejected your API key. Verify WEATHER_API_KEY in AI Studio Secrets.",
        title = "Invalid API Key",
        isRetryable = false,
        httpCode = httpCode,
        apiErrorCode = apiErrorCode,
        cause = cause,
    )

    class QuotaExceeded(
        apiMessage: String? = null,
        httpCode: Int? = 403,
        apiErrorCode: Int? = 2007,
        cause: Throwable? = null,
    ) : WeatherServiceError(
        message = apiMessage?.takeIf { it.isNotBlank() }
            ?: "WeatherAPI monthly call quota exceeded. Please check your WeatherAPI.com plan.",
        title = "API Quota Reached",
        isRetryable = false,
        httpCode = httpCode,
        apiErrorCode = apiErrorCode,
        cause = cause,
    )

    class LocationNotFound(
        query: String? = null,
        apiMessage: String? = null,
        httpCode: Int? = 400,
        apiErrorCode: Int? = 1006,
        cause: Throwable? = null,
    ) : WeatherServiceError(
        message = apiMessage?.takeIf { it.isNotBlank() }
            ?: if (!query.isNullOrBlank()) "No matching location found for \"$query\"." else "No matching location found.",
        title = "Location Not Found",
        isRetryable = false,
        httpCode = httpCode,
        apiErrorCode = apiErrorCode,
        cause = cause,
    )

    class NetworkUnavailable(cause: Throwable? = null) : WeatherServiceError(
        message = "No internet connection or WeatherAPI.com is unreachable. Check your connection and retry.",
        title = "Offline",
        isRetryable = true,
        cause = cause,
    )

    class Timeout(cause: Throwable? = null) : WeatherServiceError(
        message = "The request to WeatherAPI.com timed out. Please try again.",
        title = "Request Timed Out",
        isRetryable = true,
        cause = cause,
    )

    class ServerUnavailable(httpCode: Int?, cause: Throwable? = null) : WeatherServiceError(
        message = "WeatherAPI.com is temporarily unavailable (HTTP ${httpCode ?: 500}). Please retry shortly.",
        title = "Service Unavailable",
        isRetryable = true,
        httpCode = httpCode,
        cause = cause,
    )

    class Unexpected(
        message: String,
        httpCode: Int? = null,
        apiErrorCode: Int? = null,
        cause: Throwable? = null,
    ) : WeatherServiceError(
        message = message,
        title = "Live Weather Unavailable",
        isRetryable = true,
        httpCode = httpCode,
        apiErrorCode = apiErrorCode,
        cause = cause,
    )
}

object WeatherErrorMapper {
    private val errorAdapter by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
            .adapter(WeatherApiErrorEnvelope::class.java)
    }

    fun map(throwable: Throwable, query: String? = null): WeatherServiceError {
        if (throwable is WeatherServiceError) return throwable
        return when (throwable) {
            is SocketTimeoutException -> WeatherServiceError.Timeout(throwable)
            is UnknownHostException, is ConnectException -> WeatherServiceError.NetworkUnavailable(throwable)
            is HttpException -> mapHttpException(throwable, query)
            is IOException -> WeatherServiceError.NetworkUnavailable(throwable)
            is JSONException -> WeatherServiceError.Unexpected(
                message = "Received malformed weather data from server.",
                cause = throwable,
            )
            else -> WeatherServiceError.Unexpected(
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to load live weather from WeatherAPI.com.",
                cause = throwable,
            )
        }
    }

    private fun mapHttpException(exception: HttpException, query: String?): WeatherServiceError {
        val statusCode = exception.code()
        val rawBody = try {
            exception.response()?.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        val parsed = rawBody?.let {
            try {
                errorAdapter.fromJson(it)?.error
            } catch (_: Exception) {
                null
            }
        }
        val apiCode = parsed?.code
        val apiMsg = parsed?.message?.takeIf { it.isNotBlank() }

        return when {
            apiCode == 1002 || apiCode == 2006 || apiCode == 2008 || statusCode == 401 ->
                WeatherServiceError.InvalidApiKey(
                    apiMessage = apiMsg,
                    httpCode = statusCode,
                    apiErrorCode = apiCode,
                    cause = exception,
                )

            apiCode == 2007 || statusCode == 429 ->
                WeatherServiceError.QuotaExceeded(
                    apiMessage = apiMsg,
                    httpCode = statusCode,
                    apiErrorCode = apiCode,
                    cause = exception,
                )

            apiCode == 1006 ->
                WeatherServiceError.LocationNotFound(
                    query = query,
                    apiMessage = apiMsg,
                    httpCode = statusCode,
                    apiErrorCode = apiCode,
                    cause = exception,
                )

            statusCode in 500..599 || apiCode == 9999 ->
                WeatherServiceError.ServerUnavailable(httpCode = statusCode, cause = exception)

            else -> WeatherServiceError.Unexpected(
                message = apiMsg ?: "WeatherAPI request failed (HTTP $statusCode).",
                httpCode = statusCode,
                apiErrorCode = apiCode,
                cause = exception,
            )
        }
    }
}
