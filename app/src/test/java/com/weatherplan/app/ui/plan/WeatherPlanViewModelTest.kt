package com.weatherplan.app.ui.plan

import com.weatherplan.app.R
import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.Forecast
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import com.weatherplan.app.domain.model.DataError
import java.io.IOException

private const val SAVED_AT = 1_796_900_000_000L

private class FakeWeatherRepository : WeatherRepository {
    var citiesResult: Result<List<CityLocation>> = Result.success(emptyList())
    var forecastResult: Result<List<WeatherData>> = Result.success(emptyList())
    var forecastFromCache = false

    // When set, forecast calls wait here — lets a test make a response arrive "late".
    var forecastGate: CompletableDeferred<Unit>? = null

    override suspend fun searchCities(query: String) = citiesResult

    override suspend fun getDailyForecast(
        latitude: Double,
        longitude: Double,
        timeZone: String
    ): Result<Forecast> {
        forecastGate?.await()
        return forecastResult.map { Forecast(it, cachedAtMillis = if (forecastFromCache) SAVED_AT else null) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherPlanViewModelTest {
    private val repository = FakeWeatherRepository()
    private lateinit var viewModel: WeatherPlanViewModel
    private val mumbai = CityLocation(id = 1, name = "Mumbai", latitude = 19.07, longitude = 72.88)
    private val zermatt = CityLocation(id = 2, name = "Zermatt", latitude = 46.02, longitude = 7.75)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = WeatherPlanViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is Idle`() {
        assertEquals(WeatherPlanUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `successful search shows city results`() {
        repository.citiesResult = Result.success(listOf(mumbai))
        viewModel.onSearch("Mumbai")
        assertEquals(WeatherPlanUiState.CityResults(listOf(mumbai)), viewModel.uiState.value)
    }

    @Test
    fun `failed search shows error`() {
        repository.citiesResult = Result.failure(DataError.NoConnection(IOException("offline")))
        viewModel.onSearch("Mumbai")
        assertEquals(WeatherPlanUiState.Error(R.string.error_no_connection), viewModel.uiState.value)
    }

    @Test
    fun `blank search returns to Idle`() {
        repository.citiesResult = Result.success(listOf(mumbai))
        viewModel.onSearch("Mumbai")
        viewModel.onSearch("   ")
        assertEquals(WeatherPlanUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `selecting a city shows ranked activities`() {
        val snowyDay = WeatherData("2026-12-10", 71, -5.0, -10.0, 0.0, 5.0, 10.0)
        repository.forecastResult = Result.success(listOf(snowyDay))
        viewModel.onCitySelected(mumbai)
        val state = viewModel.uiState.value as WeatherPlanUiState.Rankings
        assertEquals(mumbai, state.city)
        assertEquals(4, state.rankings.size)
        assertEquals(Activity.SKIING, state.rankings.first().activity)
        assertEquals(listOf(snowyDay), state.days)
    }

    @Test
    fun `forecast failure shows error`() {
        repository.forecastResult = Result.failure(DataError.NoConnection(IOException("offline")))
        viewModel.onCitySelected(mumbai)
        assertEquals(WeatherPlanUiState.Error(R.string.error_no_connection), viewModel.uiState.value)
    }

    @Test
    fun `typing waits for a pause before searching`() = runTest {
        repository.citiesResult = Result.success(listOf(mumbai))
        viewModel.onQueryChanged("Mumbai")
        assertEquals(WeatherPlanUiState.Idle, viewModel.uiState.value)
        advanceTimeBy(401)
        assertEquals(WeatherPlanUiState.CityResults(listOf(mumbai)), viewModel.uiState.value)
    }

    @Test
    fun `single character does not search`() = runTest {
        repository.citiesResult = Result.success(listOf(mumbai))
        viewModel.onQueryChanged("M")
        advanceTimeBy(1_000)
        assertEquals(WeatherPlanUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `retry after forecast failure loads rankings`() {
        repository.forecastResult = Result.failure(DataError.NoConnection(IOException()))
        viewModel.onCitySelected(mumbai)
        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)))
        viewModel.onRetry()
        assertTrue(viewModel.uiState.value is WeatherPlanUiState.Rankings)
    }

    @Test
    fun `refresh reloads rankings for the same city`() {
        val sunnyDay = WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)
        repository.forecastResult = Result.success(listOf(sunnyDay))
        viewModel.onCitySelected(mumbai)

        val snowyDay = WeatherData("2026-12-10", 71, -5.0, -10.0, 0.0, 5.0, 10.0)
        repository.forecastResult = Result.success(listOf(snowyDay))
        viewModel.onRefresh()

        val state = viewModel.uiState.value as WeatherPlanUiState.Rankings
        assertEquals(mumbai, state.city)
        assertEquals(Activity.SKIING, state.rankings.first().activity)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `refresh does nothing when no rankings are shown`() {
        viewModel.onRefresh()
        assertEquals(WeatherPlanUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `server failure shows service unavailable message`() {
        repository.forecastResult = Result.failure(DataError.Server(RuntimeException("HTTP 503")))
        viewModel.onCitySelected(mumbai)
        assertEquals(WeatherPlanUiState.Error(R.string.error_server), viewModel.uiState.value)
    }

    @Test
    fun `unexpected failure shows generic message`() {
        repository.forecastResult = Result.failure(DataError.Unknown(RuntimeException("boom")))
        viewModel.onCitySelected(mumbai)
        assertEquals(WeatherPlanUiState.Error(R.string.error_generic), viewModel.uiState.value)
    }

    @Test
    fun `late reply for a previous city does not overwrite the newer city`() {
        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)))
        val zermattReply = CompletableDeferred<Unit>()
        repository.forecastGate = zermattReply
        viewModel.onCitySelected(zermatt)          // waits for its reply

        repository.forecastGate = null
        viewModel.onCitySelected(mumbai)           // replies immediately

        zermattReply.complete(Unit)                // Zermatt's reply arrives late

        val state = viewModel.uiState.value as WeatherPlanUiState.Rankings
        assertEquals(mumbai, state.city)
    }

    @Test
    fun `searching while a forecast loads cancels the forecast`() {
        val forecastReply = CompletableDeferred<Unit>()
        repository.forecastGate = forecastReply
        viewModel.onCitySelected(zermatt)

        repository.citiesResult = Result.success(listOf(mumbai))
        viewModel.onSearch("Mumbai")

        forecastReply.complete(Unit)

        assertEquals(WeatherPlanUiState.CityResults(listOf(mumbai)), viewModel.uiState.value)
    }

    @Test
    fun `forecast with no usable days shows no forecast error`() {
        val emptyDay = WeatherData("2026-12-10", null, null, null, null, null, null)
        repository.forecastResult = Result.success(listOf(emptyDay))
        viewModel.onCitySelected(mumbai)
        assertEquals(WeatherPlanUiState.Error(R.string.error_no_forecast), viewModel.uiState.value)
    }

    @Test
    fun `empty forecast shows no forecast error`() {
        repository.forecastResult = Result.success(emptyList())
        viewModel.onCitySelected(mumbai)
        assertEquals(WeatherPlanUiState.Error(R.string.error_no_forecast), viewModel.uiState.value)
    }

    @Test
    fun `cached forecast is shown as offline rankings`() {
        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)))
        repository.forecastFromCache = true
        viewModel.onCitySelected(mumbai)

        val state = viewModel.uiState.value as WeatherPlanUiState.Rankings
        assertTrue(state.isOffline)
        assertEquals(SAVED_AT, state.savedAtMillis)
    }
}
