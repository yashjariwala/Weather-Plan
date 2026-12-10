package com.weatherplan.app.data.location

import com.weatherplan.app.data.location.AndroidLocationProvider.Companion.MAX_FALLBACK_AGE_MILLIS
import com.weatherplan.app.data.location.AndroidLocationProvider.Companion.isUsableFallback
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rule for using an old fix when a fresh one times out (the platform calls need a device). */
class AndroidLocationProviderTest {
    private val now = 1_800_000_000_000L

    @Test
    fun `a fix from an hour ago is still used as a fallback`() {
        assertTrue(isUsableFallback(now - 60 * 60 * 1000L, now))
    }

    @Test
    fun `yesterday's fix is not used, the user may be in another city`() {
        assertFalse(isUsableFallback(now - 24 * 60 * 60 * 1000L, now))
    }

    @Test
    fun `the cut-off is inclusive`() {
        assertTrue(isUsableFallback(now - MAX_FALLBACK_AGE_MILLIS, now))
        assertFalse(isUsableFallback(now - MAX_FALLBACK_AGE_MILLIS - 1, now))
    }
}
