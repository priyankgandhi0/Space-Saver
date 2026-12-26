package com.app.spacesaver.ads

import com.app.spacesaver.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ad settings from Firebase Remote Config. Built-in [AdsConfig] defaults are used until a fetch
 * succeeds and whenever it fails. Values always pass through [AdsConfig.clamped].
 */
class RemoteAdsConfig(
    private val remote: FirebaseRemoteConfig = FirebaseRemoteConfig.getInstance(),
) {
    private val _config = MutableStateFlow(AdsConfig().clamped())
    val config: StateFlow<AdsConfig> = _config.asStateFlow()

    init {
        val d = AdsConfig()
        remote.setConfigSettingsAsync(
            remoteConfigSettings {
                // Debug fetches often; release follows Firebase's 12 hour default.
                minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0 else 43_200
            },
        )
        remote.setDefaultsAsync(
            mapOf(
                ADS_ENABLED to d.adsEnabled,
                BANNER_ENABLED to d.bannerEnabled,
                NATIVE_ENABLED to d.nativeEnabled,
                INTERSTITIAL_ENABLED to d.interstitialEnabled,
                REWARDED_ENABLED to d.rewardedEnabled,
                MIN_GAP_MS to d.interstitialMinGapMs,
                MAX_PER_DAY to d.interstitialMaxPerDay.toLong(),
            ),
        )
        publish() // activated values from an earlier fetch, or the defaults above
    }

    /** Fetches in the background. A failure leaves the current values alone. */
    fun refresh() {
        remote.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) publish()
        }
    }

    private fun publish() {
        _config.value = AdsConfig(
            adsEnabled = remote.getBoolean(ADS_ENABLED),
            bannerEnabled = remote.getBoolean(BANNER_ENABLED),
            nativeEnabled = remote.getBoolean(NATIVE_ENABLED),
            interstitialEnabled = remote.getBoolean(INTERSTITIAL_ENABLED),
            rewardedEnabled = remote.getBoolean(REWARDED_ENABLED),
            interstitialMinGapMs = remote.getLong(MIN_GAP_MS),
            interstitialMaxPerDay = remote.getLong(MAX_PER_DAY).toInt(),
        ).clamped()
    }

    private companion object {
        const val ADS_ENABLED = "ads_enabled"
        const val BANNER_ENABLED = "banner_enabled"
        const val NATIVE_ENABLED = "native_enabled"
        const val INTERSTITIAL_ENABLED = "interstitial_enabled"
        const val REWARDED_ENABLED = "rewarded_enabled"
        const val MIN_GAP_MS = "interstitial_min_gap_ms"
        const val MAX_PER_DAY = "interstitial_max_per_day"
    }
}
