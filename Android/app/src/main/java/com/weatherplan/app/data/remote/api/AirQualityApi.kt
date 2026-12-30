package com.weatherplan.app.data.remote.api

import com.weatherplan.app.data.remote.dto.AirQualityResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

/** Open-Meteo Air Quality API. Hourly only, and covers about 5 days (later hours are null). */
interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun getHourlyAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "us_aqi",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7
    ): AirQualityResponseDto
}
