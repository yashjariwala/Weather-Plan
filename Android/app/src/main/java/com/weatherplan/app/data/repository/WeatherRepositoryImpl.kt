package com.weatherplan.app.data.repository

import com.weatherplan.app.data.local.ForecastBundle
import com.weatherplan.app.data.local.ForecastCache
import com.weatherplan.app.data.mapper.toDailyWeatherList
import com.weatherplan.app.data.mapper.withAirQuality
import com.weatherplan.app.data.mapper.toDomainLocations
import com.weatherplan.app.data.mapper.withWaves
import com.weatherplan.app.data.remote.api.AirQualityApi
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.api.MarineApi
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.domain.model.DataError
import com.weatherplan.app.domain.model.Forecast
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.cancellation.CancellationException

class WeatherRepositoryImpl(
    private val geoLocationApi: GeoLocationApi,
    private val forecastApi: ForecastApi,
    private val marineApi: MarineApi,
    private val airQualityApi: AirQualityApi,
    private val forecastCache: ForecastCache,
    private val now: () -> Long = System::currentTimeMillis,
    private val language: () -> String = { Locale.getDefault().language }   // e.g. "de" → "München"
) : WeatherRepository {
    override suspend fun searchCities(query: String): Result<List<CityLocation>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        return try {
            Result.success(geoLocationApi.searchCities(trimmed, language = language()).results.toDomainLocations())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e.toDataError())
        }
    }

    override suspend fun getDailyForecast(
        latitude: Double,
        longitude: Double,
        timeZone: String
    ): Result<Forecast> {
        return try {
            // The three calls are independent, so run them at the same time. Only the
            // weather is required: waves and air quality are extras that may be missing.
            val bundle = coroutineScope {
                val weather = async {
                    forecastApi.getDailyForecast(latitude = latitude, longitude = longitude, timezone = timeZone)
                }
                val waves = async { orNull { marineApi.getDailyWaves(latitude = latitude, longitude = longitude, timezone = timeZone) } }
                val air = async { orNull { airQualityApi.getHourlyAirQuality(latitude = latitude, longitude = longitude, timezone = timeZone) } }
                ForecastBundle(weather.await(), waves.await(), air.await())
            }
            val days = bundle.toDays()
            if (days.none { it.isComplete }) {
                // A reply with nothing we can rank must not replace a good saved forecast.
                return Result.success(cachedForecast(latitude, longitude) ?: Forecast(days))
            }
            forecastCache.save(latitude, longitude, bundle.copy(savedAtMillis = now()))   // waves and air quality too
            Result.success(Forecast(days))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cachedForecast(latitude, longitude)?.let { Result.success(it) } ?: Result.failure(e.toDataError())
        }
    }

    /**
     * The last saved forecast for this place if it is recent enough, keeping only today and
     * later so old days never show as upcoming.
     */
    private suspend fun cachedForecast(latitude: Double, longitude: Double): Forecast? {
        val cached = forecastCache.load(latitude, longitude)
            ?.takeIf { now() - it.savedAtMillis <= MAX_CACHE_AGE_MILLIS } ?: return null
        val days = cached.toDays()
        return if (days.isEmpty()) null else Forecast(days, cachedAtMillis = cached.savedAtMillis)
    }

    private companion object {
        /** Older forecasts are too unreliable to show, even offline. */
        const val MAX_CACHE_AGE_MILLIS = 48L * 60 * 60 * 1000

        /** A slow wave or air-quality API shouldn't hold up the forecast for longer than this. */
        const val OPTIONAL_TIMEOUT_MILLIS = 3_000L
    }

    /**
     * One mapping path for fresh and cached data. Drops days before today in the city's time
     * zone: old cached days, and the API itself returns yesterday for a while after midnight.
     */
    private fun ForecastBundle.toDays(): List<WeatherData> {
        val today = forecast.today()
        return forecast.toDailyWeatherList()
            .filter { it.date >= today }   // ISO dates sort as text
            .withWaves(marine)
            .withAirQuality(airQuality)
    }

    /**
     * For optional data: a failure, or no answer within [OPTIONAL_TIMEOUT_MILLIS], becomes `null`
     * instead of failing or holding up the whole forecast.
     */
    private suspend fun <T> orNull(call: suspend () -> T): T? =
        try {
            withTimeoutOrNull(OPTIONAL_TIMEOUT_MILLIS) { call() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    /** Today's date in the forecast's own timezone, since its dates are local to the city. */
    private fun ForecastResponseDto.today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = timezone?.let { TimeZone.getTimeZone(it) } ?: TimeZone.getDefault()
        }.format(Date(now()))

    private fun Exception.toDataError(): DataError = when (this) {
        is IOException -> DataError.NoConnection(this)          // offline, DNS, timeout
        is HttpException, is SerializationException -> DataError.Server(this) // bad status or body
        else -> DataError.Unknown(this)
    }
}
