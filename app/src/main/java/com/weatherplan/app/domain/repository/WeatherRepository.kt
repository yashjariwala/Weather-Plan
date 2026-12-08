package com.weatherplan.app.domain.repository

import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.WeatherData

interface WeatherRepository {
    suspend fun searchCities(query: String): Result<List<CityLocation>>
    suspend fun getDailyForecast(
        latitude: Double,
        longitude: Double,
        timeZone: String = "auto"
    ): Result<List<WeatherData>>
}
