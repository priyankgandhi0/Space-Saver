package com.app.spacesaver.ads

import android.app.Activity
import android.content.Context
import com.app.spacesaver.BuildConfig
import com.app.spacesaver.data.AppPreferences
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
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

    private val _adFreeUntilMs = MutableStateFlow(0L)
    /** Wall-clock time until which a rewarded ad has switched ads off. 0 when not active. */
    val adFreeUntilMs: StateFlow<Long> = _adFreeUntilMs.asStateFlow()

    fun isAdFree(): Boolean = System.currentTimeMillis() < _adFreeUntilMs.value

    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false

    private var rewarded: RewardedAd? = null
    private var rewardedLoading = false
    private val _rewardedReady = MutableStateFlow(false)
    /** True when a rewarded ad is loaded, so the Settings button can be offered. */
    val rewardedReady: StateFlow<Boolean> = _rewardedReady.asStateFlow()

    /** Call once from the main activity. Safe to call again; only the first call does work. */
    fun start(activity: Activity) {
        if (!started.compareAndSet(false, true)) return
        val app = activity.applicationContext
        scope.launch { sessionCount = AppPreferences(app).incrementSessionCount() }
        scope.launch { AppPreferences(app).adFreeUntilMs.collect { _adFreeUntilMs.value = it } }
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
            MobileAds.initialize(app) {
                _canRequestAds.value = true
                loadRewarded(app)
            }
        }
    }

    /** Opens Google's "Ad privacy choices" form (Settings). */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ ->
            onConsentResolved(activity.applicationContext, UserMessagingPlatform.getConsentInformation(activity))
        }
    }

    /** Loads an interstitial ahead of time. Called when a cleanup result is shown, never earlier. */
    fun preloadInterstitial(context: Context) {
        val c = config.value.clamped()
        if (interstitial != null || interstitialLoading) return
        if (!canRequestAds.value || isAdFree() || !c.adsEnabled || !c.interstitialEnabled) return
        interstitialLoading = true
        InterstitialAd.load(
            context.applicationContext,
            BuildConfig.AD_INTERSTITIAL,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    interstitialLoading = false
                }
            },
        )
    }

    /**
     * Called after the user taps Done on a completed cleanup. Shows an interstitial only if every rule
     * allows it and one is already loaded; otherwise (or when it ends or fails) calls [onContinue] once.
     */
    fun showInterstitialThen(activity: Activity, onContinue: () -> Unit) {
        var continued = false
        val next = { if (!continued) { continued = true; onContinue() } }
        val ad = interstitial
        if (ad == null) { next(); return }
        scope.launch {
            if (!mayShowInterstitial(activity)) { next(); return@launch }
            interstitial = null
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() = next()
                override fun onAdFailedToShowFullScreenContent(error: AdError) = next()
            }
            recordInterstitialShown(activity)
            ad.show(activity)
        }
    }

    private fun loadRewarded(context: Context) {
        val c = config.value.clamped()
        if (rewarded != null || rewardedLoading || !c.adsEnabled || !c.rewardedEnabled) return
        rewardedLoading = true
        RewardedAd.load(
            context.applicationContext,
            BuildConfig.AD_REWARDED,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewarded = ad
                    rewardedLoading = false
                    _rewardedReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewarded = null
                    rewardedLoading = false
                    _rewardedReady.value = false
                }
            },
        )
    }

    /** Plays the rewarded ad. The 30 ad-free minutes are granted only if the user earns the reward. */
    fun showRewarded(activity: Activity) {
        val ad = rewarded ?: return
        rewarded = null
        _rewardedReady.value = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = loadRewarded(activity)
            override fun onAdFailedToShowFullScreenContent(error: AdError) = loadRewarded(activity)
        }
        ad.show(activity) { _ ->
            scope.launch {
                AppPreferences(activity).setAdFreeUntil(System.currentTimeMillis() + AD_FREE_MS)
            }
        }
    }

    private val AD_FREE_MS = TimeUnit.MINUTES.toMillis(30)

    /** True when all rules allow an interstitial now (the caller also checks that one is loaded). */
    suspend fun mayShowInterstitial(context: Context): Boolean {
        if (isAdFree()) return false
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
