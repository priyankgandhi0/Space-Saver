package com.app.spacesaver.reminder

import java.util.concurrent.TimeUnit

enum class StorageAlert { AlmostFull, CacheHigh }

/** When an alert is worth a notification. Plain values in, so it can be unit tested. */
object AlertRules {
    private const val GB = 1_000_000_000L
    const val CACHE_LIMIT_BYTES = 1_000_000_000L

    /** How long each alert stays quiet after it was shown. */
    private val FULL_GAP_MS = TimeUnit.DAYS.toMillis(3)
    private val CACHE_GAP_MS = TimeUnit.DAYS.toMillis(7)

    /** The slider's top end: half the storage. */
    fun maxFreeGb(totalBytes: Long): Int = (totalBytes / GB / 2).toInt().coerceAtLeast(2)

    /** A tenth of the storage until the user chooses. */
    fun defaultFreeGb(totalBytes: Long): Int =
        ((totalBytes + 5 * GB) / (10 * GB)).toInt().coerceIn(1, maxFreeGb(totalBytes))

    /** At most one alert at a time; a full phone comes first. [cacheBytes] is null without Usage access. */
    fun pick(
        freeBytes: Long,
        freeLimitGb: Int,
        cacheBytes: Long?,
        lastFullMs: Long,
        lastCacheMs: Long,
        nowMs: Long,
    ): StorageAlert? = when {
        freeBytes < freeLimitGb * GB &&
            nowMs - lastFullMs >= FULL_GAP_MS -> StorageAlert.AlmostFull
        cacheBytes != null && cacheBytes >= CACHE_LIMIT_BYTES && nowMs - lastCacheMs >= CACHE_GAP_MS ->
            StorageAlert.CacheHigh
        else -> null
    }
}
