package com.weatherplan.app.domain.model

/** Daily forecast for a place. [cachedAtMillis] is set when it came from the offline cache. */
data class Forecast(
    val days: List<WeatherData>,
    val cachedAtMillis: Long? = null
) {
    val isFromCache: Boolean get() = cachedAtMillis != null
}
