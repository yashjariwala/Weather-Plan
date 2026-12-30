package com.weatherplan.app.ui.plan

import androidx.annotation.StringRes
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.WeatherData

sealed interface WeatherPlanUiState {
    data object Idle: WeatherPlanUiState
    data object Loading : WeatherPlanUiState
    data class CityResults(val cities: List<CityLocation>) : WeatherPlanUiState
    data class Rankings(
        val city: CityLocation,
        val rankings: List<ActivityRanking>,
        val days: List<WeatherData> = emptyList(),
        val isRefreshing: Boolean = false,
        val isOffline: Boolean = false,
        val savedAtMillis: Long? = null,   // when the offline data was fetched
        val selectedDay: DayPlan? = null   // null = ranked for the whole week
    ) : WeatherPlanUiState
    data class Error(@StringRes val messageRes: Int) : WeatherPlanUiState
}

/** The four activities ranked for one tapped day instead of the whole week. */
data class DayPlan(val day: WeatherData, val rankings: List<ActivityRanking>)