package com.weatherplan.app.domain.model

/** Daily forecast for a place. [isFromCache] is true when it came from the offline cache. */
data class Forecast(
    val days: List<WeatherData>,
    val isFromCache: Boolean = false
)
