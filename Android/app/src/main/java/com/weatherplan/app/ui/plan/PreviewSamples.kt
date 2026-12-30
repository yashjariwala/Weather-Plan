package com.weatherplan.app.ui.plan

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.domain.ranking.ActivityRanker

/** Realistic sample states shared by the previews and the screenshot tests. */
internal object PreviewSamples {
    private val zermatt = CityLocation(
        id = 1, name = "Zermatt", state = "Valais", country = "Switzerland",
        countryCode = "CH", latitude = 46.02, longitude = 7.75
    )

    private val days = listOf(
        Triple("2026-12-10", 85, 4.0), Triple("2026-12-11", 86, 4.0), Triple("2026-12-12", 0, 6.0),
        Triple("2026-12-13", 3, 3.0), Triple("2026-12-14", 61, 5.0), Triple("2026-12-15", 2, 2.0),
        Triple("2026-12-16", 71, 1.0)
    ).map { (date, code, temp) ->
        WeatherData(
            date = date, weatherCode = code, temperatureMax = temp, temperatureMin = temp - 5,
            precipitationSum = 0.4, snowFallSum = 1.0, windSpeedMax = 12.0, snowDepthMax = 0.21
        )
    }

    val rankings = WeatherPlanUiState.Rankings(
        city = zermatt,
        rankings = listOf(
            ActivityRanking(Activity.SKIING, 64, "2026-12-11"),
            ActivityRanking(Activity.INDOOR_SIGHTSEEING, 61, "2026-12-14"),
            ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 38, "2026-12-12"),
            ActivityRanking(Activity.SURFING, 0, null)
        ),
        days = days
    )

    /** Saturday tapped: the clear, mild day ranked on its own. */
    val rankingsDay = rankings.copy(selectedDay = days[2].let { DayPlan(it, ActivityRanker.rank(listOf(it))) })

    val home = HomeState(
        places = listOf(
            PlaceItem(zermatt, ActivityRanking(Activity.SKIING, 64, "2026-12-11")),
            PlaceItem(
                CityLocation(id = 5, name = "Lisbon", state = "Lisbon", country = "Portugal", countryCode = "PT", latitude = 38.72, longitude = -9.14),
                ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 58, "2026-12-12")
            ),
            PlaceItem(CityLocation(id = 4, name = "Mumbai", state = "Maharashtra", country = "India", countryCode = "IN", latitude = 19.07, longitude = 72.88))
        ),
        nearby = NearbyState.Ready(
            CityLocation(id = -1, name = "Pune", state = "Maharashtra", country = "India", countryCode = "IN", latitude = 18.52, longitude = 73.86),
            ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 71, "2026-12-13"),
            today = WeatherData("2026-12-10", 1, 29.0, 14.0, 0.0, 0.0, 9.0)
        )
    )

    val cityResults = WeatherPlanUiState.CityResults(
        listOf(
            zermatt,
            CityLocation(id = 2, name = "London", state = "England", country = "United Kingdom", countryCode = "GB", latitude = 51.5, longitude = -0.1),
            CityLocation(id = 3, name = "London", state = "Ontario", country = "Canada", countryCode = "CA", latitude = 42.9, longitude = -81.2)
        )
    )
}
