package com.weatherplan.app.ui.plan

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.DataError
import com.weatherplan.app.domain.ranking.ActivityRanker
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherPlanViewModel(private val repository: WeatherRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<WeatherPlanUiState>(WeatherPlanUiState.Idle)
    val uiState: StateFlow<WeatherPlanUiState> = _uiState.asStateFlow()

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
                    WeatherPlanUiState.Rankings(
                        city = city,
                        rankings = ActivityRanker.rank(days),
                        days = days,
                        isOffline = forecast.isFromCache,
                        savedAtMillis = forecast.cachedAtMillis
                    )
                }
            }
            .onFailure { _uiState.value = WeatherPlanUiState.Error(it.toMessageRes()) }
    }

    @StringRes
    private fun Throwable.toMessageRes(): Int = when (this) {
        is DataError.NoConnection -> R.string.error_no_connection
        is DataError.Server -> R.string.error_server
        else -> R.string.error_generic
    }
}
