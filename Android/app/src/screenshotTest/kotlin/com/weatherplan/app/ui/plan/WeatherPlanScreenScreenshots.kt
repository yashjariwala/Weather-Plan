package com.weatherplan.app.ui.plan

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.Activity

@PreviewTest
@Preview(widthDp = 380, heightDp = 800)
@Composable
fun IdleScreenshot() = PreviewScreen(WeatherPlanUiState.Idle, PreviewSamples.home)

@PreviewTest
@Preview(widthDp = 380, heightDp = 800)
@Composable
fun ErrorScreenshot() = PreviewScreen(WeatherPlanUiState.Error(R.string.error_no_connection))

@PreviewTest
@Preview(widthDp = 380, heightDp = 800)
@Composable
fun CityResultsScreenshot() = PreviewScreen(PreviewSamples.cityResults)

@PreviewTest
@Preview(widthDp = 380, heightDp = 800)
@Composable
fun RankingsScreenshot() = PreviewScreen(PreviewSamples.rankings)

@PreviewTest
@Preview(widthDp = 380, heightDp = 800)
@Composable
fun RankingsDaySelectedScreenshot() = PreviewScreen(PreviewSamples.rankingsDay)

@PreviewTest
@Preview(widthDp = 380, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun RankingsDarkScreenshot() = PreviewScreen(PreviewSamples.rankings.copy(isOffline = true))

@PreviewTest
@Preview(widthDp = 380, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CityResultsDarkScreenshot() = PreviewScreen(PreviewSamples.cityResults)

@PreviewTest
@Preview(widthDp = 380, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun IdleDarkScreenshot() = PreviewScreen(WeatherPlanUiState.Idle, PreviewSamples.home)

@PreviewTest
@Preview(widthDp = 380, heightDp = 800)
@Composable
fun IdleFirstLaunchScreenshot() = PreviewScreen(WeatherPlanUiState.Idle)

// Small phone with the system font at 150%: nothing should clip or overlap.
@PreviewTest
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
fun IdleSmallLargeFontScreenshot() = PreviewScreen(WeatherPlanUiState.Idle, PreviewSamples.home)

@PreviewTest
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
fun RankingsSmallLargeFontScreenshot() = PreviewScreen(
    // Longest activity name on top: the worst case for wrapping.
    PreviewSamples.rankings.let { it.copy(rankings = it.rankings.sortedByDescending { r -> r.activity == Activity.OUTDOOR_SIGHTSEEING }) }
)
