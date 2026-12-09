package com.weatherplan.app.domain.ranking

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.WeatherData

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityRankerTest {

    private fun day(
        tempMax: Double? = null,
        rain: Double? = null,
        snow: Double? = null,
        wind: Double? = null,
        code: Int? = null
    ) = WeatherData(
        date = "2026-12-10",
        weatherCode = code,
        temperatureMax = tempMax,
        temperatureMin = null,
        precipitationSum = rain,
        snowFallSum = snow,
        windSpeedMax = wind
    )

    @Test
    fun `perfect ski day scores 100`() {
        assertEquals(100, ActivityRanker.skiingScore(day(tempMax = -5.0, snow = 5.0, wind = 10.0)))
    }

    @Test
    fun `hot day with no snow scores 20 for calm wind only`() {
        assertEquals(20, ActivityRanker.skiingScore(day(tempMax = 30.0, snow = 0.0, wind = 10.0)))
    }

    @Test
    fun `all values missing scores 0`() {
        assertEquals(0, ActivityRanker.skiingScore(day()))
    }

    @Test
    fun `temperature boundary exactly 0 gets full temperature points`() {
        assertEquals(40, ActivityRanker.skiingScore(day(tempMax = 0.0)))
    }

    @Test
    fun `snowfall points are capped at 40`() {
        assertEquals(40, ActivityRanker.skiingScore(day(snow = 50.0)))
    }

    @Test
    fun `temperature boundary exactly 5 gets 20 points`() {
        assertEquals(20, ActivityRanker.skiingScore(day(tempMax = 5.0)))
    }

    @Test
    fun `perfect surf day scores 100`() {
        assertEquals(100, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 20.0)))
    }

    @Test
    fun `storm wind gets no wind points`() {
        // wind 50 is outside 15..35 → 0, temp 25 → +30, rain 0 → +30
        assertEquals(60, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 50.0)))
    }

    @Test
    fun `perfect sightseeing day scores 100`() {
        // temp 22 → +40, rain 0 → +30, wind 10 → +20, code 0 (clear) → +10
        assertEquals(100, ActivityRanker.outdoorSightseeingScore(day(tempMax = 22.0, rain = 0.0, wind = 10.0, code = 0)))
    }

    @Test
    fun `light rain gives partial rain points`() {
        // the same perfect day, but rain 3 → +15 instead of +30 → 85
        assertEquals(85, ActivityRanker.outdoorSightseeingScore(day(tempMax = 22.0, rain = 3.0, wind = 10.0, code = 0)))
    }

    @Test
    fun `perfect outdoor day still gives indoor the minimum 40`() {
        // outdoor 100 → 100 - 100 = 0 → raised to the floor of 40
        assertEquals(40, ActivityRanker.indoorSightseeingScore(day(tempMax = 22.0, rain = 0.0, wind = 10.0, code = 0)))
    }

    @Test
    fun `stormy day makes indoor the best choice`() {
        // temp 5 → 0, rain 20 → 0, wind 50 → 0, code 95 (thunderstorm) → 0 → outdoor 0 → indoor 100
        assertEquals(100, ActivityRanker.indoorSightseeingScore(day(tempMax = 5.0, rain = 20.0, wind = 50.0, code = 95)))
    }

    @Test
    fun `empty forecast returns all four activities with score 0 and no best date`() {
        val result = ActivityRanker.rank(emptyList())

        assertEquals(4, result.size)
        assertTrue(result.all { it.score == 0 && it.bestDate == null })
    }

    @Test
    fun `snowy week ranks skiing first`() {
        val snowyDay = day(tempMax = -5.0, rain = 0.0, snow = 5.0, wind = 10.0)

        val result = ActivityRanker.rank(listOf(snowyDay, snowyDay, snowyDay))

        assertEquals(Activity.SKIING, result.first().activity)
    }

    @Test
    fun `score is the average and best date is the highest scoring day`() {
        val perfect = day(tempMax = -5.0, rain = 0.0, snow = 5.0, wind = 10.0).copy(date = "2026-12-10") // skiing 100
        val warm = day(tempMax = 30.0, rain = 0.0, snow = 0.0, wind = 10.0).copy(date = "2026-12-11")    // skiing 20

        val skiing = ActivityRanker.rank(listOf(perfect, warm)).first { it.activity == Activity.SKIING }

        assertEquals(60, skiing.score)            // (100 + 20) / 2
        assertEquals("2026-12-10", skiing.bestDate)
    }

    @Test
    fun `days with missing data are skipped, not scored as bad weather`() {
        val sunny = day(tempMax = 22.0, rain = 0.0, wind = 10.0, code = 0)   // outdoor 100, indoor 40
        val noData = day()                                                    // would be indoor 100 if scored

        val result = ActivityRanker.rank(listOf(sunny, noData, noData))

        assertEquals(Activity.OUTDOOR_SIGHTSEEING, result.first().activity)
        assertEquals(40, result.first { it.activity == Activity.INDOOR_SIGHTSEEING }.score)
    }

    @Test
    fun `forecast with only incomplete days ranks nothing`() {
        val result = ActivityRanker.rank(listOf(day(tempMax = 20.0), day(wind = 10.0)))
        assertTrue(result.all { it.score == 0 && it.bestDate == null })
    }
}
