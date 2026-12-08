package com.weatherplan.app.data.repository

import com.weatherplan.app.data.mapper.toDailyWeatherList
import com.weatherplan.app.data.mapper.toDomainLocations
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlin.coroutines.cancellation.CancellationException

class WeatherRepositoryImpl(
    private val geoLocationApi: GeoLocationApi,
    private val forecastApi: ForecastApi
) : WeatherRepository {
    override suspend fun searchCities(query: String): Result<List<CityLocation>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        return try {
            Result.success(geoLocationApi.searchCities(trimmed).results.toDomainLocations())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getDailyForecast(
        latitude: Double,
        longitude: Double,
        timeZone: String
    ): Result<List<WeatherData>> {
        return try {
            Result.success(
                forecastApi.getDailyForecast(
                    latitude = latitude,
                    longitude = longitude,
                    timezone = timeZone
                ).toDailyWeatherList()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    }

}