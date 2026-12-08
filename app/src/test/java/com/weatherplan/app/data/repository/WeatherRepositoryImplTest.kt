package com.weatherplan.app.data.repository

import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.dto.CityResultDto
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.GeoLocationResponseDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeGeoLocationApi : GeoLocationApi {
    var response = GeoLocationResponseDto()
    var error: Exception? = null
    var callCount = 0

    var lastQuery: String? = null

    override suspend fun searchCities(
        query: String,
        count: Int,
        language: String,
        format: String
    ): GeoLocationResponseDto {
        callCount++
        lastQuery = query
        error?.let { throw it }
        return response
    }
}

private class FakeForecastApi : ForecastApi {
    override suspend fun getDailyForecast(
        latitude: Double,
        longitude: Double,
        daily: String,
        timezone: String,
        forecastDays: Int
    ): ForecastResponseDto {
        error("not used in this test")
    }
}

class WeatherRepositoryImplTest {

    private val geoApi = FakeGeoLocationApi()
    private val repository = WeatherRepositoryImpl(geoApi, FakeForecastApi())

    @Test
    fun `blank query returns empty list without calling the API`() = runTest {
        val result = repository.searchCities("   ")
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
        assertEquals(0, geoApi.callCount)
    }

    @Test
    fun `network error is returned as failure`() = runTest {
        geoApi.error = java.io.IOException("No internet")
        val result = repository.searchCities("Mumbai")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is java.io.IOException)
    }

    @Test
    fun `successful search returns mapped cities`() = runTest {
        geoApi.response = GeoLocationResponseDto(
            results = listOf(
                CityResultDto(
                    id = 1,
                    name = "Mumbai",
                    latitude = 19.07,
                    longitude = 72.88,
                    country = "India"
                )
            )
        )
        val result = repository.searchCities("  Mumbai  ")
        val cities = result.getOrThrow()
        assertEquals(1, cities.size)
        assertEquals("Mumbai", cities[0].name)
        assertEquals("Mumbai", geoApi.lastQuery)
        assertEquals("India", cities[0].country)
        assertEquals(1, geoApi.callCount)
    }
}
