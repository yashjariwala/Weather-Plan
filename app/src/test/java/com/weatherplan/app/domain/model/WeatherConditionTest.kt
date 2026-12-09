package com.weatherplan.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherConditionTest {

    @Test
    fun `clear sky code maps to CLEAR`() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromCode(0))
    }

    @Test
    fun `snow and snow shower codes map to SNOW`() {
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromCode(71))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromCode(86))
    }

    @Test
    fun `rain shower code maps to RAIN`() {
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromCode(82))
    }

    @Test
    fun `thunderstorm codes map to THUNDERSTORM`() {
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromCode(95))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromCode(99))
    }

    @Test
    fun `missing or unknown code maps to UNKNOWN`() {
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromCode(null))
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromCode(42))
    }

    @Test
    fun `weather data exposes its condition`() {
        val day = WeatherData("2026-12-10", 71, -5.0, -10.0, 0.0, 5.0, 10.0)
        assertEquals(WeatherCondition.SNOW, day.condition)
    }
}
