package com.weatherplan.app.data.local

import com.weatherplan.app.data.remote.dto.DailyForecastDto
import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import com.weatherplan.app.data.remote.dto.MarineDailyDto
import com.weatherplan.app.data.remote.dto.MarineResponseDto
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ForecastCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }
    private fun cache() = ForecastCache(tempFolder.root, json)

    private val forecast = ForecastBundle(
        forecast = ForecastResponseDto(
            latitude = 46.02,
            longitude = 7.75,
            daily = DailyForecastDto(time = listOf("2026-12-10"), temperatureMax = listOf(-3.0))
        ),
        marine = MarineResponseDto(MarineDailyDto(time = listOf("2026-12-10"), waveHeightMax = listOf(1.2)))
    )

    @Test
    fun `load returns null when nothing saved`() = runTest {
        assertNull(cache().load(46.02, 7.75))
    }

    @Test
    fun `saved forecast can be loaded back from disk`() = runTest {
        cache().save(46.02, 7.75, forecast)
        // A second instance proves the data went to disk, not just memory.
        assertEquals(forecast, cache().load(46.02, 7.75))
    }

    @Test
    fun `different locations do not share a cache entry`() = runTest {
        cache().save(46.02, 7.75, forecast)
        assertNull(cache().load(19.07, 72.88))
    }

    @Test
    fun `file in the old forecast-only format is treated as nothing cached`() = runTest {
        tempFolder.newFile("forecast_46.02_7.75.json").writeText("""{"latitude":46.02,"longitude":7.75}""")
        assertNull(cache().load(46.02, 7.75))
    }

    @Test
    fun `corrupted file is treated as nothing cached`() = runTest {
        tempFolder.newFile("forecast_46.02_7.75.json").writeText("not json")
        assertNull(cache().load(46.02, 7.75))
    }
}
