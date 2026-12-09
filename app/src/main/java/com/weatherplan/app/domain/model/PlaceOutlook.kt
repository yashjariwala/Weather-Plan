package com.weatherplan.app.domain.model

/** A place's best activity this week, e.g. Zermatt → Skiing 64 on Friday, plus today's forecast there. */
data class PlaceOutlook(val city: CityLocation, val best: ActivityRanking, val today: WeatherData? = null)
