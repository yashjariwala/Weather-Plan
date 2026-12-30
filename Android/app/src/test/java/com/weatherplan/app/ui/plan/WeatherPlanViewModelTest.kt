package com.weatherplan.app.ui.plan

import com.weatherplan.app.R
import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.Forecast
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.repository.LocationProvider
import com.weatherplan.app.domain.repository.RecentCitiesRepository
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

private class FakeLocationProvider : LocationProvider {
    var city: CityLocation? = null
    override suspend fun currentCity() = city
}

private class FakeRecentCities : RecentCitiesRepository {
    val saved = mutableListOf<CityLocation>()
    override suspend fun getRecent(): List<CityLocation> = saved.toList()
    override suspend fun add(city: CityLocation): List<CityLocation> {
        saved.removeAll { it.id == city.id }
        saved.add(0, city)
        return saved.toList()
    }
}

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
        val result = forecastResult   // what the server "sent" when asked, even if it arrives late
        forecastGate?.await()
        return result.map { Forecast(it, cachedAtMillis = if (forecastFromCache) SAVED_AT else null) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherPlanViewModelTest {
    private val repository = FakeWeatherRepository()
    private val recentCities = FakeRecentCities()
    private val location = FakeLocationProvider()
    private lateinit var viewModel: WeatherPlanViewModel
    private val mumbai = CityLocation(id = 1, name = "Mumbai", latitude = 19.07, longitude = 72.88)
    private val zermatt = CityLocation(id = 2, name = "Zermatt", latitude = 46.02, longitude = 7.75)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = WeatherPlanViewModel(repository, recentCities, location)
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
    fun `tapping a day ranks that day alone, tapping it again goes back to the week`() {
        val sunnyDay = WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)
        val stormyDay = WeatherData("2026-12-11", 65, 9.0, 4.0, 20.0, 0.0, 45.0)
        repository.forecastResult = Result.success(listOf(sunnyDay, stormyDay))
        viewModel.onCitySelected(mumbai)
        val week = (viewModel.uiState.value as WeatherPlanUiState.Rankings).rankings
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, week.first().activity)

        viewModel.onDaySelected("2026-12-11")
        val stormy = (viewModel.uiState.value as WeatherPlanUiState.Rankings).selectedDay!!
        assertEquals(stormyDay, stormy.day)
        assertEquals(Activity.INDOOR_SIGHTSEEING, stormy.rankings.first().activity)
        assertEquals(week, (viewModel.uiState.value as WeatherPlanUiState.Rankings).rankings)  // week untouched

        viewModel.onDaySelected("2026-12-11")
        assertEquals(null, (viewModel.uiState.value as WeatherPlanUiState.Rankings).selectedDay)
    }

    @Test
    fun `refresh keeps the selected day`() {
        val day = WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)
        repository.forecastResult = Result.success(listOf(day))
        viewModel.onCitySelected(mumbai)
        viewModel.onDaySelected("2026-12-10")

        viewModel.onRefresh()

        assertEquals("2026-12-10", (viewModel.uiState.value as WeatherPlanUiState.Rankings).selectedDay?.day?.date)
    }

    @Test
    fun `a day without forecast data cannot be selected`() {
        val complete = WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)
        val empty = WeatherData("2026-12-11", null, null, null, null, null, null)
        repository.forecastResult = Result.success(listOf(complete, empty))
        viewModel.onCitySelected(mumbai)

        viewModel.onDaySelected("2026-12-11")

        assertEquals(null, (viewModel.uiState.value as WeatherPlanUiState.Rankings).selectedDay)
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

    @Test
    fun `recent cities saved earlier are loaded at start`() = runTest {
        recentCities.saved.add(zermatt)
        val fresh = WeatherPlanViewModel(repository, recentCities, location)
        assertEquals(listOf(zermatt), fresh.recentCities.value)
    }

    @Test
    fun `opening a city records it as the most recent`() = runTest {
        viewModel.onCitySelected(mumbai)
        viewModel.onCitySelected(zermatt)
        assertEquals(listOf(zermatt, mumbai), viewModel.recentCities.value)
    }

    private val sunny = WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0)

    @Test
    fun `recent cities get their best activity this week`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.success(listOf(sunny))

        val fresh = WeatherPlanViewModel(repository, recentCities, location)

        val place = fresh.home.value.places.single()
        assertEquals(zermatt, place.city)
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, place.best?.activity)
    }

    @Test
    fun `a recent city whose forecast fails is still listed, without a score`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.failure(IOException("offline"))

        val fresh = WeatherPlanViewModel(repository, recentCities, location)

        assertEquals(listOf(PlaceItem(zermatt, null)), fresh.home.value.places)
    }

    @Test
    fun `opening a city reuses its ranking for the home screen score`() = runTest {
        repository.forecastResult = Result.success(listOf(sunny))
        viewModel.onCitySelected(mumbai)
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, viewModel.home.value.places.single().best?.activity)
    }

    @Test
    fun `near you starts by offering to use location`() {
        assertEquals(NearbyState.NotRequested, viewModel.home.value.nearby)
    }

    @Test
    fun `refusing location permission shows the denied state`() {
        viewModel.onLocationPermissionResult(granted = false)
        assertEquals(NearbyState.Denied, viewModel.home.value.nearby)
    }

    @Test
    fun `granting location shows the best activity where the user is`() = runTest {
        location.city = mumbai
        repository.forecastResult = Result.success(listOf(sunny))

        viewModel.onLocationPermissionResult(granted = true)

        val nearby = viewModel.home.value.nearby as NearbyState.Ready
        assertEquals(mumbai, nearby.city)
        assertEquals(sunny, nearby.today)   // today's weather comes with it, no extra request
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, nearby.best.activity)
    }

    @Test
    fun `no location fix shows unavailable, and retry can recover`() = runTest {
        location.city = null
        viewModel.onLocationPermissionResult(granted = true)
        assertEquals(NearbyState.Unavailable, viewModel.home.value.nearby)

        location.city = mumbai
        repository.forecastResult = Result.success(listOf(sunny))
        viewModel.onRetryNearby()
        assertTrue(viewModel.home.value.nearby is NearbyState.Ready)
    }

    @Test
    fun `near you refreshes on resume only once it is over 30 minutes old`() = runTest {
        var clock = 0L
        val vm = WeatherPlanViewModel(repository, recentCities, location, now = { clock })
        location.city = mumbai
        repository.forecastResult = Result.success(listOf(sunny))
        vm.onLocationPermissionResult(granted = true)

        location.city = zermatt                       // the user travels
        clock += 10 * 60 * 1000L
        vm.onLocationPermissionResult(granted = true) // resume after 10 min: keep the card
        assertEquals(mumbai, (vm.home.value.nearby as NearbyState.Ready).city)

        clock += 30 * 60 * 1000L
        vm.onLocationPermissionResult(granted = true) // resume after 40 min: refresh
        assertEquals(zermatt, (vm.home.value.nearby as NearbyState.Ready).city)
    }

    @Test
    fun `a recent city shows as loading until its forecast arrives`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.success(listOf(sunny))
        val gate = CompletableDeferred<Unit>()
        repository.forecastGate = gate

        val fresh = WeatherPlanViewModel(repository, recentCities, location)
        assertEquals(true, fresh.home.value.places.single().loading)

        gate.complete(Unit)
        assertEquals(false, fresh.home.value.places.single().loading)
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, fresh.home.value.places.single().best?.activity)
    }

    @Test
    fun `opening a city whose forecast fails marks its home row unavailable, not loading`() = runTest {
        repository.forecastResult = Result.failure(IOException("offline"))
        viewModel.onCitySelected(mumbai)
        assertEquals(PlaceItem(mumbai, best = null, loading = false), viewModel.home.value.places.single())
    }

    @Test
    fun `a forecast with no usable days marks the home row unavailable, not loading`() = runTest {
        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", null, null, null, null, null, null)))
        viewModel.onCitySelected(mumbai)
        assertEquals(WeatherPlanUiState.Error(R.string.error_no_forecast), viewModel.uiState.value)
        assertEquals(PlaceItem(mumbai, best = null, loading = false), viewModel.home.value.places.single())
    }

    @Test
    fun `home scores refresh once over 30 minutes old, keeping the old score meanwhile`() = runTest {
        var clock = 0L
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.success(listOf(sunny))
        val vm = WeatherPlanViewModel(repository, recentCities, location, now = { clock })
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, vm.home.value.places.single().best?.activity)

        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", 71, -5.0, -10.0, 0.0, 5.0, 10.0, snowDepthMax = 0.5)))
        clock += 10 * 60 * 1000L
        vm.onHomeShown()                                      // 10 min: still fresh, no refetch
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, vm.home.value.places.single().best?.activity)

        clock += 30 * 60 * 1000L
        val gate = CompletableDeferred<Unit>()
        repository.forecastGate = gate
        vm.onHomeShown()                                      // 40 min: refetch...
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, vm.home.value.places.single().best?.activity)  // ...old score shown meanwhile
        gate.complete(Unit)
        assertEquals(Activity.SKIING, vm.home.value.places.single().best?.activity)
    }

    @Test
    fun `a failed home score is retried when home is shown again`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.failure(IOException("offline"))
        val vm = WeatherPlanViewModel(repository, recentCities, location)
        assertEquals(null, vm.home.value.places.single().best)

        repository.forecastResult = Result.success(listOf(sunny))   // back online
        vm.onHomeShown()
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, vm.home.value.places.single().best?.activity)
    }

    @Test
    fun `clearing the search returns home and refreshes failed scores`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.failure(IOException("offline"))
        val vm = WeatherPlanViewModel(repository, recentCities, location)

        repository.forecastResult = Result.success(listOf(sunny))
        vm.onSearch("")
        assertEquals(WeatherPlanUiState.Idle, vm.uiState.value)
        assertEquals(Activity.OUTDOOR_SIGHTSEEING, vm.home.value.places.single().best?.activity)
    }

    @Test
    fun `a home score that was already loading does not overwrite a newer one from opening the city`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.success(listOf(sunny))        // what the home batch was sent
        val gate = CompletableDeferred<Unit>()
        repository.forecastGate = gate
        val vm = WeatherPlanViewModel(repository, recentCities, location) // batch in flight

        repository.forecastGate = null
        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", 71, -5.0, -10.0, 0.0, 5.0, 10.0, snowDepthMax = 0.5)))
        vm.onCitySelected(zermatt)                                        // newer data: skiing
        assertEquals(Activity.SKIING, vm.home.value.places.single().best?.activity)

        gate.complete(Unit)                                               // the older batch reply lands
        assertEquals(Activity.SKIING, vm.home.value.places.single().best?.activity)
    }

    @Test
    fun `a home score that was already loading does not overwrite a newer one from refreshing the city`() = runTest {
        var clock = 0L
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.success(listOf(sunny))
        val vm = WeatherPlanViewModel(repository, recentCities, location, now = { clock })
        vm.onCitySelected(zermatt)                                        // results open for Zermatt

        clock += 40 * 60 * 1000L                                          // home score is now stale
        val gate = CompletableDeferred<Unit>()
        repository.forecastGate = gate
        vm.onHomeShown()                                                  // batch starts with the old (sunny) data

        repository.forecastGate = null
        repository.forecastResult = Result.success(listOf(WeatherData("2026-12-10", 71, -5.0, -10.0, 0.0, 5.0, 10.0, snowDepthMax = 0.5)))
        vm.onRefresh()                                                    // pull-to-refresh gets newer data: skiing
        assertEquals(Activity.SKIING, vm.home.value.places.single().best?.activity)

        gate.complete(Unit)                                               // the older batch reply lands
        assertEquals(Activity.SKIING, vm.home.value.places.single().best?.activity)
    }

    @Test
    fun `picking a day while a refresh loads keeps the newer pick`() {
        val days = listOf(WeatherData("2026-12-10", 0, 22.0, 15.0, 0.0, 0.0, 10.0), WeatherData("2026-12-11", 0, 20.0, 12.0, 0.0, 0.0, 10.0))
        repository.forecastResult = Result.success(days)
        viewModel.onCitySelected(mumbai)
        viewModel.onDaySelected("2026-12-10")

        val gate = CompletableDeferred<Unit>()
        repository.forecastGate = gate
        viewModel.onRefresh()
        viewModel.onDaySelected("2026-12-11")   // user taps another day mid-refresh
        gate.complete(Unit)

        assertEquals("2026-12-11", (viewModel.uiState.value as WeatherPlanUiState.Rankings).selectedDay?.day?.date)
    }

    @Test
    fun `a home score from the offline cache says so and is retried next time home shows`() = runTest {
        recentCities.saved.add(zermatt)
        repository.forecastResult = Result.success(listOf(sunny))
        repository.forecastFromCache = true                     // offline: the repository fell back to its cache
        val vm = WeatherPlanViewModel(repository, recentCities, location)
        assertEquals(SAVED_AT, vm.home.value.places.single().savedAtMillis)

        repository.forecastFromCache = false                    // back online, well within 30 minutes
        vm.onHomeShown()
        assertEquals(null, vm.home.value.places.single().savedAtMillis)
    }
}
