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
        code: Int? = null,
        waves: Double? = null,
        depth: Double? = null,
        aqi: Int? = null
    ) = WeatherData(
        date = "2026-12-10",
        weatherCode = code,
        temperatureMax = tempMax,
        temperatureMin = null,
        precipitationSum = rain,
        snowFallSum = snow,
        windSpeedMax = wind,
        waveHeightMax = waves,
        snowDepthMax = depth,
        airQualityMax = aqi
    )

    @Test
    fun `perfect ski day scores 100`() {
        // depth 0.6 → +40, fresh snow 5 cm → +20, temp -5 → +20, wind 10 → +20
        assertEquals(100, ActivityRanker.skiingScore(day(tempMax = -5.0, snow = 5.0, wind = 10.0, depth = 0.6)))
    }

    @Test
    fun `bare ground scores 0 even on a freezing calm day`() {
        assertEquals(0, ActivityRanker.skiingScore(day(tempMax = -10.0, snow = 0.0, wind = 10.0, depth = 0.0)))
    }

    @Test
    fun `unknown snow depth is neutral, not a reason to score 0`() {
        // no depth points, fresh snow 5 → +20, temp -5 → +20, wind 10 → +20
        assertEquals(60, ActivityRanker.skiingScore(day(tempMax = -5.0, snow = 5.0, wind = 10.0)))
    }

    @Test
    fun `thin snow cover gets partial depth points`() {
        assertEquals(25, ActivityRanker.skiingScore(day(depth = 0.2)))
    }

    @Test
    fun `all values missing scores 0`() {
        assertEquals(0, ActivityRanker.skiingScore(day()))
    }

    @Test
    fun `temperature boundary exactly 0 gets full temperature points`() {
        assertEquals(20, ActivityRanker.skiingScore(day(tempMax = 0.0)))
    }

    @Test
    fun `temperature boundary exactly 5 gets partial temperature points`() {
        assertEquals(10, ActivityRanker.skiingScore(day(tempMax = 5.0)))
    }

    @Test
    fun `fresh snowfall points are capped at 20`() {
        assertEquals(20, ActivityRanker.skiingScore(day(snow = 50.0)))
    }

    @Test
    fun `perfect surf day scores 100`() {
        // waves 1.5 m → +50, wind 10 → +20, rain 0 → +15, temp 25 → +15
        assertEquals(100, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 10.0, waves = 1.5)))
    }

    @Test
    fun `no wave data means inland and scores 0 even on a perfect beach-weather day`() {
        assertEquals(0, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 10.0)))
    }

    @Test
    fun `flat sea scores 0 however nice the weather`() {
        assertEquals(0, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 10.0, waves = 0.2)))
    }

    @Test
    fun `dangerously big waves score 0`() {
        assertEquals(0, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 10.0, waves = 6.0)))
    }

    @Test
    fun `strong wind loses wind points`() {
        // waves 1.5 → +50, wind 40 → 0, rain 0 → +15, temp 25 → +15
        assertEquals(80, ActivityRanker.surfingScore(day(tempMax = 25.0, rain = 0.0, wind = 40.0, waves = 1.5)))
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
        val perfect = day(tempMax = -5.0, rain = 0.0, snow = 5.0, wind = 10.0).copy(date = "2026-12-10") // skiing 60
        val warm = day(tempMax = 30.0, rain = 0.0, snow = 0.0, wind = 10.0).copy(date = "2026-12-11")    // skiing 20

        val skiing = ActivityRanker.rank(listOf(perfect, warm)).first { it.activity == Activity.SKIING }

        assertEquals(40, skiing.score)            // (60 + 20) / 2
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

    @Test
    fun `unhealthy air lowers outdoor and raises indoor sightseeing`() {
        // perfect weather (100) but AQI 160 → -40 → outdoor 60, indoor 100 - 60 = 40
        val smoggy = day(tempMax = 22.0, rain = 0.0, wind = 10.0, code = 0, aqi = 160)
        assertEquals(60, ActivityRanker.outdoorSightseeingScore(smoggy))

        // mediocre day: rain 0 → +30, code 3 → +10 = 40, AQI 160 → -40 → 0 → indoor 100
        val greySmoggy = day(tempMax = 10.0, rain = 0.0, wind = 30.0, code = 3, aqi = 160)
        assertEquals(0, ActivityRanker.outdoorSightseeingScore(greySmoggy))
        assertEquals(100, ActivityRanker.indoorSightseeingScore(greySmoggy))
    }

    @Test
    fun `good or unknown air quality does not change outdoor score`() {
        val clean = day(tempMax = 22.0, rain = 0.0, wind = 10.0, code = 0, aqi = 30)
        val unknown = day(tempMax = 22.0, rain = 0.0, wind = 10.0, code = 0)
        assertEquals(100, ActivityRanker.outdoorSightseeingScore(clean))
        assertEquals(100, ActivityRanker.outdoorSightseeingScore(unknown))
    }

    @Test
    fun `activity scoring 0 every day has no best day`() {
        // inland (no waves) → surfing scores 0 on both days
        val days = listOf(
            day(tempMax = 25.0, rain = 0.0, wind = 10.0).copy(date = "2026-12-10"),
            day(tempMax = 26.0, rain = 0.0, wind = 10.0).copy(date = "2026-12-11")
        )
        val surfing = ActivityRanker.rank(days).first { it.activity == Activity.SURFING }
        assertEquals(0, surfing.score)
        assertEquals(null, surfing.bestDate)
    }
}
