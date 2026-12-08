package com.weatherplan.app.data.mapper

import com.weatherplan.app.data.geolocation.dto.CityResultDto
import com.weatherplan.app.data.geolocation.dto.ForecastResponseDto
import com.weatherplan.app.data.geolocation.dto.GeoLocationResponseDto
import junit.framework.TestCase
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import kotlin.collections.first
import kotlin.collections.orEmpty

class ForcastMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true // Ignore extra fields
        isLenient = false
    }

    @Test
    fun `when mapping happens clearly`(){
        val sampleJson ="""
            {"latitude":19.086115,"longitude":72.85291,"generationtime_ms":0.10609626770019531,"utc_offset_seconds":19800,"timezone":"Asia/Kolkata","timezone_abbreviation":"GMT+5:30","elevation":6.0,"daily_units":{"time":"iso8601","weather_code":"wmo code","temperature_2m_max":"°C","temperature_2m_min":"°C","precipitation_sum":"mm","snowfall_sum":"cm","wind_speed_10m_max":"km/h"},"daily":{"time":["2026-12-08","2026-12-09","2026-12-10","2026-12-11","2026-12-12","2026-12-13","2026-12-14"],"weather_code":[0,0,0,0,0,45,0],"temperature_2m_max":[32.6,33.2,32.6,30.5,31.1,29.5,30.5],"temperature_2m_min":[23.1,22.9,22.9,22.3,20.8,21.0,20.9],"precipitation_sum":[0.00,0.00,0.00,0.00,0.00,0.00,0.00],"snowfall_sum":[0.00,0.00,0.00,0.00,0.00,0.00,0.00],"wind_speed_10m_max":[11.1,10.2,11.6,13.0,15.9,11.5,12.4]}}            
            """.trimIndent()

        val results  = json.decodeFromString<ForecastResponseDto>(sampleJson).toDailyWeatherList()[0]

        assertEquals("2026-12-08",results.date)
        assertEquals(0, results.weatherCode)
        assertEquals(32.6, results.temperatureMax)
        assertEquals(23.1, results.temperatureMin)
        assertEquals(0.00,results.precipitationSum)
        assertEquals(0.00,results.snowFallSum)
        assertEquals(11.1,results.windSpeedMax)
    }

    @Test
    fun `when daily block is missing then returns empty list`() {
        val sampleJson = """
        {"latitude":19.086115,"longitude":72.85291,"generationtime_ms":0.10609626770019531,"utc_offset_seconds":19800,"timezone":"Asia/Kolkata","timezone_abbreviation":"GMT+5:30","elevation":6.0}
        """.trimIndent()

        val results = json.decodeFromString<ForecastResponseDto>(sampleJson).toDailyWeatherList()

        assertTrue(results.isEmpty())
    }




}