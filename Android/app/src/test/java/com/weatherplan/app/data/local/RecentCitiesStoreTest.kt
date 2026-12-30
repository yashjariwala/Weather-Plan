package com.weatherplan.app.data.local

import com.weatherplan.app.domain.model.CityLocation
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecentCitiesStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun store() = RecentCitiesStore(java.io.File(tempFolder.root, "recent.json"), Json, maxSize = 3)

    private fun city(id: Long, name: String = "City $id") =
        CityLocation(id = id, name = name, country = "Country", countryCode = "CC", latitude = 1.0, longitude = 2.0)

    @Test
    fun `nothing saved gives an empty list`() = runTest {
        assertEquals(emptyList<CityLocation>(), store().getRecent())
    }

    @Test
    fun `newest city comes first`() = runTest {
        val store = store()
        store.add(city(1))
        val recent = store.add(city(2))
        assertEquals(listOf(2L, 1L), recent.map { it.id })
    }

    @Test
    fun `opening a city again moves it to the front without duplicating it`() = runTest {
        val store = store()
        store.add(city(1)); store.add(city(2))
        assertEquals(listOf(1L, 2L), store.add(city(1)).map { it.id })
    }

    @Test
    fun `keeps only the newest cities up to the limit`() = runTest {
        val store = store()
        (1L..4L).forEach { store.add(city(it)) }
        assertEquals(listOf(4L, 3L, 2L), store.getRecent().map { it.id })
    }

    @Test
    fun `history survives an app restart with all fields`() = runTest {
        val zermatt = CityLocation(2657928, "Zermatt", "Valais", "Switzerland", "CH", 46.02, 7.75)
        store().add(zermatt)
        assertEquals(listOf(zermatt), store().getRecent())   // a new instance reads the file
    }

    @Test
    fun `corrupted file is treated as no history`() = runTest {
        java.io.File(tempFolder.root, "recent.json").writeText("{ not json")
        assertEquals(emptyList<CityLocation>(), store().getRecent())
    }
}
