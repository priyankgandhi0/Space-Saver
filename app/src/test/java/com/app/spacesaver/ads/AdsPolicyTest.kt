package com.app.spacesaver.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsPolicyTest {
    private val config = AdsConfig()
    private val start = 1_000_000L
    private val day = 20_000L
    private val ready = InterstitialState(sessionCount = 2)

    private fun can(
        state: InterstitialState = ready,
        cfg: AdsConfig = config,
        consent: Boolean = true,
        now: Long = start + 61_000,
    ) = AdsPolicy.canShowInterstitial(cfg, state, consent, start, now, day)

    @Test fun showsWhenAllRulesPass() = assertTrue(can())

    @Test fun neverInFirstSession() = assertFalse(can(ready.copy(sessionCount = 1)))

    @Test fun neverWithoutConsent() = assertFalse(can(consent = false))

    @Test fun needsSessionAge() = assertFalse(can(now = start + 59_000))

    @Test fun needsGapSinceLastAd() {
        val s = ready.copy(lastShownMs = start + 61_000)
        assertFalse(can(s, now = start + 61_000 + 179_000))
        assertTrue(can(s, now = start + 61_000 + 180_000))
    }

    @Test fun dailyCapStopsAds() {
        val s = ready.copy(dayKey = day, shownToday = 4, lastShownMs = 1)
        assertFalse(can(s))
    }

    @Test fun dailyCountResetsOnNewDay() {
        val s = ready.copy(dayKey = day - 1, shownToday = 4, lastShownMs = 1)
        assertTrue(can(s))
    }

    @Test fun offSwitchesWin() {
        assertFalse(can(cfg = config.copy(adsEnabled = false)))
        assertFalse(can(cfg = config.copy(interstitialEnabled = false)))
    }

    @Test fun remoteValuesCannotBeatHardLimits() {
        val c = config.copy(interstitialMinGapMs = 1_000, interstitialMaxPerDay = 99).clamped()
        assertEquals(120_000L, c.interstitialMinGapMs)
        assertEquals(6, c.interstitialMaxPerDay)
        // a 1 s gap from remote config is still treated as 120 s
        val s = ready.copy(lastShownMs = start + 61_000)
        assertFalse(can(s, cfg = config.copy(interstitialMinGapMs = 1_000), now = start + 61_000 + 100_000))
    }

    @Test fun afterShownCountsPerDay() {
        val a = AdsPolicy.afterShown(ready, 5, day)
        val b = AdsPolicy.afterShown(a, 9, day)
        assertEquals(2, b.shownToday)
        assertEquals(1, AdsPolicy.afterShown(b, 10, day + 1).shownToday)
    }

    @Test fun bannerAndNativeRespectAdFreeAndConsent() {
        assertTrue(AdsPolicy.bannerAllowed(config, consent = true, adFree = false))
        assertFalse(AdsPolicy.bannerAllowed(config, consent = true, adFree = true))
        assertFalse(AdsPolicy.nativeAllowed(config, consent = false, adFree = false))
    }
}
