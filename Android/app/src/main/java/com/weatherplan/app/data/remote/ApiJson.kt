package com.weatherplan.app.data.remote

import kotlinx.serialization.json.Json

/** The one JSON configuration for API responses and the cache — shared so tests decode exactly like the app. */
val ApiJson = Json {
    ignoreUnknownKeys = true // the APIs send fields we don't use
    isLenient = false
}
