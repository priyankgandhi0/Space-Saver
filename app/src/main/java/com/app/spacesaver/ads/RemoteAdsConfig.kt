package com.app.spacesaver.ads

import com.app.spacesaver.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ad settings from Firebase Remote Config, in the same two JSON parameters as our other apps
 * (`ads_flags`, `admob_android`; see [AdsConfigParser]). Built-in [AdsConfig] defaults are used
 * until a fetch succeeds and whenever it fails or the JSON is bad. Values always pass through
 * [AdsConfig.clamped].
 */
class RemoteAdsConfig(
    private val remote: FirebaseRemoteConfig = FirebaseRemoteConfig.getInstance(),
) {
    private val _config = MutableStateFlow(AdsConfig().clamped())
    val config: StateFlow<AdsConfig> = _config.asStateFlow()

    init {
        remote.setConfigSettingsAsync(
            remoteConfigSettings {
                // Debug fetches often; release follows Firebase's 12 hour default.
                minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0 else 43_200
            },
        )
        // Empty defaults: a missing parameter means "use the built-in AdsConfig values".
        remote.setDefaultsAsync(
            mapOf(AdsConfigParser.FLAGS_KEY to "", AdsConfigParser.ADMOB_KEY to ""),
        )
        publish() // activated values from an earlier fetch, or the built-in defaults
    }

    /** Fetches in the background. A failure leaves the current values alone. */
    fun refresh() {
        remote.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) publish()
        }
    }

    private fun publish() {
        _config.value = AdsConfigParser.parse(
            flagsJson = remote.getString(AdsConfigParser.FLAGS_KEY),
            admobJson = remote.getString(AdsConfigParser.ADMOB_KEY),
        )
    }
}
