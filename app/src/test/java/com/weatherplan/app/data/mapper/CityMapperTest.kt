package com.weatherplan.app.data.mapper

import com.weatherplan.app.data.geolocation.dto.CityResultDto
import com.weatherplan.app.data.geolocation.dto.GeoLocationResponseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.serialization.json.Json
import org.junit.Test

class CityMapperTest {
    private val json = Json {
        ignoreUnknownKeys = true // Ignore extra fields
        isLenient = false
    }

    @Test
    fun `when mapping happens clearly`(){
        val sampleJson ="""
            {"results":[{"id":1275339,"name":"Mumbai","latitude":19.07283,"longitude":72.88261,"elevation":8.0,"feature_code":"PPLA","country_code":"IN","admin1_id":1264418,"timezone":"Asia/Kolkata","population":12691836,"country_id":1269750,"country":"India","admin1":"Maharashtra"}],"generationtime_ms":0.120043755}
            """.trimIndent()

        val results  = json.decodeFromString<GeoLocationResponseDto>(sampleJson).results.orEmpty().first().toDomain()!!
        assertEquals(1275339L,results.id)
        assertEquals("Mumbai",results.name)
        assertEquals(19.07283, results.latitude, 0.001)
        assertEquals(72.88261, results.longitude, 0.001)
        assertEquals(8.0,results.elevation)
        assertEquals("IN", results.countryCode)
        assertEquals("India", results.country)
        assertEquals("Maharashtra", results.state)
    }

    @Test
    fun `when some values are null`(){
        val sampleJson ="""
            {"results":[{"id":1275339,"name":"Mumbai","latitude":19.07283,"longitude":72.88261,"feature_code":"PPLA","admin1_id":1264418,"timezone":"Asia/Kolkata","population":12691836,"country_id":1269750}],"generationtime_ms":0.120043755}
            """.trimIndent()

        val results  =
            json.decodeFromString<GeoLocationResponseDto>(sampleJson).results.orEmpty().first().toDomain()!!
        assertEquals(1275339L,results.id)
        assertEquals("Mumbai",results.name)
        assertEquals(19.07283, results.latitude, 0.001)
        assertEquals(72.88261, results.longitude, 0.001)
        assertNull(results.elevation)
        assertNull(results.countryCode)
        assertNull(results.country)
        assertNull(results.state)
    }

    @Test
    fun `when null value is recived`(){
        val nullableList : List<CityResultDto>?= null

        val result = nullableList.toDomainLocations()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `when latitude is missing then city is dropped`() {
        val sampleJson = """
        {"results":[
          {"id":1,"name":"Mumbai","latitude":19.07,"longitude":72.88},
          {"id":2,"name":"Nowhere","longitude":10.0}
        ]}
    """.trimIndent()

        val result = json.decodeFromString<GeoLocationResponseDto>(sampleJson).results.toDomainLocations()

        assertEquals(1, result.size)
        assertEquals("Mumbai", result[0].name)
    }
}