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

    private var searchJob : Job? = null

    private var lastAction: (() -> Unit)? = null

    fun onRetry() {
        lastAction?.invoke()
    }

    fun onQueryChanged(query: String){
        searchJob?.cancel()
        if (query.trim().length < 2){
            _uiState.value = WeatherPlanUiState.Idle
            return
        }
        searchJob = viewModelScope.launch {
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
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.value = WeatherPlanUiState.Idle
            return
        }
        searchJob = viewModelScope.launch {search(query)}
    }

    fun onCitySelected(city: CityLocation) {
        lastAction = { onCitySelected(city) }
        searchJob?.cancel()
        _uiState.value = WeatherPlanUiState.Loading
        viewModelScope.launch { loadForecast(city) }
    }

    fun onRefresh() {
        val current = _uiState.value as? WeatherPlanUiState.Rankings ?: return
        _uiState.value = current.copy(isRefreshing = true)
        viewModelScope.launch { loadForecast(current.city) }
    }

    private suspend fun loadForecast(city: CityLocation) {
        repository.getDailyForecast(city.latitude, city.longitude)
            .onSuccess { days -> _uiState.value = WeatherPlanUiState.Rankings(city, ActivityRanker.rank(days), days) }
            .onFailure { _uiState.value = WeatherPlanUiState.Error(it.toMessageRes()) }
    }

    @StringRes
    private fun Throwable.toMessageRes(): Int = when (this) {
        is DataError.NoConnection -> R.string.error_no_connection
        is DataError.Server -> R.string.error_server
        else -> R.string.error_generic
    }
}
