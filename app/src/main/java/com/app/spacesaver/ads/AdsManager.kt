package com.app.spacesaver.ads

import android.app.Activity
import android.content.Context
import com.app.spacesaver.data.AppPreferences
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single entry point for ads: Google UMP consent first, then the Mobile Ads SDK, and only while
 * consent allows. Nothing here ever runs before [start], and no ad is requested without consent.
 */
object AdsManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val started = AtomicBoolean(false)
    private val sdkInitialised = AtomicBoolean(false)

    private val _canRequestAds = MutableStateFlow(false)
    /** True once UMP says ads may be requested and the SDK is initialised. */
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** True when Settings must offer "Ad privacy choices". */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private val remoteConfig by lazy { RemoteAdsConfig() }
    val config: StateFlow<AdsConfig> get() = remoteConfig.config

    /** Wall-clock time of this launch (same clock as the saved "last shown" time). Used for the 60 s session-age rule. */
    val sessionStartMs: Long = System.currentTimeMillis()

    private var sessionCount = 0

    /** Call once from the main activity. Safe to call again; only the first call does work. */
    fun start(activity: Activity) {
        if (!started.compareAndSet(false, true)) return
        val app = activity.applicationContext
        scope.launch { sessionCount = AppPreferences(app).incrementSessionCount() }
        remoteConfig.refresh()

        val info = UserMessagingPlatform.getConsentInformation(app)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                // Shows the consent form only if one is required; otherwise calls back at once.
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    onConsentResolved(app, info)
                }
            },
            { _ ->
                // Could not reach UMP. A previously stored choice may still allow ads.
                onConsentResolved(app, info)
            },
        )
        // A choice saved in an earlier launch can allow ads right away.
        onConsentResolved(app, info)
    }

    private fun onConsentResolved(app: Context, info: ConsentInformation) {
        _privacyOptionsRequired.value = info.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (info.canRequestAds() && sdkInitialised.compareAndSet(false, true)) {
            MobileAds.initialize(app) { _canRequestAds.value = true }
        }
    }

    /** Opens Google's "Ad privacy choices" form (Settings). */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ ->
            onConsentResolved(activity.applicationContext, UserMessagingPlatform.getConsentInformation(activity))
        }
    }

    /** True when all rules allow an interstitial now (the caller also checks that one is loaded). */
    suspend fun mayShowInterstitial(context: Context): Boolean {
        val state = AppPreferences(context).interstitialState()
        return AdsPolicy.canShowInterstitial(
            config = config.value,
            state = state,
            consentAllowsAds = canRequestAds.value,
            sessionStartMs = sessionStartMs,
            nowMs = System.currentTimeMillis(),
            todayKey = todayKey(),
        )
    }

    suspend fun recordInterstitialShown(context: Context) {
        val prefs = AppPreferences(context)
        prefs.saveInterstitialState(AdsPolicy.afterShown(prefs.interstitialState(), System.currentTimeMillis(), todayKey()))
    }

    private fun todayKey() = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
}
