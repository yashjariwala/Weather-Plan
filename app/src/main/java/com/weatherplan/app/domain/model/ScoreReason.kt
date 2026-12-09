package com.weatherplan.app.domain.model

/** A plain-language factor behind a day's score, e.g. "snow cover" or "low wind". */
enum class ScoreReason {
    SNOW_COVER, FRESH_SNOW, COLD, LOW_WIND, GOOD_WAVES, SURFABLE_WAVES, DRY, WARM,
    PLEASANT_TEMPERATURE, CLEAR_SKIES, CLEAN_AIR,
    HEAVY_RAIN, RAIN, STRONG_WIND, HARSH_TEMPERATURE, POOR_AIR
}
