package com.weatherplan.app.data.repository

import com.weatherplan.app.data.local.ForecastCache
import com.weatherplan.app.data.mapper.toDailyWeatherList
import com.weatherplan.app.data.mapper.toDomainLocations
import com.weatherplan.app.data.mapper.withWaves
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.api.MarineApi
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.MarineResponseDto
import com.weatherplan.app.domain.model.DataError
import com.weatherplan.app.domain.model.Forecast
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    private val forecastCache: ForecastCache,
    private val now: () -> Long = System::currentTimeMillis
) : WeatherRepository {
    override suspend fun searchCities(query: String): Result<List<CityLocation>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        return try {
            Result.success(geoLocationApi.searchCities(trimmed).results.toDomainLocations())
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
            // Weather and waves are independent, so fetch them at the same time.
            val (response, marine) = coroutineScope {
                val weather = async {
                    forecastApi.getDailyForecast(latitude = latitude, longitude = longitude, timezone = timeZone)
                }
                val waves = async { fetchWavesOrNull(latitude, longitude, timeZone) }
                weather.await() to waves.await()
            }
            forecastCache.save(latitude, longitude, response)
            Result.success(Forecast(response.toDailyWeatherList().withWaves(marine)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or API down: fall back to the last saved forecast for this place,
            // keeping only today and later so old days never show up as upcoming.
            val cachedDays = forecastCache.load(latitude, longitude)?.let { cached ->
                val today = cached.today()
                cached.toDailyWeatherList().filter { it.date >= today } // ISO dates sort as text
            }
            if (!cachedDays.isNullOrEmpty()) {
                Result.success(Forecast(cachedDays, isFromCache = true))
            } else {
                Result.failure(e.toDataError())
            }
        }

    }

    /** Waves are a bonus: if the Marine API fails, the forecast should still load. */
    private suspend fun fetchWavesOrNull(latitude: Double, longitude: Double, timeZone: String): MarineResponseDto? =
        try {
            marineApi.getDailyWaves(latitude = latitude, longitude = longitude, timezone = timeZone)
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
