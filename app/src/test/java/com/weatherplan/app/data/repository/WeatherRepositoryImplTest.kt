package com.weatherplan.app.data.repository

import com.weatherplan.app.data.local.ForecastCache
import com.weatherplan.app.data.remote.api.AirQualityApi
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.api.MarineApi
import com.weatherplan.app.data.remote.dto.AirQualityHourlyDto
import com.weatherplan.app.data.remote.dto.AirQualityResponseDto
import com.weatherplan.app.data.remote.dto.CityResultDto
import com.weatherplan.app.data.remote.dto.DailyForecastDto
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.GeoLocationResponseDto
import com.weatherplan.app.data.remote.dto.MarineDailyDto
import com.weatherplan.app.data.remote.dto.MarineResponseDto
import com.weatherplan.app.domain.model.DataError
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private class FakeGeoLocationApi : GeoLocationApi {
    var response = GeoLocationResponseDto()
    var error: Exception? = null
    var callCount = 0

    var lastQuery: String? = null
    var lastLanguage: String? = null

    override suspend fun searchCities(
        query: String,
        count: Int,
        language: String,
        format: String
    ): GeoLocationResponseDto {
        callCount++
        lastQuery = query
        lastLanguage = language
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

private class FakeMarineApi : MarineApi {
    var response = MarineResponseDto()
    var error: Exception? = null
    var delayMillis = 0L

    override suspend fun getDailyWaves(
        latitude: Double,
        longitude: Double,
        daily: String,
        timezone: String,
        forecastDays: Int
    ): MarineResponseDto {
        kotlinx.coroutines.delay(delayMillis)
        error?.let { throw it }
        return response
    }
}

private class FakeAirQualityApi : AirQualityApi {
    var response = AirQualityResponseDto()
    var error: Exception? = null

    override suspend fun getHourlyAirQuality(
        latitude: Double,
        longitude: Double,
        hourly: String,
        timezone: String,
        forecastDays: Int
    ): AirQualityResponseDto {
        error?.let { throw it }
        return response
    }
}

class WeatherRepositoryImplTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val geoApi = FakeGeoLocationApi()
    private val forecastApi = FakeForecastApi()
    private val marineApi = FakeMarineApi()
    private val airQualityApi = FakeAirQualityApi()
    private val repository by lazy {
        WeatherRepositoryImpl(geoApi, forecastApi, marineApi, airQualityApi, ForecastCache(tempFolder.root, Json), now = { nowMillis }, language = { deviceLanguage })
    }

    private companion object {
        const val DEC_10_NOON_UTC = 1_796_904_000_000L   // 2026-12-10T12:00Z, a fixed "now"
        const val HOUR = 60 * 60 * 1000L
    }

    private var nowMillis = DEC_10_NOON_UTC   // tests move the clock forward
    private var deviceLanguage = "en"

    private fun forecastFor(vararg dates: String) = ForecastResponseDto(
        latitude = 46.02,
        longitude = 7.75,
        timezone = "UTC",
        daily = DailyForecastDto(
            time = dates.toList(),
            temperatureMax = dates.map { -3.0 },
            precipitationSum = dates.map { 0.0 },
            windSpeedMax = dates.map { 10.0 }
        )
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
    fun `online forecast is not marked as cached`() = runTest {
        forecastApi.response = forecastFor("2026-12-10")
        val forecast = repository.getDailyForecast(46.02, 7.75).getOrThrow()
        assertFalse(forecast.isFromCache)
    }

    @Test
    fun `offline forecast falls back to saved forecast without past days`() = runTest {
        forecastApi.response = forecastFor("2026-12-09", "2026-12-10", "2026-12-11")
        repository.getDailyForecast(46.02, 7.75)          // online: saves to cache

        forecastApi.error = java.io.IOException("No internet")
        val forecast = repository.getDailyForecast(46.02, 7.75).getOrThrow()

        assertTrue(forecast.isFromCache)
        assertEquals(listOf("2026-12-10", "2026-12-11"), forecast.days.map { it.date })
    }

    @Test
    fun `saved forecast with only past days counts as nothing saved`() = runTest {
        forecastApi.response = forecastFor("2026-12-08", "2026-12-09")
        repository.getDailyForecast(46.02, 7.75)

        forecastApi.error = java.io.IOException("No internet")
        val result = repository.getDailyForecast(46.02, 7.75)

        assertTrue(result.exceptionOrNull() is DataError.NoConnection)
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

    @Test
    fun `wave heights are merged into forecast days by date`() = runTest {
        forecastApi.response = forecastFor("2026-12-10", "2026-12-11")
        marineApi.response = MarineResponseDto(
            MarineDailyDto(time = listOf("2026-12-10", "2026-12-11"), waveHeightMax = listOf(1.5, null))
        )

        val days = repository.getDailyForecast(46.02, 7.75).getOrThrow().days

        assertEquals(listOf(1.5, null), days.map { it.waveHeightMax })
    }

    @Test
    fun `marine API failure still returns the forecast without waves`() = runTest {
        forecastApi.response = forecastFor("2026-12-10")
        marineApi.error = java.io.IOException("Marine API down")

        val days = repository.getDailyForecast(46.02, 7.75).getOrThrow().days

        assertEquals(1, days.size)
        assertEquals(null, days.single().waveHeightMax)
    }

    @Test
    fun `a reply without usable days doesn't replace the saved forecast`() = runTest {
        forecastApi.response = forecastFor("2026-12-10")
        repository.getDailyForecast(46.02, 7.75)          // good forecast saved

        forecastApi.response = forecastFor().copy(daily = null)   // valid JSON, no daily data
        val forecast = repository.getDailyForecast(46.02, 7.75).getOrThrow()

        assertEquals("2026-12-10", forecast.days.single().date)
        assertTrue(forecast.isFromCache)
    }

    @Test
    fun `a slow marine API doesn't hold up the forecast`() = runTest {
        forecastApi.response = forecastFor("2026-12-10")
        marineApi.delayMillis = 60_000                  // hangs for a minute (virtual time)

        val days = repository.getDailyForecast(46.02, 7.75).getOrThrow().days

        assertEquals(null, days.single().waveHeightMax)
        assertTrue("waited ${currentTime} ms", currentTime <= 3_000)
    }

    @Test
    fun `hourly air quality becomes each day's worst value`() = runTest {
        forecastApi.response = forecastFor("2026-12-10", "2026-12-11", "2026-12-12")
        airQualityApi.response = AirQualityResponseDto(
            AirQualityHourlyDto(
                time = listOf("2026-12-10T08:00", "2026-12-10T18:00", "2026-12-11T08:00", "2026-12-12T08:00"),
                usAqi = listOf(40, 130, 60, null)
            )
        )

        val days = repository.getDailyForecast(46.02, 7.75).getOrThrow().days

        // worst of the day; a day with no values stays unknown
        assertEquals(listOf(130, 60, null), days.map { it.airQualityMax })
    }

    @Test
    fun `air quality API failure still returns the forecast`() = runTest {
        forecastApi.response = forecastFor("2026-12-10")
        airQualityApi.error = java.io.IOException("Air quality API down")

        val days = repository.getDailyForecast(46.02, 7.75).getOrThrow().days

        assertEquals(null, days.single().airQualityMax)
    }

    @Test
    fun `offline forecast keeps the saved waves and air quality`() = runTest {
        forecastApi.response = forecastFor("2026-12-10")
        marineApi.response = MarineResponseDto(MarineDailyDto(time = listOf("2026-12-10"), waveHeightMax = listOf(1.5)))
        airQualityApi.response = AirQualityResponseDto(
            AirQualityHourlyDto(time = listOf("2026-12-10T12:00"), usAqi = listOf(80))
        )
        repository.getDailyForecast(46.02, 7.75)          // online: saves everything

        forecastApi.error = java.io.IOException("No internet")
        marineApi.error = java.io.IOException("No internet")
        airQualityApi.error = java.io.IOException("No internet")
        val day = repository.getDailyForecast(46.02, 7.75).getOrThrow().days.single()

        assertEquals(1.5, day.waveHeightMax)
        assertEquals(80, day.airQualityMax)
    }

    @Test
    fun `offline forecast reports when it was saved`() = runTest {
        forecastApi.response = forecastFor("2026-12-10", "2026-12-11")
        repository.getDailyForecast(46.02, 7.75)          // saved at DEC_10_NOON_UTC

        nowMillis += 3 * HOUR
        forecastApi.error = java.io.IOException("No internet")
        val forecast = repository.getDailyForecast(46.02, 7.75).getOrThrow()

        assertEquals(DEC_10_NOON_UTC, forecast.cachedAtMillis)
    }

    @Test
    fun `saved forecast older than 48 hours is not used`() = runTest {
        forecastApi.response = forecastFor("2026-12-10", "2026-12-11", "2026-12-12", "2026-12-13", "2026-12-14")
        repository.getDailyForecast(46.02, 7.75)

        nowMillis += 49 * HOUR                              // future days remain, but the data is too old
        forecastApi.error = java.io.IOException("No internet")
        val result = repository.getDailyForecast(46.02, 7.75)

        assertTrue(result.exceptionOrNull() is DataError.NoConnection)
    }

    @Test
    fun `city search uses the device language`() = runTest {
        deviceLanguage = "de"
        repository.searchCities("Munich")
        assertEquals("de", geoApi.lastLanguage)
    }

    @Test
    fun `fresh forecast drops yesterday that the API still returns after midnight`() = runTest {
        forecastApi.response = forecastFor("2026-12-09", "2026-12-10", "2026-12-11")   // now is Dec 10

        val days = repository.getDailyForecast(46.02, 7.75).getOrThrow().days

        assertEquals(listOf("2026-12-10", "2026-12-11"), days.map { it.date })
    }
}
