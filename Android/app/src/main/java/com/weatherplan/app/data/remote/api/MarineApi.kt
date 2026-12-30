package com.weatherplan.app.data.remote.api

import com.weatherplan.app.data.remote.dto.MarineResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

/** Open-Meteo Marine API. Inland locations get `null` wave heights. */
interface MarineApi {
    @GET("v1/marine")
    suspend fun getDailyWaves(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("daily") daily: String = "wave_height_max",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7
    ): MarineResponseDto
}
