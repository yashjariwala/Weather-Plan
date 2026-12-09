package com.weatherplan.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MarineResponseDto(
    val daily: MarineDailyDto? = null
)

@Serializable
data class MarineDailyDto(
    val time: List<String>? = null,
    @SerialName("wave_height_max")
    val waveHeightMax: List<Double?>? = null
)
