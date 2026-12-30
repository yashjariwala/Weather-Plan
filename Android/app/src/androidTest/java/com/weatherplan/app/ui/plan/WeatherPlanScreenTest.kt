package com.weatherplan.app.ui.plan

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.espresso.Espresso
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

    @Test
    fun tappingADayRanksThatDayAndWholeWeekGoesBack() {
        val sunny = WeatherData("2026-12-14", 0, 22.0, 14.0, 0.0, 0.0, 10.0)
        val stormy = WeatherData("2026-12-15", 65, 9.0, 4.0, 20.0, 0.0, 45.0)
        val week = WeatherPlanUiState.Rankings(
            mumbai,
            listOf(ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 60, "2026-12-14"), ActivityRanking(Activity.INDOOR_SIGHTSEEING, 50, "2026-12-15")),
            days = listOf(sunny, stormy)
        )
        val picked = mutableListOf<String?>()
        var state by mutableStateOf(week)
        composeRule.setContent {
            WeatherPlanScreen(
                state = state,
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {},
                onDaySelected = { picked += it }
            )
        }
        composeRule.onNodeWithText(string(R.string.tap_a_day)).assertExists()
        composeRule.onNodeWithText("15").performClick()
        assertEquals(listOf<String?>("2026-12-15"), picked)

        // What the ViewModel answers with: the stormy day ranked on its own.
        state = week.copy(selectedDay = DayPlan(stormy, listOf(ActivityRanking(Activity.INDOOR_SIGHTSEEING, 74, "2026-12-15"))))
        composeRule.onNodeWithText("#1 · Best on", substring = true).assertExists()               // the card
        composeRule.onNodeWithText("74/100").assertExists()
        composeRule.onNodeWithText("Heavy rain outside", substring = true, ignoreCase = true).assertExists()
        composeRule.onNodeWithText(string(R.string.whole_week)).performClick()
        assertEquals(listOf("2026-12-15", null), picked)
    }

    @Test
    fun refreshAndBackButtonsOnResults() {
        var refreshed = false
        var backTo: String? = null
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Rankings(mumbai, listOf(ActivityRanking(Activity.INDOOR_SIGHTSEEING, 50, null))),
                onSearch = { backTo = it }, onQueryChanged = {}, onCitySelected = {}, onRetry = {},
                onRefresh = { refreshed = true }
            )
        }
        composeRule.onNodeWithContentDescription(string(R.string.refresh)).performClick()
        assertTrue(refreshed)
        composeRule.onNodeWithContentDescription(string(R.string.back)).performClick()
        assertEquals("", backTo)   // back re-runs the (empty) search, landing on home
    }

    @Test
    fun systemBackLeavesAPickedDayBeforeLeavingTheScreen() {
        val day = WeatherData("2026-12-14", 0, 22.0, 14.0, 0.0, 0.0, 10.0)
        val week = WeatherPlanUiState.Rankings(mumbai, listOf(ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 60, "2026-12-14")), days = listOf(day))
        var state by mutableStateOf(week.copy(selectedDay = DayPlan(day, week.rankings)))
        var leftScreen = false
        composeRule.setContent {
            WeatherPlanScreen(
                state = state,
                onSearch = { leftScreen = true }, onQueryChanged = {}, onCitySelected = {}, onRetry = {},
                onDaySelected = { if (it == null) state = week }
            )
        }
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertEquals(null, state.selectedDay)   // first back: back to the whole week
        assertTrue(!leftScreen)

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTrue(leftScreen)                  // second back: leaves the results
    }

    @Test
    fun nearYouDeniedAndUnavailableRowsAreActionable() {
        var nearby: NearbyState by mutableStateOf(NearbyState.Denied)
        var actions = 0
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {},
                home = HomeState(nearby = nearby),
                onNearbyAction = { actions++ }
            )
        }
        composeRule.onNodeWithText(string(R.string.near_you_settings)).performClick()   // opens app settings
        nearby = NearbyState.Unavailable
        composeRule.onNodeWithText(string(R.string.retry)).performClick()
        assertEquals(2, actions)
    }

    @Test
    fun weatherBlockShowsTodayThenFollowsTheTappedDay() {
        val today = WeatherData("2026-12-14", 0, 22.0, 14.0, 0.4, 0.0, 10.0)            // no AQI forecast
        val stormy = WeatherData("2026-12-15", 65, 9.0, 4.0, 20.0, 0.0, 45.0, airQualityMax = 42)
        val week = WeatherPlanUiState.Rankings(
            mumbai, listOf(ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 60, "2026-12-14")), days = listOf(today, stormy)
        )
        var state by mutableStateOf(week)
        composeRule.setContent {
            WeatherPlanScreen(state = state, onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {})
        }
        composeRule.onNodeWithText(string(R.string.today)).assertExists()
        composeRule.onNodeWithText("22° / 14°").assertExists()
        composeRule.onNodeWithText("0.4 mm").assertExists()
        composeRule.onNodeWithText(string(R.string.stat_snowfall)).assertDoesNotExist()  // no snow this week: no snow rows

        state = week.copy(selectedDay = DayPlan(stormy, week.rankings))
        composeRule.onNodeWithText(string(R.string.today)).assertDoesNotExist()
        composeRule.onNodeWithText("9° / 4°").assertExists()
        composeRule.onNodeWithText("22° / 14°").assertDoesNotExist()   // one weather block, not two
        composeRule.onNodeWithText("20.0 mm").assertExists()
        composeRule.onNodeWithText("42").assertExists()                  // shown once: the card has no weather numbers
    }

    @Test
    fun anOfflineHomeScoreSaysHowOldItIs() {
        composeRule.setContent {
            WeatherPlanScreen(
                state = WeatherPlanUiState.Idle,
                onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {},
                home = HomeState(
                    places = listOf(
                        PlaceItem(
                            mumbai, ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 71, "2026-12-13"),
                            savedAtMillis = System.currentTimeMillis() - 3 * 60 * 60 * 1000L
                        )
                    )
                )
            )
        }
        composeRule.onNodeWithText("offline, saved 3 hours ago", substring = true).assertExists()
    }

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun hasFieldText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
