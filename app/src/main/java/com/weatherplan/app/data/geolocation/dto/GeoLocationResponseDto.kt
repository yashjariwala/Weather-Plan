package com.weatherplan.app.data.geolocation.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GeoLocationResponseDto(val results: List<CityResultDto>? = null)

@Serializable
data class CityResultDto(
    val id: Long? = null,
    val name: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val elevation: Double ? = null,
    val country: String ? = null,
    @SerialName("country_code")
    val countryCode: String?= null,
    val admin1 : String? =null,
)


