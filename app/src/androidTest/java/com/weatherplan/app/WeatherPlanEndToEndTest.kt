package com.weatherplan.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class WeatherPlanEndToEndTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun searchSelectCityAndSeeRankings() {
        composeRule.onNodeWithText("City").performTextInput("Zermatt")

        composeRule.waitUntilAtLeastOneExists(hasText("Switzerland", substring = true), timeoutMillis = 10_000)
        composeRule.onAllNodesWithText("Switzerland", substring = true).onFirst().performClick()

        composeRule.waitUntilAtLeastOneExists(hasText("Next 7 days in Zermatt"), timeoutMillis = 10_000)
        composeRule.onNodeWithText("Skiing", substring = true).assertExists()
    }
}
