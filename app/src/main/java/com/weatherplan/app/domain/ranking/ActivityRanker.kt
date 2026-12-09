package com.weatherplan.app.domain.ranking

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.WeatherData
import kotlin.math.max

object ActivityRanker {
    /**
     * Snow already on the ground is what makes skiing possible, so it carries the most
     * weight. Known-bare ground scores 0 however cold it is. Unknown depth is neutral.
     */
    fun skiingScore(day: WeatherData): Int {
        val depth = day.snowDepthMax
        if (depth != null && depth < 0.05) return 0          // nothing to ski on
        var points = 0
        if (depth != null) {
            points += when {
                depth >= 0.5 -> 40
                depth >= 0.2 -> 25
                else -> 10
            }
        }
        val snow = day.snowFallSum                               // fresh snow, cm
        if (snow != null) points += (snow * 4).toInt().coerceAtMost(20)
        val temp = day.temperatureMax
        if (temp != null) {
            points += when {
                temp <= 0 -> 20
                temp <= 5 -> 10
                else -> 0
            }
        }
        val wind = day.windSpeedMax
        if (wind != null && wind < 30) points += 20
        return points
    }

    /**
     * Waves are what make surfing possible. No wave data means inland (or unknown), and
     * a flat or dangerous sea means no surfing at all — nice weather can't make up for it.
     */
    fun surfingScore(day: WeatherData): Int {
        val waves = day.waveHeightMax ?: return 0               // metres
        var points = when {
            waves in 1.0..2.5 -> 50                              // ideal for most surfers
            waves in 0.5..1.0 || waves in 2.5..4.0 -> 25         // small, or big and experts-only
            else -> return 0                                     // flat or dangerous: unsurfable
        }
        val wind = day.windSpeedMax
        if (wind != null && wind < 20) points += 20              // light wind keeps waves clean
        val rain = day.precipitationSum
        if (rain != null && rain < 2) points += 15
        val temp = day.temperatureMax
        if (temp != null && temp >= 18) points += 15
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
        val aqi = day.airQualityMax                          // US AQI; unknown is neutral
        if (aqi != null) {
            points -= when {
                aqi > 150 -> 40                              // unhealthy for everyone
                aqi > 100 -> 25                              // unhealthy for sensitive groups
                aqi > 50 -> 10                               // moderate
                else -> 0
            }
        }
        return points.coerceAtLeast(0)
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
                // A day scoring 0 isn't a "best day" for anything, so don't name one.
                bestDate = scored.maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first?.date
            )
        }.sortedByDescending { it.score }
    }
}