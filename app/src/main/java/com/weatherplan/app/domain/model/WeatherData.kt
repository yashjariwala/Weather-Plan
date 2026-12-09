package com.weatherplan.app.domain.model

data class WeatherData(
    val date: String,
    val weatherCode : Int?,
    val temperatureMax: Double?,
    val temperatureMin : Double?,
    val precipitationSum : Double?,
    val snowFallSum : Double?,
    val windSpeedMax: Double?
) {
    val condition: WeatherCondition get() = WeatherCondition.fromCode(weatherCode)
}
