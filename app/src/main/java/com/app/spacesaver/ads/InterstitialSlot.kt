package com.app.spacesaver.ads

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One loaded ad that can be shown. [onShown] fires when it appears; [onFinished] when it ends or fails to show. */
interface ShowableAd<H> {
    fun show(host: H, onShown: () -> Unit, onFinished: () -> Unit)
}

/**
 * Holds the single preloaded interstitial and decides what happens on Done. No Google types, so the
 * show path is unit tested with fakes: one ad is never shown twice, an old ad is never shown, a show
 * is counted only when it appears, and the caller's continue block runs exactly once.
 */
class InterstitialSlot<H>(
    private val elapsedMs: () -> Long,
    private val scope: CoroutineScope,
    private val mayShow: suspend (H) -> Boolean,
    private val recordShown: suspend (H) -> Unit,
) {
    private var ad: ShowableAd<H>? = null
    private var loadedAt = 0L

    val hasAd: Boolean get() = ad != null

    /** Stores a freshly loaded ad. */
    fun offer(newAd: ShowableAd<H>) {
        ad = newAd
        loadedAt = elapsedMs()
    }

    fun clear() {
        ad = null
    }

    /** Drops the ad when it is too old to show. */
    fun dropIfExpired() {
        if (ad != null && AdsPolicy.interstitialExpired(loadedAt, elapsedMs())) ad = null
    }

    /** Shows the ad only if the rules allow it; otherwise (or when it ends or fails) runs [onContinue] once. */
    fun showThen(host: H, onContinue: () -> Unit) {
        var continued = false
        val next = {
            if (!continued) {
                continued = true
                onContinue()
            }
        }
        dropIfExpired() // too old to show; never counted
        val current = ad
        if (current == null) {
            next(); return
        }
        // Take the ad right away: a second tap on Done finds nothing, so one ad can never be
        // shown or counted twice.
        ad = null
        scope.launch {
            if (!mayShow(host)) {
                // Rules say not now: keep the ad for a later Done unless a newer one has loaded.
                if (ad == null) ad = current
                next(); return@launch
            }
            current.show(
                host,
                // Counted only when the ad really appears, so a failed show uses up nothing.
                onShown = { scope.launch { recordShown(host) } },
                onFinished = next,
            )
        }
    }
}
