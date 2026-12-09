package com.weatherplan.app.ui.plan

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.ui.theme.WeatherPlanTheme

@Composable
private fun Screen(state: WeatherPlanUiState) = WeatherPlanTheme {
    WeatherPlanScreen(state = state, onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {})
}

@PreviewTest
@Preview(showBackground = true)
@Composable
fun IdleScreenshot() = Screen(WeatherPlanUiState.Idle)

@PreviewTest
@Preview(showBackground = true)
@Composable
fun ErrorScreenshot() = Screen(WeatherPlanUiState.Error(R.string.error_no_connection))

@PreviewTest
@Preview(showBackground = true)
@Composable
fun CityResultsScreenshot() = Screen(
    WeatherPlanUiState.CityResults(
        listOf(
            CityLocation(id = 1, name = "London", state = "England", country = "United Kingdom", latitude = 51.5, longitude = -0.1),
            CityLocation(id = 2, name = "London", state = "Ontario", country = "Canada", latitude = 42.9, longitude = -81.2)
        )
    )
)

@PreviewTest
@Preview(showBackground = true)
@Composable
fun RankingsScreenshot() = Screen(
    WeatherPlanUiState.Rankings(
        city = CityLocation(id = 1, name = "Zermatt", latitude = 46.0, longitude = 7.7),
        rankings = listOf(
            ActivityRanking(Activity.SKIING, 92, "2026-12-11"),
            ActivityRanking(Activity.INDOOR_SIGHTSEEING, 70, "2026-12-12"),
            ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 30, "2026-12-14"),
            ActivityRanking(Activity.SURFING, 10, null)
        )
    )
)