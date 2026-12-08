package com.weatherplan.app.data.mapper

import com.weatherplan.app.data.geolocation.dto.CityResultDto
import com.weatherplan.app.domain.model.CityLocation

fun CityResultDto.toDomain(): CityLocation?{

    if (id == null || name.isNullOrBlank() || latitude == null || longitude == null) return null

    return CityLocation(
        id = id,
        name = name,
        state = admin1,
        country = country,
        countryCode = countryCode,
        latitude = latitude,
        longitude =  longitude,
        elevation = elevation
    )
}

fun List<CityResultDto>?.toDomainLocations(): List<CityLocation> =
     this.orEmpty().mapNotNull { it.toDomain() }