package com.weatherplan.app.data.repository

import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.GeoLocationResponseDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeGeoLocationApi : GeoLocationApi {
    var response = GeoLocationResponseDto()
    var callCount = 0

    override suspend fun searchCities(
        query: String,
        count: Int,
        language: String,
        format: String
    ): GeoLocationResponseDto {
        callCount++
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
}
