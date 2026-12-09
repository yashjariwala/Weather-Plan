package com.weatherplan.app.domain.repository

import com.weatherplan.app.domain.model.CityLocation

/** Cities the user opened recently, newest first. Stored on the device. */
interface RecentCitiesRepository {
    suspend fun getRecent(): List<CityLocation>

    /** Records [city] as the most recent and returns the updated list. */
    suspend fun add(city: CityLocation): List<CityLocation>
}
