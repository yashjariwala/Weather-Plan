package com.weatherplan.app.domain.usecase

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.DataError
import com.weatherplan.app.domain.model.Forecast
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Forecasts per latitude, so each test city gets its own weather. */
private class FakeForecasts(private val byLatitude: Map<Double, Result<List<WeatherData>>>) : WeatherRepository {
    var inFlight = 0
    var maxInFlight = 0

    override suspend fun searchCities(query: String) = Result.success(emptyList<CityLocation>())

    override suspend fun getDailyForecast(latitude: Double, longitude: Double, timeZone: String): Result<Forecast> {
        inFlight++
        maxInFlight = maxOf(maxInFlight, inFlight)
        delay(100)   // virtual time: lets parallel calls overlap
        inFlight--
        return byLatitude.getValue(latitude).map { Forecast(it) }
    }
}

class GetPlaceOutlooksTest {

    private fun city(id: Long) = CityLocation(id = id, name = "City $id", latitude = id.toDouble(), longitude = 0.0)

    private fun snowyDay() = WeatherData("2026-12-11", 71, -3.0, -8.0, 1.0, 5.0, 10.0, snowDepthMax = 0.8)
    private fun sunnyDay() = WeatherData("2026-12-12", 0, 22.0, 14.0, 0.0, 0.0, 10.0)
    private fun stormyDay() = WeatherData("2026-12-13", 95, 9.0, 5.0, 20.0, 0.0, 50.0)

    @Test
    fun `each place gets its best activity, best place first`() = runTest {
        val repository = FakeForecasts(
            mapOf(
                1.0 to Result.success(listOf(stormyDay())),   // indoor 80
                2.0 to Result.success(listOf(sunnyDay())),    // outdoor 100
                3.0 to Result.success(listOf(snowyDay()))     // skiing
            )
        )

        val outlooks = GetPlaceOutlooks(repository)(listOf(city(1), city(2), city(3)))

        assertEquals(listOf(2L, 3L, 1L), outlooks.map { it.city.id })
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, outlooks[0].best.activity)
        assertEquals(Activity.SKIING, outlooks[1].best.activity)
        assertEquals(Activity.INDOOR_SIGHTSEEING, outlooks[2].best.activity)
    }

    @Test
    fun `today is the first day with a complete forecast`() = runTest {
        val incomplete = WeatherData("2026-12-10", null, null, null, null, null, null)
        val repository = FakeForecasts(mapOf(1.0 to Result.success(listOf(incomplete, sunnyDay(), stormyDay()))))

        val outlook = GetPlaceOutlooks(repository)(listOf(city(1))).single()

        assertEquals(sunnyDay(), outlook.today)
    }

    @Test
    fun `a failed or empty forecast leaves that place out instead of failing all`() = runTest {
        val repository = FakeForecasts(
            mapOf(
                1.0 to Result.failure(DataError.NoConnection(java.io.IOException())),
                2.0 to Result.success(listOf(sunnyDay())),
                3.0 to Result.success(listOf(WeatherData("2026-12-12", null, null, null, null, null, null)))
            )
        )

        val outlooks = GetPlaceOutlooks(repository)(listOf(city(1), city(2), city(3)))

        assertEquals(listOf(2L), outlooks.map { it.city.id })
    }

    @Test
    fun `loads in parallel but never more than the limit at once`() = runTest {
        val cities = (1L..10L).map(::city)
        val repository = FakeForecasts(cities.associate { it.latitude to Result.success(listOf(sunnyDay())) })

        GetPlaceOutlooks(repository, maxParallel = 3)(cities)

        assertEquals(3, repository.maxInFlight)
        assertTrue(testScheduler.currentTime < 10 * 100)   // faster than one at a time
    }

    @Test
    fun `an outlook from the offline cache keeps when it was saved`() = runTest {
        val cached = object : WeatherRepository {
            override suspend fun searchCities(query: String) = Result.success(emptyList<CityLocation>())
            override suspend fun getDailyForecast(latitude: Double, longitude: Double, timeZone: String) =
                Result.success(Forecast(listOf(sunnyDay()), cachedAtMillis = 1_234L))
        }
        assertEquals(1_234L, GetPlaceOutlooks(cached)(listOf(city(1))).single().savedAtMillis)
    }
}
