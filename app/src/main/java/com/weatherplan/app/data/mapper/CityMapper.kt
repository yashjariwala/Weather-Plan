package com.weatherplan.app.data.mapper

import com.weatherplan.app.data.geolocation.dto.CityResultDto
import com.weatherplan.app.domain.model.CityLocation

fun CityResultDto.toDomain(): CityLocation{
    return CityLocation(
        id = id ?: 0L,
        name = name.orEmpty(),
        state = admin1,
        country = country.orEmpty(),
        countryCode = countryCode,
        latitude = latitude ?: 0.0,
        longitude =  longitude ?: 0.0,
        elevation = elevation
    )
}

fun List<CityResultDto>?.toDomainLocations():List<CityLocation>{
    return this?.map { it.toDomain() }.orEmpty()
}