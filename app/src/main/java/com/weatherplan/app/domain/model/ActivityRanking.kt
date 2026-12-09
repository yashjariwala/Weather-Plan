package com.weatherplan.app.domain.model

data class ActivityRanking(
    val activity: Activity,
    val score: Int,
    val bestDate: String?,
    /** False when the data this activity depends on (e.g. waves) was missing all week. */
    val hasData: Boolean = true
)
