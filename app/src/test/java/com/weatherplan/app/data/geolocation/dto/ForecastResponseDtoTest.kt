package com.weatherplan.app.data.geolocation.dto

import junit.framework.TestCase.assertNull
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ForecastResponseDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true // Ignore extra fields
        isLenient = false
    }

    @Test
    fun `when valid json is provided`(){
        val sampleJson = """
            {"latitude":19.086115,"longitude":72.85291,"generationtime_ms":0.1342296600341797,"utc_offset_seconds":19800,"timezone":"Asia/Kolkata","timezone_abbreviation":"GMT+5:30","elevation":8.0,"daily_units":{"time":"iso8601","weather_code":"wmo code","temperature_2m_max":"°C","temperature_2m_min":"°C","precipitation_sum":"mm","snowfall_sum":"cm","wind_speed_10m_max":"km/h"},"daily":{"time":["2026-12-07","2026-12-08","2026-12-09","2026-12-10","2026-12-11","2026-12-12","2026-12-13"],"weather_code":[0,0,0,0,0,0,45],"temperature_2m_max":[33.2,32.8,33.2,32.8,32.3,31.7,30.1],"temperature_2m_min":[23.5,22.8,23.0,22.7,23.0,21.3,20.0],"precipitation_sum":[0.00,0.00,0.00,0.00,0.00,0.00,0.00],"snowfall_sum":[0.00,0.00,0.00,0.00,0.00,0.00,0.00],"wind_speed_10m_max":[12.8,9.8,10.7,12.5,12.5,14.2,11.9]}}
        """.trimIndent()
        val dto = json.decodeFromString<ForecastResponseDto>(sampleJson)
        assertEquals(19.086115, dto.latitude,0.0001)
        assertEquals(72.85291, dto.longitude,0.0001)
        assertEquals("Asia/Kolkata", dto.timezone)

        assertEquals(7, dto.daily?.time?.size)
        assertEquals(0, dto.daily?.weatherCode?.first())
        assertEquals(45, dto.daily?.weatherCode?.last())
        assertEquals(33.2, dto.daily?.temperatureMax?.first()!!, 0.01)
        assertEquals(12.8, dto.daily?.windSpeedMax?.first()!!, 0.01)
    }

    @Test
    fun `when forecast of city is not available`(){
        val sampleJson = """
          {"latitude":19.086115,"longitude":72.85291}
        """.trimIndent()
        val dto = json.decodeFromString<ForecastResponseDto>(sampleJson)
        assertEquals(19.086115, dto.latitude,0.0001)
        assertEquals(72.85291, dto.longitude,0.0001)
        assertNull(dto.timezone)
        assertNull(dto.daily)

    }

    @Test
    fun `when daily arrays contain null elements then nullable entries parse as null`(){
        val sampleJson = """
            {"latitude":19.086115,"longitude":72.85291,"daily":{"time":["2026-12-07"],"weather_code":[null],"temperature_2m_max":[null],"temperature_2m_min":[null],"precipitation_sum":[null],"snowfall_sum":[null],"wind_speed_10m_max":[null]}}
        """.trimIndent()
        val dto = json.decodeFromString<ForecastResponseDto>(sampleJson)
        assertNotNull(dto.daily)
        assertEquals(1, dto.daily?.weatherCode?.size)
        assertNull(dto.daily?.weatherCode?.first())
        assertNull(dto.daily?.temperatureMax?.first())
        assertNull(dto.daily?.temperatureMin?.first())
        assertNull(dto.daily?.precipitationSum?.first())
        assertNull(dto.daily?.snowfallSum?.first())
        assertNull(dto.daily?.windSpeedMax?.first())
    }
}