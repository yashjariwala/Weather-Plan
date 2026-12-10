package com.weatherplan.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class WeatherPlanEndToEndTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun searchSelectCityAndSeeRankings() {
        composeRule.onNodeWithText(string(R.string.search_label)).performTextInput("Zermatt")

        composeRule.waitUntilAtLeastOneExists(hasText("Switzerland", substring = true), timeoutMillis = 10_000)
        composeRule.onAllNodesWithText("Switzerland", substring = true).onFirst().performClick()

        composeRule.waitUntilAtLeastOneExists(hasText(string(R.string.this_week_in)), timeoutMillis = 10_000)
        composeRule.onNodeWithText("Zermatt").assertExists()
        composeRule.onAllNodesWithText("Skiing", substring = true).onFirst().assertExists()   // summary, #1 card or a row

        // Back returns to the same search results
        composeRule.onNodeWithContentDescription(string(R.string.back)).performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Switzerland", substring = true), timeoutMillis = 10_000)
    }

    private fun string(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
