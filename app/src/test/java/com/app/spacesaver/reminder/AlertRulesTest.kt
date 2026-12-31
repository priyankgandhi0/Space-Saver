package com.app.spacesaver.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class AlertRulesTest {
    private val now = TimeUnit.DAYS.toMillis(100)
    private val day = TimeUnit.DAYS.toMillis(1)
    private val bigCache = AlertRules.CACHE_LIMIT_BYTES
    private val gb = 1_000_000_000L

    private fun pick(free: Long, cache: Long?, lastFull: Long = 0, lastCache: Long = 0) =
        AlertRules.pick(free, 2, cache, lastFull, lastCache, now)

    @Test fun lowBelowTheChosenLimit() {
        assertEquals(StorageAlert.AlmostFull, pick(free = 2 * gb - 1, cache = null))
        assertNull(pick(free = 2 * gb, cache = null))
    }

    @Test fun lowStorageComesBeforeCache() = assertEquals(StorageAlert.AlmostFull, pick(free = gb, cache = bigCache))

    @Test fun cacheFromTheLimit() {
        assertEquals(StorageAlert.CacheHigh, pick(free = 5 * gb, cache = bigCache))
        assertNull(pick(free = 5 * gb, cache = bigCache - 1))
    }

    @Test fun staysQuietAfterShowing() {
        assertNull(pick(free = gb, cache = null, lastFull = now - 2 * day))
        assertEquals(StorageAlert.AlmostFull, pick(free = gb, cache = null, lastFull = now - 3 * day))
        assertNull(pick(free = 5 * gb, cache = bigCache, lastCache = now - 6 * day))
    }

    @Test fun sliderRangeFollowsTheStorage() {
        assertEquals(8, AlertRules.maxFreeGb(16 * gb))
        assertEquals(2, AlertRules.defaultFreeGb(16 * gb))
        assertEquals(13, AlertRules.defaultFreeGb(128 * gb))
    }
}
