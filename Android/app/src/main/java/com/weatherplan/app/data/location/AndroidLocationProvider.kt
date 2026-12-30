package com.weatherplan.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.repository.LocationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * City-level location using only the platform (no Play Services dependency).
 * Coarse permission is enough: the forecast only needs the town, not the street.
 */
class AndroidLocationProvider(private val context: Context) : LocationProvider {

    override suspend fun currentCity(): CityLocation? {
        if (!hasPermission()) return null
        val location = runCatching { findLocation() }.getOrNull() ?: return null
        val address = withContext(Dispatchers.IO) { runCatching { reverseGeocode(location) }.getOrNull() }
        return CityLocation(
            id = CURRENT_LOCATION_ID,
            name = address?.locality ?: address?.subAdminArea ?: context.getString(R.string.your_location),
            state = address?.adminArea,
            country = address?.countryName,
            countryCode = address?.countryCode,
            latitude = location.latitude,
            longitude = location.longitude
        )
    }

    private fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * The newest recent fix from any provider (instant), otherwise a fresh fix for up to 10 s.
     * Newest, not first provider: a network fix from yesterday must not beat a GPS fix from now.
     */
    @SuppressLint("MissingPermission") // checked in hasPermission()
    private suspend fun findLocation(): Location? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { manager.isProviderEnabled(it) }
        val newest = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (newest != null && System.currentTimeMillis() - newest.time < MAX_FIX_AGE_MILLIS) return newest
        val provider = providers.firstOrNull() ?: return newest
        return withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    manager, provider, signal, ContextCompat.getMainExecutor(context)
                ) { location -> continuation.resume(location) }
            }
        } ?: newest?.takeIf { isUsableFallback(it.time, System.currentTimeMillis()) }
        // No fresh fix in time: a fix from the last couple of hours is still the right city;
        // anything older and the user may have travelled, so show "Couldn't find your location".
    }

    @Suppress("DEPRECATION") // the async API is Android 13+ only; this runs on Dispatchers.IO
    private fun reverseGeocode(location: Location) =
        if (Geocoder.isPresent()) {
            Geocoder(context, Locale.getDefault()).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
        } else {
            null
        }

    companion object {
        /** Not a Geocoding API id, so the current place never collides with a searched city. */
        const val CURRENT_LOCATION_ID = -1L

        /** Older than this, the user may have travelled: ask for a fresh fix. */
        private const val MAX_FIX_AGE_MILLIS = 30 * 60 * 1000L

        /** If a fresh fix times out, an older one is used only up to this age. */
        internal const val MAX_FALLBACK_AGE_MILLIS = 2 * 60 * 60 * 1000L

        internal fun isUsableFallback(fixTimeMillis: Long, nowMillis: Long) =
            nowMillis - fixTimeMillis <= MAX_FALLBACK_AGE_MILLIS
    }
}
