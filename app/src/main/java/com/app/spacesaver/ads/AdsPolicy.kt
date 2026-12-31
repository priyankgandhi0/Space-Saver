package com.app.spacesaver.ads

/** Ad settings that can later come from Remote Config. Built-in defaults are the safe values. */
data class AdsConfig(
    val adsEnabled: Boolean = true,
    val bannerEnabled: Boolean = true,
    val nativeEnabled: Boolean = true,
    val interstitialEnabled: Boolean = true,
    val rewardedEnabled: Boolean = true,
    val appOpenEnabled: Boolean = true,
    val interstitialMinGapMs: Long = 180_000,
    val interstitialMaxPerDay: Int = 4,
    /** Ad unit IDs from Remote Config (`admob_android`). Blank means "not given". */
    val bannerUnitId: String = "",
    val nativeUnitId: String = "",
    val interstitialUnitId: String = "",
    val rewardedUnitId: String = "",
    val appOpenUnitId: String = "",
) {
    companion object {
        const val FIRST_SESSION_ADS = false
        const val MIN_SESSION_AGE_MS = 60_000L

        /** Hard limits: remote values can never go past these. */
        const val HARD_MIN_GAP_MS = 120_000L
        const val HARD_MAX_PER_DAY = 6
    }

    /** Same config with the hard limits enforced and malformed ad unit IDs dropped. */
    fun clamped() = copy(
        interstitialMinGapMs = interstitialMinGapMs.coerceAtLeast(HARD_MIN_GAP_MS),
        interstitialMaxPerDay = interstitialMaxPerDay.coerceIn(0, HARD_MAX_PER_DAY),
        bannerUnitId = bannerUnitId.trim().takeIf(AdsPolicy::isUnitId) ?: "",
        nativeUnitId = nativeUnitId.trim().takeIf(AdsPolicy::isUnitId) ?: "",
        interstitialUnitId = interstitialUnitId.trim().takeIf(AdsPolicy::isUnitId) ?: "",
        rewardedUnitId = rewardedUnitId.trim().takeIf(AdsPolicy::isUnitId) ?: "",
        appOpenUnitId = appOpenUnitId.trim().takeIf(AdsPolicy::isUnitId) ?: "",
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
    private const val DAY_MS = 86_400_000L
    private val UNIT_ID = Regex("ca-app-pub-\\d+/\\d+")

    /** True for a well-formed ad unit ID (`ca-app-pub-123/456`). */
    fun isUnitId(id: String): Boolean = UNIT_ID.matches(id)

    /** A loaded interstitial expires after 1 hour; stop trusting it a little earlier. */
    const val INTERSTITIAL_MAX_AGE_MS = 55 * 60_000L

    /** Day number in the user's own time zone, so "per day" resets at local midnight. */
    fun dayKey(nowMs: Long, utcOffsetMs: Long): Long = Math.floorDiv(nowMs + utcOffsetMs, DAY_MS)

    /** True when an interstitial loaded at [loadedAtMs] is too old to show. Same clock for both. */
    fun interstitialExpired(loadedAtMs: Long, nowMs: Long): Boolean =
        nowMs - loadedAtMs >= INTERSTITIAL_MAX_AGE_MS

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

    /** A full-screen ad on a fresh launch. Never before onboarding is finished, and not during ad-free time. */
    fun appOpenAllowed(config: AdsConfig, onboardingDone: Boolean, adFree: Boolean) =
        onboardingDone && !adFree && config.adsEnabled && config.appOpenEnabled && config.appOpenUnitId.isNotBlank()

    fun bannerAllowed(config: AdsConfig, consent: Boolean, adFree: Boolean) =
        consent && !adFree && config.adsEnabled && config.bannerEnabled

    fun nativeAllowed(config: AdsConfig, consent: Boolean, adFree: Boolean) =
        consent && !adFree && config.adsEnabled && config.nativeEnabled
}
