package com.weatherplan.app.data.local

import com.weatherplan.app.data.remote.dto.ForecastResponseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

/**
 * Keeps the last successful forecast per location as a JSON file, so the app can
 * still show rankings offline. Stores the raw API response so cached and fresh data
 * go through the same mapper.
 */
class ForecastCache(
    private val directory: File,
    private val json: Json
) {
    suspend fun save(latitude: Double, longitude: Double, forecast: ForecastResponseDto) {
        withContext(Dispatchers.IO) {
            // A failed write must never break a successful network response.
            runCatching { fileFor(latitude, longitude).writeText(json.encodeToString(forecast)) }
        }
    }

    suspend fun load(latitude: Double, longitude: Double): ForecastResponseDto? =
        withContext(Dispatchers.IO) {
            val file = fileFor(latitude, longitude)
            if (!file.exists()) return@withContext null
            // A corrupted file is treated as "nothing cached".
            runCatching { json.decodeFromString<ForecastResponseDto>(file.readText()) }.getOrNull()
        }

    // Rounded to ~1 km so tiny coordinate differences share one file.
    // Locale.US keeps "46.02" from becoming "46,02" on e.g. German devices.
    private fun fileFor(latitude: Double, longitude: Double) =
        File(directory, "forecast_%.2f_%.2f.json".format(Locale.US, latitude, longitude))
}
