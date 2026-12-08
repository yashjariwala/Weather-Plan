package com.weatherplan.app.data.mapper

import com.weatherplan.app.data.geolocation.dto.DailyForecastDto
import com.weatherplan.app.data.geolocation.dto.ForecastResponseDto
import com.weatherplan.app.domain.model.WeatherData

fun ForecastResponseDto.toDailyWeatherList(): List<WeatherData> {
    val dailyDto = daily ?: return emptyList()
    return dailyDto.toDailyWeatherList()
}

fun DailyForecastDto.toDailyWeatherList(): List<WeatherData>{
    val dates = time ?: return emptyList()
    return dates.mapIndexedNotNull { index, date ->
        if (date.isBlank()) return@mapIndexedNotNull null
        WeatherData(
            date = date,
            weatherCode = weatherCode?.getOrNull(index),
            temperatureMax = temperatureMax?.getOrNull(index),
            temperatureMin = temperatureMin?.getOrNull(index),
            precipitationSum = precipitationSum?.getOrNull(index),
            snowFallSum = snowfallSum?.getOrNull(index),
            windSpeedMax = windSpeedMax?.getOrNull(index)
        )
    }
}