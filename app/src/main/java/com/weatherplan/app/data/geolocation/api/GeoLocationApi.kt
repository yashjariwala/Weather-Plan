package com.weatherplan.app.data.geolocation.api

import com.weatherplan.app.data.geolocation.dto.GeoLocationResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

interface GeoLocationApi {
    @GET("v1/search")
    suspend fun searchCities(
        @Query("name") query: String,
        @Query("count") count: Int = 10,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json"
    ): GeoLocationResponseDto
}