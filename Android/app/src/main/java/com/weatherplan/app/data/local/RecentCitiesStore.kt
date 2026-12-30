package com.weatherplan.app.data.local

import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.repository.RecentCitiesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Storage shape, kept here so the domain model stays free of serialization annotations. */
@Serializable
private data class StoredCity(
    val id: Long,
    val name: String,
    val state: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val latitude: Double,
    val longitude: Double
)

/**
 * Keeps the last [maxSize] opened cities in a small JSON file. Lives in filesDir (not the
 * cache) because it's user history the system shouldn't clear.
 */
class RecentCitiesStore(
    private val file: File,
    private val json: Json,
    private val maxSize: Int = 5
) : RecentCitiesRepository {

    private val mutex = Mutex()   // two quick taps must not lose one of the writes

    override suspend fun getRecent(): List<CityLocation> = mutex.withLock { read() }

    override suspend fun add(city: CityLocation): List<CityLocation> = mutex.withLock {
        val updated = (listOf(city) + read().filterNot { it.id == city.id }).take(maxSize)
        withContext(Dispatchers.IO) {
            // Failing to save history must never break opening a city.
            runCatching { file.writeText(json.encodeToString(updated.map { it.toStored() })) }
        }
        updated
    }

    private suspend fun read(): List<CityLocation> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        // A corrupted file is treated as "no history".
        runCatching { json.decodeFromString<List<StoredCity>>(file.readText()).map { it.toDomain() } }
            .getOrDefault(emptyList())
    }

    private fun CityLocation.toStored() = StoredCity(id, name, state, country, countryCode, latitude, longitude)

    private fun StoredCity.toDomain() = CityLocation(
        id = id, name = name, state = state, country = country,
        countryCode = countryCode, latitude = latitude, longitude = longitude
    )
}
