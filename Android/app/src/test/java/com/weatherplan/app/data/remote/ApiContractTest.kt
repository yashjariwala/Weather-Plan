package com.weatherplan.app.data.remote

import com.weatherplan.app.data.mapper.toDailyWeatherList
import com.weatherplan.app.data.mapper.withAirQuality
import com.weatherplan.app.data.mapper.withWaves
import com.weatherplan.app.data.remote.api.AirQualityApi
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.MarineApi
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Contract tests: the real Retrofit interfaces, converter and DTOs, fed with responses
 * recorded from the live Open-Meteo APIs (trimmed). They check that we send the query
 * the API expects and can decode what it actually returns — without network access.
 */
class ApiContractTest {

    private var lastUrl: HttpUrl? = null

    /** Builds the real API interface, but every request gets [recordedJson] back. */
    private fun <T> apiReturning(service: Class<T>, recordedJson: String): T {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                lastUrl = chain.request().url
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(recordedJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        return Retrofit.Builder()
            .baseUrl("https://open-meteo.test/")
            .client(client)
            .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(service)
    }

    @Test
    fun `forecast request asks for snow depth and decodes a real response`() = runTest {
        val api = apiReturning(ForecastApi::class.java, ZERMATT_FORECAST)

        val days = api.getDailyForecast(latitude = 46.02, longitude = 7.75).toDailyWeatherList()

        assertEquals("/v1/forecast", lastUrl!!.encodedPath)
        assertEquals(ForecastApi.DEFAULT_DAILY_FIELDS, lastUrl!!.queryParameter("daily"))
        assertEquals(listOf("2026-12-09", "2026-12-10"), days.map { it.date })
        assertEquals(listOf(0.22, 0.21), days.map { it.snowDepthMax })
        assertEquals(listOf(4.4, 4.4), days.map { it.temperatureMax })
        assertEquals(listOf(85, 86), days.map { it.weatherCode })
    }

    @Test
    fun `marine request asks for wave height and decodes a coastal response`() = runTest {
        val api = apiReturning(MarineApi::class.java, MUMBAI_MARINE)

        val marine = api.getDailyWaves(latitude = 19.07, longitude = 72.88)

        assertEquals("/v1/marine", lastUrl!!.encodedPath)
        assertEquals("wave_height_max", lastUrl!!.queryParameter("daily"))
        assertEquals(listOf(0.32, 0.34), marine.daily?.waveHeightMax)
    }

    @Test
    fun `marine response for an inland place decodes to no waves`() = runTest {
        val api = apiReturning(MarineApi::class.java, ZERMATT_MARINE)
        val forecastDays = apiReturning(ForecastApi::class.java, ZERMATT_FORECAST)
            .getDailyForecast(latitude = 46.02, longitude = 7.75).toDailyWeatherList()

        val days = forecastDays.withWaves(api.getDailyWaves(latitude = 46.02, longitude = 7.75))

        assertEquals(listOf(null, null), days.map { it.waveHeightMax })
    }

    @Test
    fun `air quality request asks for hourly US AQI and decodes a real response`() = runTest {
        val api = apiReturning(AirQualityApi::class.java, MUMBAI_AIR_QUALITY)

        val airQuality = api.getHourlyAirQuality(latitude = 19.07, longitude = 72.88)

        assertEquals("/v1/air-quality", lastUrl!!.encodedPath)
        assertEquals("us_aqi", lastUrl!!.queryParameter("hourly"))
        assertEquals(listOf(120, 116, 113), airQuality.hourly?.usAqi)
    }

    private companion object {
        // Recorded from the live APIs on 2026-12-09, trimmed to 1–2 days.
        const val ZERMATT_FORECAST = """{"latitude":46.015694,"longitude":7.7456336,"generationtime_ms":1169.01,"utc_offset_seconds":3600,"timezone":"Europe/Zurich","timezone_abbreviation":"GMT+1","elevation":1608.0,"daily_units":{"time":"iso8601","weather_code":"wmo code","temperature_2m_max":"°C","temperature_2m_min":"°C","precipitation_sum":"mm","snowfall_sum":"cm","wind_speed_10m_max":"km/h","snow_depth_max":"m"},"daily":{"time":["2026-12-09","2026-12-10"],"weather_code":[85,86],"temperature_2m_max":[4.4,4.4],"temperature_2m_min":[-0.6,0.2],"precipitation_sum":[0.00,2.98],"snowfall_sum":[0.00,0.00],"wind_speed_10m_max":[13.7,11.6],"snow_depth_max":[0.22,0.21]}}"""

        const val MUMBAI_MARINE = """{"latitude":19.041664,"longitude":72.875015,"generationtime_ms":0.15,"utc_offset_seconds":19800,"timezone":"Asia/Kolkata","timezone_abbreviation":"GMT+5:30","elevation":9.0,"daily_units":{"time":"iso8601","wave_height_max":"m"},"daily":{"time":["2026-12-09","2026-12-10"],"wave_height_max":[0.32,0.34]}}"""

        const val ZERMATT_MARINE = """{"latitude":46.041664,"longitude":7.7083435,"generationtime_ms":0.07,"utc_offset_seconds":3600,"timezone":"Europe/Zurich","timezone_abbreviation":"GMT+1","elevation":1608.0,"daily_units":{"time":"iso8601","wave_height_max":"m"},"daily":{"time":["2026-12-09","2026-12-10"],"wave_height_max":[null,null]}}"""

        const val MUMBAI_AIR_QUALITY = """{"latitude":19.099998,"longitude":72.90001,"generationtime_ms":0.33,"utc_offset_seconds":19800,"timezone":"Asia/Kolkata","timezone_abbreviation":"GMT+5:30","elevation":9.0,"hourly_units":{"time":"iso8601","us_aqi":"USAQI"},"hourly":{"time":["2026-12-09T00:00","2026-12-09T01:00","2026-12-09T02:00"],"us_aqi":[120,116,113]}}"""
    }
}
