package com.weatherplan.app.ui.plan

import androidx.annotation.StringRes
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation

sealed interface WeatherPlanUiState {
    data object Idle: WeatherPlanUiState
    data object Loading : WeatherPlanUiState
    data class CityResults(val cities: List<CityLocation>) : WeatherPlanUiState
    data class Rankings(
        val city: CityLocation,
        val rankings: List<ActivityRanking>,
        val isRefreshing: Boolean = false
    ) : WeatherPlanUiState
    data class Error(@StringRes val messageRes: Int) : WeatherPlanUiState
}