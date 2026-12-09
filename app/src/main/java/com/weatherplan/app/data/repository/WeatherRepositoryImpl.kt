package com.weatherplan.app.data.repository

import com.weatherplan.app.data.local.ForecastCache
import com.weatherplan.app.data.mapper.toDailyWeatherList
import com.weatherplan.app.data.mapper.toDomainLocations
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.DataError
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class WeatherRepositoryImpl(
    private val geoLocationApi: GeoLocationApi,
    private val forecastApi: ForecastApi,
    private val forecastCache: ForecastCache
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
    ): Result<List<WeatherData>> {
        return try {
            val response = forecastApi.getDailyForecast(
                latitude = latitude,
                longitude = longitude,
                timezone = timeZone
            )
            forecastCache.save(latitude, longitude, response)
            Result.success(response.toDailyWeatherList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or API down: fall back to the last saved forecast for this place.
            val cached = forecastCache.load(latitude, longitude)
            if (cached != null) Result.success(cached.toDailyWeatherList()) else Result.failure(e.toDataError())
        }

    }

    private fun Exception.toDataError(): DataError = when (this) {
        is IOException -> DataError.NoConnection(this)          // offline, DNS, timeout
        is HttpException, is SerializationException -> DataError.Server(this) // bad status or body
        else -> DataError.Unknown(this)
    }
}
