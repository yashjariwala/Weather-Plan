package com.weatherplan.app.domain.ranking

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.WeatherData
import kotlin.math.max

object ActivityRanker {
    fun skiingScore(day: WeatherData): Int {
        var points = 0
        val temp = day.temperatureMax
        if (temp != null) {
            points += when {
                temp <= 0 -> 40
                temp <= 5 -> 20
                else -> 0
            }
        }
        val snow = day.snowFallSum
        if (snow != null) points += (snow * 10).toInt().coerceAtMost(40)
        val wind = day.windSpeedMax
        if (wind != null && wind < 30) points += 20
        return points
    }

    fun surfingScore(day: WeatherData): Int {
        var points = 0
        val wind = day.windSpeedMax
        if (wind != null && wind in 15.0..35.0) points += 40
        val rain = day.precipitationSum
        if (rain != null && rain < 2) points += 30
        val temp = day.temperatureMax
        if (temp != null && temp >= 18) points += 30
        return points
    }

    fun outdoorSightseeingScore(day: WeatherData): Int {
        var points = 0
        val temp = day.temperatureMax
        if (temp != null && temp in 15.0..28.0) points += 40
        val rain = day.precipitationSum
        if (rain != null) {
            points += when {
                rain < 1 -> 30
                rain < 5 -> 15
                else -> 0
            }
        }
        val wind = day.windSpeedMax
        if (wind != null && wind < 25) points += 20
        val weatherCode = day.weatherCode
        if (weatherCode != null && weatherCode in 0..3) points += 10
        return points
    }

    fun indoorSightseeingScore(day: WeatherData): Int = max(40,(100-outdoorSightseeingScore(day)))

    fun scoreDay(activity: Activity,day: WeatherData): Int = when (activity){
        Activity.SKIING -> skiingScore(day)
        Activity.SURFING -> surfingScore(day)
        Activity.OUTDOOR_SIGHTSEEING -> outdoorSightseeingScore(day)
        Activity.INDOOR_SIGHTSEEING -> indoorSightseeingScore(day)
    }

    /**
     * Ranks activities over the days that have complete data. Incomplete days are
     * skipped rather than scored as 0, which would otherwise look like terrible
     * weather and wrongly push indoor sightseeing to the top.
     */
    fun rank(days: List<WeatherData>): List<ActivityRanking> {
        val usableDays = days.filter { it.isComplete }
        return Activity.entries.map { activity ->
            val scored = usableDays.map { day -> day to scoreDay(activity, day) }
            ActivityRanking(
                activity = activity,
                score = if (scored.isEmpty()) 0 else scored.sumOf { it.second } / scored.size,
                bestDate = scored.maxByOrNull { it.second }?.first?.date
            )
        }.sortedByDescending { it.score }
    }
}