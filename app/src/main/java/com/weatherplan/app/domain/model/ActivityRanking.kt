package com.weatherplan.app.domain.model

data class ActivityRanking(
    val activity: Activity,
    val score : Int,
    val bestDate: String?
)

