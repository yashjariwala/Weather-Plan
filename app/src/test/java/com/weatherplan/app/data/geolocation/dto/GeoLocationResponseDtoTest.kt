package com.weatherplan.app.data.geolocation.dto

import org.junit.Assert.assertNull
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GeoLocationResponseDtoTest {
    private val json = Json {
        ignoreUnknownKeys = true // Ignore extra fields
        isLenient = false
    }

    @Test
    fun `when valid json is provided `() {
        val sampleJson = """
            {"results":[{"id":1275339,"name":"Mumbai","latitude":19.07283,"longitude":72.88261,"elevation":8.0,"feature_code":"PPLA","country_code":"IN","admin1_id":1264418,"timezone":"Asia/Kolkata","population":12691836,"country_id":1269750,"country":"India","admin1":"Maharashtra"}],"generationtime_ms":0.120043755}
        """.trimIndent()
        val dto = json.decodeFromString<GeoLocationResponseDto>(sampleJson)
        val firstCity = dto.results?.firstOrNull()
        assertNotNull(firstCity)
        assertEquals(1275339L, firstCity?.id)
        assertEquals("Mumbai", firstCity?.name)
        assertEquals("IN", firstCity?.countryCode)
        assertEquals(8.0, firstCity!!.elevation!!, 0.001)
    }


    @Test
    fun `when provided city is not found`() {
        val sampleJson = """
            {
               "generationtime_ms": 0.42
            }
        """.trimIndent()
        val dto = json.decodeFromString<GeoLocationResponseDto>(sampleJson)
        assertNull(dto.results)
    }

    @Test
    fun `ignore extra data`() {
        val sampleJson = """
            {"results":[{"id":1275339,"name":"Mumbai","latitude":19.07283,"longitude":72.88261,"feature_code":"PPLA","admin1_id":1264418,"timezone":"Asia/Kolkata","population":12691836,"country_id":1269750,"country":"India","admin1":"Maharashtra"}],"generationtime_ms":0.120043755}
        """.trimIndent()

        val response = json.decodeFromString< GeoLocationResponseDto>(sampleJson)

        val city = response.results?.single()
        assertNotNull(city)
        assertEquals("Mumbai", city?.name)
        assertNull(city?.elevation)
        assertNull(city?.countryCode)
    }
}