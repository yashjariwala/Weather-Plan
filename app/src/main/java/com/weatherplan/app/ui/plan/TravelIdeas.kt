package com.weatherplan.app.ui.plan

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.CityLocation

/** A hand-picked place shown on the home screen, one per activity. */
data class TravelIdea(val city: CityLocation, val activity: Activity)

/** Real Open-Meteo Geocoding ids, so a tile and a search result count as the same recent city. */
internal val TravelIdeas = listOf(
    TravelIdea(CityLocation(2657928, "Zermatt", "Valais", "Switzerland", "CH", 46.01998, 7.74863), Activity.SKIING),
    TravelIdea(CityLocation(3032797, "Biarritz", "New Aquitaine", "France", "FR", 43.48055, -1.55684), Activity.SURFING),
    TravelIdea(CityLocation(1857910, "Kyoto", "Kyoto", "Japan", "JP", 35.02107, 135.75385), Activity.OUTDOOR_SIGHTSEEING),
    TravelIdea(CityLocation(2643743, "London", "England", "United Kingdom", "GB", 51.50853, -0.12574), Activity.INDOOR_SIGHTSEEING)
)
