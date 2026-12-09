package com.weatherplan.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AirQualityResponseDto(
    val hourly: AirQualityHourlyDto? = null
)

@Serializable
data class AirQualityHourlyDto(
    val time: List<String>? = null,     // local time, e.g. "2026-12-10T14:00"
    @SerialName("us_aqi")
    val usAqi: List<Int?>? = null
)
