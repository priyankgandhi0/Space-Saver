package com.app.spacesaver.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsConfigParserTest {
    private val defaults = AdsConfig().clamped()

    @Test fun missingValuesGiveTheBuiltInDefaults() {
        assertEquals(defaults, AdsConfigParser.parse(null, null))
        assertEquals(defaults, AdsConfigParser.parse("", ""))
    }

    @Test fun badJsonGivesTheBuiltInDefaults() {
        assertEquals(defaults, AdsConfigParser.parse("{not json", "[1,2"))
    }

    @Test fun adsFlagsAreRead() {
        val c = AdsConfigParser.parse(
            """{"ads_enabled":true,"banner_enabled":false,"native_enabled":false,
               "interstitial_enabled":false,"rewarded_enabled":false,
               "interstitial_min_gap_ms":300000,"interstitial_max_per_day":2}""",
            null,
        )
        assertTrue(c.adsEnabled)
        assertFalse(c.bannerEnabled)
        assertFalse(c.nativeEnabled)
        assertFalse(c.interstitialEnabled)
        assertFalse(c.rewardedEnabled)
        assertEquals(300_000L, c.interstitialMinGapMs)
        assertEquals(2, c.interstitialMaxPerDay)
    }

    @Test fun keysFromTheOtherAppsAreIgnored() {
        val c = AdsConfigParser.parse(
            """{"home_banner_enabled":false,"test_device_ids":"ABC"}""",
            null,
        )
        assertEquals(defaults, c)
    }

    @Test fun appOpenIsReadUnderEitherName() {
        assertFalse(AdsConfigParser.parse("""{"app_open_enabled":false}""", null).appOpenEnabled)
        assertFalse(AdsConfigParser.parse("""{"app_open_ad_enabled":false}""", null).appOpenEnabled)
        val c = AdsConfigParser.parse(null, """{"app_open_ad_unit_id":"ca-app-pub-1/55"}""")
        assertEquals("ca-app-pub-1/55", c.appOpenUnitId)
    }

    @Test fun launchAdNeedsOnboardingAUnitAndNoAdFreeTime() {
        val c = AdsConfig(appOpenUnitId = "ca-app-pub-1/55")
        assertTrue(AdsPolicy.appOpenAllowed(c, onboardingDone = true, adFree = false))
        assertFalse(AdsPolicy.appOpenAllowed(c, onboardingDone = false, adFree = false))
        assertFalse(AdsPolicy.appOpenAllowed(c, onboardingDone = true, adFree = true))
        assertFalse(AdsPolicy.appOpenAllowed(AdsConfig(), onboardingDone = true, adFree = false))
    }

    @Test fun admobDisabledSwitchesEverythingOff() {
        val c = AdsConfigParser.parse("""{"ads_enabled":true}""", """{"enabled":false,"environment":"dev"}""")
        assertFalse(c.adsEnabled)
    }

    @Test fun adsEnabledFalseSwitchesEverythingOff() {
        val c = AdsConfigParser.parse("""{"ads_enabled":false}""", """{"enabled":true}""")
        assertFalse(c.adsEnabled)
    }

    @Test fun admobJsonWithoutEnabledDoesNotTurnAdsOff() {
        assertTrue(AdsConfigParser.parse(null, """{"environment":"dev"}""").adsEnabled)
    }

    @Test fun wrongTypesKeepTheDefaults() {
        val c = AdsConfigParser.parse(
            """{"banner_enabled":"false","interstitial_min_gap_ms":"fast","interstitial_max_per_day":true}""",
            null,
        )
        assertEquals(defaults, c)
    }

    @Test fun hardLimitsAlwaysApply() {
        val c = AdsConfigParser.parse("""{"interstitial_min_gap_ms":10000,"interstitial_max_per_day":50}""", null)
        assertEquals(AdsConfig.HARD_MIN_GAP_MS, c.interstitialMinGapMs)
        assertEquals(AdsConfig.HARD_MAX_PER_DAY, c.interstitialMaxPerDay)
    }

    @Test fun adUnitIdsAreReadFromAdmobAndAppIdIsIgnored() {
        val c = AdsConfigParser.parse(
            null,
            """{"enabled":true,"environment":"dev","app_id":"ca-app-pub-1~2",
                "banner_ad_unit_id":"ca-app-pub-1/11","native_ad_unit_id":"ca-app-pub-1/22",
                "interstitial_ad_unit_id":" ca-app-pub-1/33 ","rewarded_ad_unit_id":"ca-app-pub-1/44"}""",
        )
        assertEquals("ca-app-pub-1/11", c.bannerUnitId)
        assertEquals("ca-app-pub-1/22", c.nativeUnitId)
        assertEquals("ca-app-pub-1/33", c.interstitialUnitId)
        assertEquals("ca-app-pub-1/44", c.rewardedUnitId)
    }

    @Test fun missingOrMalformedAdUnitIdsBecomeBlank() {
        val c = AdsConfigParser.parse(
            null,
            """{"banner_ad_unit_id":"not an id","native_ad_unit_id":5,"rewarded_ad_unit_id":"ca-app-pub-1~2"}""",
        )
        assertEquals("", c.bannerUnitId)
        assertEquals("", c.nativeUnitId)
        assertEquals("", c.interstitialUnitId)
        assertEquals("", c.rewardedUnitId)
    }
}
