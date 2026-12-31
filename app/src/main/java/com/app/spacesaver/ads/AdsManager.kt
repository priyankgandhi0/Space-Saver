package com.app.spacesaver.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.app.spacesaver.data.AppPreferences
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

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

    /** Unit IDs come only from Remote Config (`admob_android`). Blank means no ad and no space. */
    fun bannerUnitId(c: AdsConfig = config.value) = c.bannerUnitId

    fun nativeUnitId(c: AdsConfig = config.value) = c.nativeUnitId

    private fun interstitialUnitId() = config.value.interstitialUnitId

    private fun rewardedUnitId() = config.value.rewardedUnitId

    /** Wall-clock time of this launch (same clock as the saved "last shown" time). Used for the 60 s session-age rule. */
    val sessionStartMs: Long = System.currentTimeMillis()

    private var sessionCount = 0

    private val _adFreeUntilMs = MutableStateFlow(0L)

    /** Wall-clock time until which a rewarded ad has switched ads off. 0 when not active. */
    val adFreeUntilMs: StateFlow<Long> = _adFreeUntilMs.asStateFlow()

    fun isAdFree(): Boolean = System.currentTimeMillis() < _adFreeUntilMs.value

    private val interstitialSlot = InterstitialSlot<Activity>(
        elapsedMs = SystemClock::elapsedRealtime,
        scope = scope,
        mayShow = { activity -> mayShowInterstitial(activity) },
        recordShown = { activity -> recordInterstitialShown(activity) },
    )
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
        // A fetch can bring the rewarded unit ID after the SDK is ready; load it then.
        scope.launch { config.collect { if (canRequestAds.value) loadRewarded(app) } }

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

    /** True once this process has dealt with its launch ad, so it is offered once per fresh start. */
    var launchAdDone = false
        private set

    /**
     * Shows the full-screen launch ad (AdMob app open) and returns when it is closed. Returns without one if it
     * is not allowed or does not load in time, so the app is never held for long.
     */
    suspend fun showLaunchAd(activity: ComponentActivity) {
        val prefs = AppPreferences(activity)
        val c = config.value.clamped()
        val adFree = System.currentTimeMillis() < prefs.adFreeUntilMs.first()
        if (AdsPolicy.appOpenAllowed(c, prefs.isOnboardingDone(), adFree)) {
            val ad = withTimeoutOrNull(LAUNCH_AD_WAIT_MS) {
                canRequestAds.first { it }
                loadAppOpen(activity.applicationContext, c.appOpenUnitId)
            }
            // Not if the user has already left: an ad must not appear over another app.
            if (ad != null && activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                launchAdDone = true
                suspendCancellableCoroutine { continuation ->
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() = continuation.resume(Unit)
                        override fun onAdFailedToShowFullScreenContent(error: AdError) = continuation.resume(Unit)
                    }
                    ad.show(activity)
                }
            }
        }
        launchAdDone = true
    }

    private suspend fun loadAppOpen(context: Context, unitId: String): AppOpenAd? =
        suspendCancellableCoroutine { continuation ->
            AppOpenAd.load(
                context,
                unitId,
                AdRequest.Builder().build(),
                object : AppOpenAd.AppOpenAdLoadCallback() {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        if (continuation.isActive) continuation.resume(ad)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                },
            )
        }

    private const val LAUNCH_AD_WAIT_MS = 5_000L

    /** Opens Google's "Ad privacy choices" form (Settings). */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ ->
            onConsentResolved(
                activity.applicationContext,
                UserMessagingPlatform.getConsentInformation(activity)
            )
        }
    }

    /** Loads an interstitial ahead of time. Called when a cleanup result is shown, never earlier. */
    fun preloadInterstitial(context: Context) {
        val c = config.value.clamped()
        // An old ad may no longer show: drop it so a fresh one loads below.
        interstitialSlot.dropIfExpired()
        if (interstitialSlot.hasAd || interstitialLoading) return
        if (!canRequestAds.value || isAdFree() || !c.adsEnabled || !c.interstitialEnabled) return
        val unitId = interstitialUnitId()
        if (unitId.isBlank()) return
        interstitialLoading = true
        InterstitialAd.load(
            context.applicationContext,
            unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialSlot.offer(GmsInterstitial(ad))
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialSlot.clear()
                    interstitialLoading = false
                }
            },
        )
    }

    /**
     * Called after the user taps Done on a completed cleanup. Shows an interstitial only if every rule
     * allows it and one is already loaded; otherwise (or when it ends or fails) calls [onContinue] once.
     */
    fun showInterstitialThen(activity: Activity, onContinue: () -> Unit) =
        interstitialSlot.showThen(activity, onContinue)

    /** Adapts the Google ad to the [ShowableAd] the slot works with. */
    private class GmsInterstitial(private val ad: InterstitialAd) : ShowableAd<Activity> {
        override fun show(host: Activity, onShown: () -> Unit, onFinished: () -> Unit) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() = onShown()
                override fun onAdDismissedFullScreenContent() = onFinished()
                override fun onAdFailedToShowFullScreenContent(error: AdError) = onFinished()
            }
            ad.show(host)
        }
    }

    private fun loadRewarded(context: Context) {
        val c = config.value.clamped()
        if (rewarded != null || rewardedLoading || !c.adsEnabled || !c.rewardedEnabled) return
        val unitId = rewardedUnitId()
        if (unitId.isBlank()) return
        rewardedLoading = true
        RewardedAd.load(
            context.applicationContext,
            unitId,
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

    /** Tries again when an earlier load failed, so a screen that offers a rewarded ad can have one ready. */
    fun preloadRewarded(context: Context) {
        if (canRequestAds.value) loadRewarded(context)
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

    /**
     * Plays the rewarded ad to unlock one action. [onUnlocked] runs after the ad closes if the reward was earned,
     * or at once if there is no ad to show, so a missing ad never blocks the user.
     */
    fun showRewardedToUnlock(activity: Activity, onUnlocked: () -> Unit) {
        val ad = rewarded ?: return onUnlocked()
        rewarded = null
        _rewardedReady.value = false
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadRewarded(activity)
                if (earned) onUnlocked()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadRewarded(activity)
                onUnlocked()
            }
        }
        ad.show(activity) { _ -> earned = true }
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
        prefs.saveInterstitialState(
            AdsPolicy.afterShown(
                prefs.interstitialState(),
                System.currentTimeMillis(),
                todayKey()
            )
        )
    }

    private fun todayKey(): Long {
        val now = System.currentTimeMillis()
        return AdsPolicy.dayKey(now, TimeZone.getDefault().getOffset(now).toLong())
    }
}
