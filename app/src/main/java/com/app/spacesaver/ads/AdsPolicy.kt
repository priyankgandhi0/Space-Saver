package com.app.spacesaver.ads

/** Ad settings that can later come from Remote Config. Built-in defaults are the safe values. */
data class AdsConfig(
    val adsEnabled: Boolean = true,
    val bannerEnabled: Boolean = true,
    val nativeEnabled: Boolean = true,
    val interstitialEnabled: Boolean = true,
    val rewardedEnabled: Boolean = true,
    val interstitialMinGapMs: Long = 180_000,
    val interstitialMaxPerDay: Int = 4,
) {
    companion object {
        const val FIRST_SESSION_ADS = false
        const val MIN_SESSION_AGE_MS = 60_000L

        /** Hard limits: remote values can never go past these. */
        const val HARD_MIN_GAP_MS = 120_000L
        const val HARD_MAX_PER_DAY = 6
    }

    /** Same config with the hard limits enforced. */
    fun clamped() = copy(
        interstitialMinGapMs = interstitialMinGapMs.coerceAtLeast(HARD_MIN_GAP_MS),
        interstitialMaxPerDay = interstitialMaxPerDay.coerceIn(0, HARD_MAX_PER_DAY),
    )
}

/** What the policy needs to know about the past. Stored by [AdsHistory]. */
data class InterstitialState(
    val lastShownMs: Long = 0L,
    val dayKey: Long = -1L,
    val shownToday: Int = 0,
    val sessionCount: Int = 0,
)

/**
 * Pure rules for when an interstitial may show. No Android types, so it is unit tested.
 * The caller must also check: a cleanup was completed, the user tapped Done, an ad is loaded.
 */
object AdsPolicy {
    fun canShowInterstitial(
        config: AdsConfig,
        state: InterstitialState,
        consentAllowsAds: Boolean,
        sessionStartMs: Long,
        nowMs: Long,
        todayKey: Long,
    ): Boolean {
        val c = config.clamped()
        if (!consentAllowsAds || !c.adsEnabled || !c.interstitialEnabled) return false
        if (!AdsConfig.FIRST_SESSION_ADS && state.sessionCount <= 1) return false
        if (nowMs - sessionStartMs < AdsConfig.MIN_SESSION_AGE_MS) return false
        if (state.lastShownMs != 0L && nowMs - state.lastShownMs < c.interstitialMinGapMs) return false
        val shownToday = if (state.dayKey == todayKey) state.shownToday else 0
        return shownToday < c.interstitialMaxPerDay
    }

    fun afterShown(state: InterstitialState, nowMs: Long, todayKey: Long) = state.copy(
        lastShownMs = nowMs,
        dayKey = todayKey,
        shownToday = (if (state.dayKey == todayKey) state.shownToday else 0) + 1,
    )

    fun bannerAllowed(config: AdsConfig, consent: Boolean, adFree: Boolean) =
        consent && !adFree && config.adsEnabled && config.bannerEnabled

    fun nativeAllowed(config: AdsConfig, consent: Boolean, adFree: Boolean) =
        consent && !adFree && config.adsEnabled && config.nativeEnabled
}
