package com.weatherplan.app.ui.plan

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
                state = WeatherPlanUiState.Error(R.string.error_search_cities),
                onSearch = {}, onQueryChanged = {}, onCitySelected = {},
                onRetry = { retried = true }
            )
        }

        val message = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.error_search_cities)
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
}
