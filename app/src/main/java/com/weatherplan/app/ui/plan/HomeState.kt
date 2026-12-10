package com.weatherplan.app.ui.plan

import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.WeatherData

/** Everything the home screen shows before a search. */
data class HomeState(
    val places: List<PlaceItem> = emptyList(),
    val nearby: NearbyState = NearbyState.NotRequested
)

/** A recent city and its best activity this week; [best] is null while [loading] or if the forecast failed. */
data class PlaceItem(
    val city: CityLocation,
    val best: ActivityRanking? = null,
    val loading: Boolean = false,
    val savedAtMillis: Long? = null   // non-null: the score is from an offline copy saved then
)

sealed interface NearbyState {
    /** Permission not granted yet: offer "Use my location". */
    data object NotRequested : NearbyState
    /** The user said no: only the system settings can change that now. */
    data object Denied : NearbyState
    data object Loading : NearbyState
    data class Ready(
        val city: CityLocation,
        val best: ActivityRanking,
        val today: WeatherData? = null,
        val savedAtMillis: Long? = null   // non-null: offline copy
    ) : NearbyState
    /** Permission granted, but no location fix or no forecast. */
    data object Unavailable : NearbyState
}
