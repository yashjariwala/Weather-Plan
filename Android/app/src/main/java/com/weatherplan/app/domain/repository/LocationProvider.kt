package com.weatherplan.app.domain.repository

import com.weatherplan.app.domain.model.CityLocation

/** The device's current place, or null when it can't be found (no permission, no fix, no provider). */
interface LocationProvider {
    suspend fun currentCity(): CityLocation?
}
