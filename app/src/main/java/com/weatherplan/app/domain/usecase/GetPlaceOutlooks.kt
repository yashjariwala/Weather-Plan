package com.weatherplan.app.domain.usecase

import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.PlaceOutlook
import com.weatherplan.app.domain.ranking.ActivityRanker
import com.weatherplan.app.domain.repository.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Finds each place's best activity this week, best place first. Forecasts load in parallel,
 * at most [maxParallel] at a time to stay polite to the free API. A place whose forecast fails
 * or has no usable days is left out rather than failing the whole list.
 */
class GetPlaceOutlooks(
    private val repository: WeatherRepository,
    private val maxParallel: Int = 4
) {
    suspend operator fun invoke(cities: List<CityLocation>): List<PlaceOutlook> {
        val limit = Semaphore(maxParallel)
        return coroutineScope {
            cities.map { city ->
                async { limit.withPermit { outlookFor(city) } }
            }.awaitAll()
        }.filterNotNull().sortedByDescending { it.best.score }
    }

    private suspend fun outlookFor(city: CityLocation): PlaceOutlook? {
        val forecast = repository.getDailyForecast(city.latitude, city.longitude).getOrNull() ?: return null
        val days = forecast.days
        if (days.none { it.isComplete }) return null
        // Same ranking as the results screen, so both screens always agree.
        return PlaceOutlook(
            city,
            ActivityRanker.rank(days).first(),
            today = days.firstOrNull { it.isComplete },
            savedAtMillis = forecast.cachedAtMillis
        )
    }
}
