package com.weatherplan.app.data.mapper

import com.weatherplan.app.data.remote.dto.AirQualityResponseDto
import com.weatherplan.app.data.remote.dto.DailyForecastDto
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.MarineResponseDto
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
            windSpeedMax = windSpeedMax?.getOrNull(index),
            snowDepthMax = snowDepthMax?.getOrNull(index)
        )
    }
}

/** Adds each day's max wave height, matched by date. Days without marine data keep `null`. */
fun List<WeatherData>.withWaves(marine: MarineResponseDto?): List<WeatherData> {
    val daily = marine?.daily ?: return this
    val wavesByDate = daily.time.orEmpty()
        .zip(daily.waveHeightMax.orEmpty())
        .toMap()
    return map { day -> day.copy(waveHeightMax = wavesByDate[day.date]) }
}

/**
 * Adds each day's worst (highest) US AQI. The API is hourly only, so hours are grouped
 * by their date. Days the API doesn't cover keep `null`.
 */
fun List<WeatherData>.withAirQuality(airQuality: AirQualityResponseDto?): List<WeatherData> {
    val hourly = airQuality?.hourly ?: return this
    val worstByDate = hourly.time.orEmpty()
        .zip(hourly.usAqi.orEmpty())
        .mapNotNull { (time, aqi) -> aqi?.let { time.take(10) to it } }   // "2026-12-10T14:00" → "2026-12-10"
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, values) -> values.max() }
    return map { day -> day.copy(airQualityMax = worstByDate[day.date]) }
}
