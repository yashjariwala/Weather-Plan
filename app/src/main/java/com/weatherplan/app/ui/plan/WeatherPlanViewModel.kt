package com.weatherplan.app.ui.plan

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.DataError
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
    private val outlooks = MutableStateFlow<Map<Long, ActivityRanking?>>(emptyMap())
    private val nearby = MutableStateFlow<NearbyState>(NearbyState.NotRequested)
    private var nearbyLoadedAt = 0L

    /** Home screen: recent cities with live scores (best place first) and the "Near you" card. */
    val home: StateFlow<HomeState> = combine(_recentCities, outlooks, nearby) { recents, scores, near ->
        HomeState(
            // Stable sort: scored places by score, then not-yet-scored ones in recency order.
            places = recents.map { PlaceItem(it, scores[it.id], loading = it.id !in scores) }.sortedByDescending { it.best?.score ?: -1 },
            nearby = near
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    init {
        viewModelScope.launch {
            val recents = recentCitiesRepository.getRecent()
            _recentCities.value = recents
            loadOutlooks(recents)
        }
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
            nearby.value = outlook?.let { NearbyState.Ready(it.city, it.best, it.today) } ?: NearbyState.Unavailable
            nearbyLoadedAt = now()
        }
    }

    private suspend fun loadOutlooks(cities: List<CityLocation>) {
        val missing = cities.filter { it.id !in outlooks.value }
        if (missing.isEmpty()) return
        val loaded = getPlaceOutlooks(missing)
        val bestById = loaded.associate { it.city.id to it.best }
        outlooks.update { current -> current + missing.associate { it.id to bestById[it.id] } }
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
            _uiState.value = WeatherPlanUiState.Idle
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

    fun onSearch(query: String) {
        currentJob?.cancel()
        if (query.isBlank()) {
            _uiState.value = WeatherPlanUiState.Idle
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

    private suspend fun loadForecast(city: CityLocation) {
        repository.getDailyForecast(city.latitude, city.longitude)
            .onSuccess { forecast ->
                val days = forecast.days
                _uiState.value = if (days.none { it.isComplete }) {
                    WeatherPlanUiState.Error(R.string.error_no_forecast)   // nothing we can rank honestly
                } else {
                    val rankings = ActivityRanker.rank(days)
                    // Reuse this result for the city's home-screen score instead of fetching again.
                    outlooks.update { it + (city.id to rankings.first()) }
                    WeatherPlanUiState.Rankings(
                        city = city,
                        rankings = rankings,
                        days = days,
                        isOffline = forecast.isFromCache,
                        savedAtMillis = forecast.cachedAtMillis
                    )
                }
            }
            .onFailure { error ->
                _uiState.value = WeatherPlanUiState.Error(error.toMessageRes())
                // Don't leave the home row "checking" forever; keep an older score if there is one.
                outlooks.update { if (city.id in it) it else it + (city.id to null) }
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
    }
}
