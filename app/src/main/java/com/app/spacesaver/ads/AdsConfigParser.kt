package com.app.spacesaver.ads

import org.json.JSONObject

/**
 * Reads the two Remote Config JSON values shared with our other apps:
 *
 * - `ads_flags`: `ads_enabled`, `interstitial_enabled` (same names as the other apps) plus the
 *   SpaceSaver keys `banner_enabled`, `native_enabled`, `rewarded_enabled`,
 *   `app_open_enabled` (or the other apps' `app_open_ad_enabled`), `interstitial_min_gap_ms`,
 *   `interstitial_max_per_day`. Other keys are ignored.
 * - `admob_android`: `enabled` (false switches every AdMob ad off) and the ad unit IDs
 *   `banner_ad_unit_id`, `native_ad_unit_id`, `interstitial_ad_unit_id`, `rewarded_ad_unit_id`,
 *   `app_open_ad_unit_id`.
 *   `app_id` and `environment` are ignored: the app ID is fixed in the manifest at build time.
 *
 * Anything missing, of the wrong type, or not valid JSON keeps the value from [base]. The result
 * is never trusted: callers get it through [AdsConfig.clamped].
 */
object AdsConfigParser {
    const val FLAGS_KEY = "ads_flags"
    const val ADMOB_KEY = "admob_android"

    fun parse(flagsJson: String?, admobJson: String?, base: AdsConfig = AdsConfig()): AdsConfig {
        val flags = obj(flagsJson)
        val admob = obj(admobJson)
        val admobOn = admob?.bool("enabled") ?: true
        return AdsConfig(
            adsEnabled = admobOn && (flags?.bool("ads_enabled") ?: base.adsEnabled),
            bannerEnabled = flags?.bool("banner_enabled") ?: base.bannerEnabled,
            nativeEnabled = flags?.bool("native_enabled") ?: base.nativeEnabled,
            interstitialEnabled = flags?.bool("interstitial_enabled") ?: base.interstitialEnabled,
            rewardedEnabled = flags?.bool("rewarded_enabled") ?: base.rewardedEnabled,
            appOpenEnabled = flags?.bool("app_open_enabled") ?: flags?.bool("app_open_ad_enabled")
                ?: base.appOpenEnabled,
            interstitialMinGapMs = flags?.long("interstitial_min_gap_ms") ?: base.interstitialMinGapMs,
            interstitialMaxPerDay = flags?.long("interstitial_max_per_day")?.toInt()
                ?: base.interstitialMaxPerDay,
            bannerUnitId = admob?.str("banner_ad_unit_id") ?: base.bannerUnitId,
            nativeUnitId = admob?.str("native_ad_unit_id") ?: base.nativeUnitId,
            interstitialUnitId = admob?.str("interstitial_ad_unit_id") ?: base.interstitialUnitId,
            rewardedUnitId = admob?.str("rewarded_ad_unit_id") ?: base.rewardedUnitId,
            appOpenUnitId = admob?.str("app_open_ad_unit_id") ?: base.appOpenUnitId,
        ).clamped()
    }

    private fun obj(text: String?): JSONObject? =
        if (text.isNullOrBlank()) null else runCatching { JSONObject(text) }.getOrNull()

    private fun JSONObject.bool(key: String): Boolean? = (opt(key) as? Boolean)

    private fun JSONObject.str(key: String): String? = opt(key) as? String

    private fun JSONObject.long(key: String): Long? = (opt(key) as? Number)?.toLong()
}
