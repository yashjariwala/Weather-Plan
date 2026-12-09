package com.weatherplan.app.ui.plan

import com.weatherplan.app.domain.model.CityLocation

/**
 * First-launch suggestions, before the user has searched anything. Same ids and coordinates as
 * Open-Meteo's geocoding results, so they match the search results exactly.
 * No activity is attached: the real ranking comes from the forecast when the user opens one.
 */
internal val SuggestedCities = listOf(
    CityLocation(1275339, "Mumbai", "Maharashtra", "India", "IN", 19.07283, 72.88261),
    CityLocation(1273294, "Delhi", "National Capital Territory of Delhi", "India", "IN", 28.65195, 77.23149),
    CityLocation(1277333, "Bengaluru", "Karnataka", "India", "IN", 12.97194, 77.59369),
    CityLocation(1264527, "Chennai", "Tamil Nadu", "India", "IN", 13.08784, 80.27847)
)
