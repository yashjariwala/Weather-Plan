package com.weatherplan.app.domain.ranking

import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.ScoreReason
import com.weatherplan.app.domain.model.WeatherData
import kotlin.math.roundToInt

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
        // Graded, not a cliff: a dry, calm 12° day is still a good sightseeing day.
        points += when (day.temperatureMax) {
            null -> 0
            in 18.0..26.0 -> 40                                  // ideal
            in 12.0..30.0 -> 25                                  // cool or warm
            in 6.0..34.0 -> 10                                   // cold or hot, but doable
            else -> 0
        }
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

    /**
     * Indoors is the bad-weather plan: it wins only when outdoors is genuinely poor (outdoor < 50)
     * and is capped at 80, because a museum is never the *best* use of the weather.
     * Range 20..80.
     */
    fun indoorSightseeingScore(day: WeatherData): Int =
        20 + (0.6 * (100 - outdoorSightseeingScore(day))).roundToInt()

    /**
     * Why a day scores well for an activity, strongest factor first, at most three.
     * Mirrors the scoring rules above, so the explanation can't drift from the score.
     */
    fun reasons(activity: Activity, day: WeatherData): List<ScoreReason> {
        val t = day.temperatureMax
        val rain = day.precipitationSum
        val wind = day.windSpeedMax
        val factors = when (activity) {
            Activity.SKIING -> listOf(
                ((day.snowDepthMax ?: 0.0) >= 0.2) to ScoreReason.SNOW_COVER,
                ((day.snowFallSum ?: 0.0) >= 1.0) to ScoreReason.FRESH_SNOW,
                (t != null && t <= 0) to ScoreReason.COLD,
                (wind != null && wind < 30) to ScoreReason.LOW_WIND
            )
            Activity.SURFING -> listOf(
                (day.waveHeightMax?.let { it in 1.0..2.5 } == true) to ScoreReason.GOOD_WAVES,
                (day.waveHeightMax?.let { it in 0.5..4.0 && it !in 1.0..2.5 } == true) to ScoreReason.SURFABLE_WAVES,
                (wind != null && wind < 20) to ScoreReason.LOW_WIND,
                (rain != null && rain < 2) to ScoreReason.DRY,
                (t != null && t >= 18) to ScoreReason.WARM
            )
            Activity.OUTDOOR_SIGHTSEEING -> listOf(
                (t != null && t in 12.0..30.0) to ScoreReason.PLEASANT_TEMPERATURE,
                (rain != null && rain < 1) to ScoreReason.DRY,
                (wind != null && wind < 25) to ScoreReason.LOW_WIND,
                (day.weatherCode?.let { it in 0..3 } == true) to ScoreReason.CLEAR_SKIES,
                (day.airQualityMax?.let { it <= 50 } == true) to ScoreReason.CLEAN_AIR
            )
            // Indoors wins because outdoors is poor, so its reasons are the outdoor failures.
            Activity.INDOOR_SIGHTSEEING -> listOf(
                (rain != null && rain >= 5) to ScoreReason.HEAVY_RAIN,
                (rain != null && rain >= 1 && rain < 5) to ScoreReason.RAIN,
                (wind != null && wind >= 25) to ScoreReason.STRONG_WIND,
                (t != null && t !in 6.0..34.0) to ScoreReason.HARSH_TEMPERATURE,
                (day.airQualityMax?.let { it > 100 } == true) to ScoreReason.POOR_AIR
            )
        }
        return factors.filter { it.first }.map { it.second }.take(3)
    }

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
                bestDate = scored.maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first?.date,
                hasData = when (activity) {
                    // Without wave data surfing always scores 0: that's "unknown", not "bad".
                    Activity.SURFING -> usableDays.any { it.waveHeightMax != null }
                    else -> true
                }
            )
        }.sortedByDescending { it.score }
    }
}