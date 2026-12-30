package com.weatherplan.app.domain.model

data class WeatherData(
    val date: String,
    val weatherCode : Int?,
    val temperatureMax: Double?,
    val temperatureMin : Double?,
    val precipitationSum : Double?,
    val snowFallSum : Double?,
    val windSpeedMax: Double?,
    val waveHeightMax: Double? = null,  // metres; null inland or when unknown
    val snowDepthMax: Double? = null,   // metres of snow on the ground
    val airQualityMax: Int? = null      // worst US AQI of the day; null when not forecast
) {
    val condition: WeatherCondition get() = WeatherCondition.fromCode(weatherCode)

    /** Every activity score needs these; a day missing one can't be scored fairly. */
    val isComplete: Boolean
        get() = temperatureMax != null && precipitationSum != null && windSpeedMax != null
}
