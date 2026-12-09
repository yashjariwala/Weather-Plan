package com.weatherplan.app.ui.plan

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.CityLocation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.WeatherData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WeatherPlanScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mumbai = CityLocation(id = 1, name = "Mumbai", latitude = 19.07, longitude = 72.88)

    @Test
    fun tappingRetryCallsOnRetry() {
        var retried = false
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Error(R.string.error_no_connection),
                onSearch = {}, onQueryChanged = {}, onCitySelected = {},
                onRetry = { retried = true }
            )
        }

        val message = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.error_no_connection)
        composeRule.onNodeWithText(message).assertExists()
        composeRule.onNodeWithText("Retry").performClick()

        assertTrue(retried)
    }

    @Test
    fun tappingCityCallsOnCitySelected() {
        var selected: CityLocation? = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.CityResults(listOf(mumbai)),
                onSearch = {}, onQueryChanged = {}, onRetry = {},
                onCitySelected = { selected = it }
            )
        }

        composeRule.onNodeWithText("Mumbai").performClick()

        assertEquals(mumbai, selected)
    }

    @Test
    fun emptyResultsShowNoCitiesMessage() {
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.CityResults(emptyList()),
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {}
            )
        }

        composeRule.onNodeWithText(string(R.string.no_cities_found)).assertExists()
    }

    @Test
    fun clearButtonEmptiesFieldAndNotifiesViewModel() {
        var lastQuery: String? = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onCitySelected = {}, onRetry = {},
                onQueryChanged = { lastQuery = it }
            )
        }

        composeRule.onNodeWithText(string(R.string.search_label)).performTextInput("Mumbai")
        composeRule.onNodeWithContentDescription(string(R.string.search_clear)).performClick()

        composeRule.onNodeWithText(string(R.string.search_label)).assert(hasFieldText(""))
        composeRule.onNodeWithContentDescription(string(R.string.search_clear)).assertDoesNotExist()
        assertEquals("", lastQuery)
    }

    @Test
    fun typedTextSurvivesRotation() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {}
            )
        }

        composeRule.onNodeWithText(string(R.string.search_label)).performTextInput("Mumbai")
        restorationTester.emulateSavedInstanceStateRestore()   // what happens on rotation

        composeRule.onNodeWithText(string(R.string.search_label)).assert(hasFieldText("Mumbai"))
    }

    @Test
    fun offlineRankingsShowOfflineNotice() {
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Rankings(mumbai, emptyList(), isOffline = true),
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {}
            )
        }

        composeRule.onNodeWithText(string(R.string.offline_notice)).assertExists()
    }

    @Test
    fun tappingAnIdeaTileOpensThatCity() {
        var selected: CityLocation? = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onQueryChanged = {}, onRetry = {},
                onCitySelected = { selected = it }
            )
        }
        composeRule.onNodeWithText("Chennai").performClick()
        assertEquals(1264527L, selected?.id)   // same id as the search result, so recents dedupe
    }

    @Test
    fun yourPlacesShowLiveScoresAndCanBeReopened() {
        var selected: CityLocation? = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onQueryChanged = {}, onRetry = {},
                onCitySelected = { selected = it },
                home = HomeState(places = listOf(PlaceItem(mumbai, ActivityRanking(Activity.SURFING, 42, "2026-12-12"))))
            )
        }
        composeRule.onNodeWithText(string(R.string.your_places)).assertExists()
        composeRule.onNodeWithText(string(R.string.ideas_title)).assertDoesNotExist()   // only a first-launch fallback
        composeRule.onNodeWithContentDescription("Score 42 out of 100").assertExists()
        composeRule.onNodeWithText("Mumbai").performClick()
        assertEquals(mumbai, selected)
    }

    @Test
    fun nearYouAsksForLocationThenOpensTheCity() {
        var nearby: NearbyState by mutableStateOf(NearbyState.NotRequested)
        var asked = false
        var selected: CityLocation? = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onQueryChanged = {}, onRetry = {},
                onCitySelected = { selected = it },
                home = HomeState(nearby = nearby),
                onNearbyAction = { asked = true }
            )
        }
        composeRule.onNodeWithText(string(R.string.near_you_use)).performClick()
        assertTrue(asked)

        nearby = NearbyState.Ready(
            mumbai,
            ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 71, "2026-12-13"),
            today = WeatherData("2026-12-10", 0, 31.4, 22.0, 0.0, 0.0, 9.0)
        )
        composeRule.onNodeWithText("31°").assertExists()               // today's weather where the user is
        composeRule.onNodeWithText("Today · Low 22°").assertExists()
        composeRule.onNodeWithText("Near you · Mumbai").performClick()
        assertEquals(mumbai, selected)
    }

    @Test
    fun outdoorBestDayWithoutAirQualityShowsRainInstead() {
        val day = WeatherData("2026-12-14", 1, 22.0, 14.0, 0.4, 0.0, 10.0)   // airQualityMax = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Rankings(
                    mumbai,
                    listOf(ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 90, "2026-12-14")),
                    days = listOf(day)
                ),
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {}
            )
        }
        composeRule.onNodeWithText(string(R.string.stat_air)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.stat_rain)).assertExists()
        composeRule.onNodeWithText("0.4 mm").assertExists()
    }

    @Test
    fun bestPickExplainsWhyAndMissingDataIsNotCalledBadWeather() {
        val day = WeatherData("2026-12-14", 0, 22.0, 14.0, 0.0, 0.0, 10.0)
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Rankings(
                    mumbai,
                    listOf(
                        ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 90, "2026-12-14"),
                        ActivityRanking(Activity.SURFING, 0, null, hasData = false),
                        ActivityRanking(Activity.SKIING, 0, null)
                    ),
                    days = listOf(day)
                ),
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {}
            )
        }
        composeRule.onNodeWithText("90/100").assertExists()
        composeRule.onNodeWithText("Comfortable temperatures, dry weather and low wind.").assertExists()
        composeRule.onNodeWithText(string(R.string.no_data_surfing)).assertExists()   // unknown, not bad
        composeRule.onNodeWithText(string(R.string.no_good_day)).assertExists()       // skiing: known to be bad
    }

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun hasFieldText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
