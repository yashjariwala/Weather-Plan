package com.weatherplan.app.data.repository

import com.weatherplan.app.data.local.ForecastCache
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.dto.CityResultDto
import com.weatherplan.app.data.remote.dto.DailyForecastDto
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.GeoLocationResponseDto
import com.weatherplan.app.domain.model.DataError
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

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
    var response = ForecastResponseDto(latitude = 0.0, longitude = 0.0)
    var error: Exception? = null

    override suspend fun getDailyForecast(
        latitude: Double,
        longitude: Double,
        daily: String,
        timezone: String,
        forecastDays: Int
    ): ForecastResponseDto {
        error?.let { throw it }
        return response
    }
}

class WeatherRepositoryImplTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val geoApi = FakeGeoLocationApi()
    private val forecastApi = FakeForecastApi()
    private val repository by lazy {
        WeatherRepositoryImpl(geoApi, forecastApi, ForecastCache(tempFolder.root, Json))
    }

    private val zermattForecast = ForecastResponseDto(
        latitude = 46.02,
        longitude = 7.75,
        daily = DailyForecastDto(time = listOf("2026-12-10"), temperatureMax = listOf(-3.0))
    )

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
        assertTrue(result.exceptionOrNull() is DataError.NoConnection)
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

    @Test
    fun `offline forecast falls back to last saved forecast`() = runTest {
        forecastApi.response = zermattForecast
        repository.getDailyForecast(46.02, 7.75)          // online: saves to cache

        forecastApi.error = java.io.IOException("No internet")
        val result = repository.getDailyForecast(46.02, 7.75)

        assertTrue(result.isSuccess)
        assertEquals("2026-12-10", result.getOrThrow().single().date)
    }

    @Test
    fun `offline forecast with nothing saved is a failure`() = runTest {
        forecastApi.error = java.io.IOException("No internet")
        val result = repository.getDailyForecast(46.02, 7.75)
        assertTrue(result.exceptionOrNull() is DataError.NoConnection)
    }

    @Test
    fun `malformed response is reported as a server error`() = runTest {
        geoApi.error = kotlinx.serialization.SerializationException("bad json")
        val result = repository.searchCities("Mumbai")
        assertTrue(result.exceptionOrNull() is DataError.Server)
    }

    @Test
    fun `unexpected exception is reported as unknown error`() = runTest {
        geoApi.error = IllegalStateException("boom")
        val result = repository.searchCities("Mumbai")
        assertTrue(result.exceptionOrNull() is DataError.Unknown)
    }
}
