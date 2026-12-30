package com.weatherplan.app.ui.plan

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.PlaceOutlook
import com.weatherplan.app.domain.model.DataError
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.ranking.ActivityRanker
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.repository.LocationProvider
import com.weatherplan.app.domain.repository.RecentCitiesRepository
import com.weatherplan.app.domain.usecase.GetPlaceOutlooks
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WeatherPlanViewModel(
    private val repository: WeatherRepository,
    private val recentCitiesRepository: RecentCitiesRepository,
    private val locationProvider: LocationProvider,
    private val getPlaceOutlooks: GetPlaceOutlooks = GetPlaceOutlooks(repository),
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {
    private val _uiState = MutableStateFlow<WeatherPlanUiState>(WeatherPlanUiState.Idle)
    val uiState: StateFlow<WeatherPlanUiState> = _uiState.asStateFlow()

    // Kept outside uiState: it belongs to the home screen and outlives every search.
    private val _recentCities = MutableStateFlow<List<CityLocation>>(emptyList())
    val recentCities: StateFlow<List<CityLocation>> = _recentCities.asStateFlow()

    // Best activity per city id as forecasts arrive. A null value means "tried and failed"; no key means still loading.
    private val outlooks = MutableStateFlow<Map<Long, PlaceOutlook?>>(emptyMap())
    private val outlookLoadedAt = mutableMapOf<Long, Long>()   // city id → when its score was fetched
    // Bumped each time opening a city writes its score, so a home batch started earlier can tell it's out of date.
    private var openedWrites = 0L
    private val openedWriteAt = mutableMapOf<Long, Long>()
    private var outlookJob: Job? = null
    private val nearby = MutableStateFlow<NearbyState>(NearbyState.NotRequested)
    private var nearbyLoadedAt = 0L

    /** Home screen: recent cities with live scores (best place first) and the "Near you" card. */
    val home: StateFlow<HomeState> = combine(_recentCities, outlooks, nearby) { recents, scores, near ->
        HomeState(
            // Stable sort: scored places by score, then not-yet-scored ones in recency order.
            places = recents.map { city ->
                val outlook = scores[city.id]
                PlaceItem(city, outlook?.best, loading = city.id !in scores, savedAtMillis = outlook?.savedAtMillis)
            }.sortedByDescending { it.best?.score ?: -1 },
            nearby = near
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    init {
        viewModelScope.launch {
            val recents = recentCitiesRepository.getRecent()
            _recentCities.value = recents
            onHomeShown()
        }
    }

    /**
     * The home screen is showing again (app resumed, or the search was cleared): refetch scores
     * that failed or are over 30 minutes old. Old scores stay visible until the new ones arrive.
     */
    fun onHomeShown() {
        if (outlookJob?.isActive == true) return
        outlookJob = viewModelScope.launch { loadOutlooks(_recentCities.value) }
    }

    /** Called with the permission result, and on every resume (the user may have changed it in Settings). */
    fun onLocationPermissionResult(granted: Boolean) {
        if (!granted) {
            nearby.value = NearbyState.Denied
            return
        }
        if (nearby.value is NearbyState.Loading) return
        // The user may have travelled since: refresh a stale card, keep a recent one.
        if (nearby.value is NearbyState.Ready && now() - nearbyLoadedAt < NEARBY_MAX_AGE_MILLIS) return
        loadNearby()
    }

    fun onRetryNearby() = loadNearby()

    private fun loadNearby() {
        nearby.value = NearbyState.Loading
        viewModelScope.launch {
            val city = locationProvider.currentCity()
            val outlook = city?.let { getPlaceOutlooks(listOf(it)).firstOrNull() }
            nearby.value = outlook?.let { NearbyState.Ready(it.city, it.best, it.today, it.savedAtMillis) } ?: NearbyState.Unavailable
            nearbyLoadedAt = now()
        }
    }

    private suspend fun loadOutlooks(cities: List<CityLocation>) {
        // Only fresh successes get a timestamp, so never-loaded, failed and offline-copy cities are always due.
        val due = cities.filter { city -> outlookLoadedAt[city.id]?.let { now() - it >= OUTLOOK_MAX_AGE_MILLIS } ?: true }
        if (due.isEmpty()) return
        val startedAt = openedWrites
        val loaded = getPlaceOutlooks(due)
        // A city opened while this batch was in flight already has a newer score: keep that one.
        val stillDue = due.filter { (openedWriteAt[it.id] ?: 0L) <= startedAt }
        val byId = loaded.associateBy { it.city.id }
        loaded.filter { it.city in stillDue && it.savedAtMillis == null }.forEach { outlookLoadedAt[it.city.id] = now() }
        outlooks.update { current -> current + stillDue.associate { it.id to byId[it.id] } }
    }

    /** A city's forecast couldn't be used: its home row should say so, not keep "checking". Keeps an older score. */
    private fun markOutlookFailed(city: CityLocation) {
        outlooks.update { if (it[city.id] != null) it else it + (city.id to null) }
    }

    // Every load (search or forecast) goes through this one job, so starting a new
    // request always cancels the previous one and a late reply can't overwrite newer state.
    private var currentJob: Job? = null

    private var lastAction: (() -> Unit)? = null

    fun onRetry() {
        lastAction?.invoke()
    }

    fun onQueryChanged(query: String){
        currentJob?.cancel()
        if (query.trim().length < 2){
            showHome()
            return
        }
        currentJob = viewModelScope.launch {
            delay(400)
            search(query)
        }
    }

    private suspend fun search(query: String){
        lastAction = { onSearch(query) }
        _uiState.value = WeatherPlanUiState.Loading
        repository.searchCities(query)
            .onSuccess { cities -> _uiState.value = WeatherPlanUiState.CityResults(cities)}
            .onFailure { _uiState.value = WeatherPlanUiState.Error(it.toMessageRes()) }
    }

    private fun showHome() {
        _uiState.value = WeatherPlanUiState.Idle
        onHomeShown()
    }

    fun onSearch(query: String) {
        currentJob?.cancel()
        if (query.isBlank()) {
            showHome()
            return
        }
        currentJob = viewModelScope.launch {search(query)}
    }

    fun onCitySelected(city: CityLocation) {
        // Separate from currentJob, so starting another load can't cancel saving the history.
        viewModelScope.launch { _recentCities.value = recentCitiesRepository.add(city) }
        lastAction = { onCitySelected(city) }
        currentJob?.cancel()
        _uiState.value = WeatherPlanUiState.Loading
        currentJob = viewModelScope.launch { loadForecast(city) }
    }

    fun onRefresh() {
        val current = _uiState.value as? WeatherPlanUiState.Rankings ?: return
        currentJob?.cancel()
        _uiState.value = current.copy(isRefreshing = true)
        currentJob = viewModelScope.launch { loadForecast(current.city) }
    }

    /** Ranks the activities for one day; tapping the same day again (or passing null) goes back to the week. */
    fun onDaySelected(date: String?) {
        val current = _uiState.value as? WeatherPlanUiState.Rankings ?: return
        val newDate = date?.takeIf { it != current.selectedDay?.day?.date }
        _uiState.value = current.copy(selectedDay = dayPlan(current.days, newDate))
    }

    // The ranker averages over the days it's given, so one day in = that day's scores.
    private fun dayPlan(days: List<WeatherData>, date: String?): DayPlan? =
        days.find { it.date == date && it.isComplete }?.let { DayPlan(it, ActivityRanker.rank(listOf(it))) }

    private suspend fun loadForecast(city: CityLocation) {
        repository.getDailyForecast(city.latitude, city.longitude)
            .onSuccess { forecast ->
                val days = forecast.days
                _uiState.value = if (days.none { it.isComplete }) {
                    markOutlookFailed(city)
                    WeatherPlanUiState.Error(R.string.error_no_forecast)   // nothing we can rank honestly
                } else {
                    // A refresh keeps the day picked *now* (it may have changed while loading), if the new forecast has it.
                    val keptDate = (_uiState.value as? WeatherPlanUiState.Rankings)?.selectedDay?.day?.date
                    val rankings = ActivityRanker.rank(days)
                    // Reuse this result for the city's home-screen score instead of fetching again.
                    outlooks.update { it + (city.id to PlaceOutlook(city, rankings.first(), savedAtMillis = forecast.cachedAtMillis)) }
                    if (!forecast.isFromCache) outlookLoadedAt[city.id] = now()
                    openedWriteAt[city.id] = ++openedWrites
                    WeatherPlanUiState.Rankings(
                        city = city,
                        rankings = rankings,
                        days = days,
                        isOffline = forecast.isFromCache,
                        savedAtMillis = forecast.cachedAtMillis,
                        selectedDay = dayPlan(days, keptDate)
                    )
                }
            }
            .onFailure { error ->
                _uiState.value = WeatherPlanUiState.Error(error.toMessageRes())
                markOutlookFailed(city)
            }
    }

    @StringRes
    private fun Throwable.toMessageRes(): Int = when (this) {
        is DataError.NoConnection -> R.string.error_no_connection
        is DataError.Server -> R.string.error_server
        else -> R.string.error_generic
    }

    private companion object {
        const val NEARBY_MAX_AGE_MILLIS = 30 * 60 * 1000L
        const val OUTLOOK_MAX_AGE_MILLIS = 30 * 60 * 1000L
    }
}
