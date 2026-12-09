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

        composeRule.onNodeWithText("City").performTextInput("Mumbai")
        composeRule.onNodeWithContentDescription(string(R.string.search_clear)).performClick()

        composeRule.onNodeWithText("City").assert(hasFieldText(""))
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

        composeRule.onNodeWithText("City").performTextInput("Mumbai")
        restorationTester.emulateSavedInstanceStateRestore()   // what happens on rotation

        composeRule.onNodeWithText("City").assert(hasFieldText("Mumbai"))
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

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun hasFieldText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
