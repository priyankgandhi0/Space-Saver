package com.app.spacesaver.ads

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.ui.components.AdSlot
import com.app.spacesaver.ui.theme.AppTheme
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/** True while this kind of ad may be requested: consent given, ads on, not in the rewarded ad-free window. */
@Composable
private fun rememberAdsAllowed(native: Boolean): Boolean {
    val consent by AdsManager.canRequestAds.collectAsStateWithLifecycle()
    val config by AdsManager.config.collectAsStateWithLifecycle()
    val adFreeUntil by AdsManager.adFreeUntilMs.collectAsStateWithLifecycle()
    val adFree = System.currentTimeMillis() < adFreeUntil
    return if (native) AdsPolicy.nativeAllowed(
        config,
        consent,
        adFree
    ) else AdsPolicy.bannerAllowed(config, consent, adFree)
}

/**
 * Adaptive banner. Takes no space until an ad has loaded. Keep it away from buttons and checkboxes,
 * and use only one banner or native ad per screen.
 */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return // no Firebase/Ads in previews
    if (!rememberAdsAllowed(native = false)) return
    val config by AdsManager.config.collectAsStateWithLifecycle()
    val unitId = AdsManager.bannerUnitId(config)
    if (unitId.isBlank()) return // no ID yet (release before the first fetch): no ad, no space
    val context = LocalContext.current
    // 20dp gutters on both sides, then the ad card's 12dp padding and 1dp border on both sides.
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val widthDp = with(LocalDensity.current) { containerWidthPx.toDp().value.toInt() } - 40 - 26
    var loaded by remember { mutableStateOf(false) }
    val adView = remember(widthDp, unitId) {
        AdView(context).apply {
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
            adUnitId = unitId
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    loaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loaded = false
                }
            }
        }
    }
    LaunchedEffect(adView) { adView.loadAd(AdRequest.Builder().build()) }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    AdSlot(loaded, modifier.padding(vertical = 8.dp)) {
        AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth())
    }
}

/** Native ad shown as a labelled card. Takes no space until loaded; place it below real content. */
@Composable
fun NativeAdCard(modifier: Modifier = Modifier) {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return // no Firebase/Ads in previews
    if (!rememberAdsAllowed(native = true)) return
    val config by AdsManager.config.collectAsStateWithLifecycle()
    val unitId = AdsManager.nativeUnitId(config)
    if (unitId.isBlank()) return // no ID yet (release before the first fetch): no ad, no space
    val context = LocalContext.current
    var ad by remember { mutableStateOf<NativeAd?>(null) }
    LaunchedEffect(unitId) {
        AdLoader.Builder(context, unitId)
            .forNativeAd { loadedAd ->
                val old = ad
                ad = loadedAd
                old?.destroy()
            }
            .build()
            .loadAd(AdRequest.Builder().build())
    }
    DisposableEffect(Unit) { onDispose { ad?.destroy() } }

    val text = MaterialTheme.colorScheme.onSurface.toArgb()
    val subtext = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val accent = AppTheme.extra.accent.toArgb()
    AdSlot(ad != null, modifier.padding(vertical = 8.dp)) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { buildNativeView(it, text, subtext, accent) },
            update = { view -> ad?.let { bindNative(view, it) } },
        )
    }
}

private fun dp(context: Context, v: Int) =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v.toFloat(),
        context.resources.displayMetrics
    ).toInt()

private fun buildNativeView(c: Context, text: Int, subtext: Int, accent: Int): NativeAdView {
    val root = NativeAdView(c)
    val column = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }

    val icon = ImageView(c).apply { layoutParams = LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)) }
    val headline = TextView(c).apply {
        setTextColor(text); setTypeface(
        typeface,
        Typeface.BOLD
    ); setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        maxLines = 2
    }
    val body = TextView(c).apply {
        setTextColor(subtext); setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); maxLines = 2
    }
    val texts = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 12), 0, 0, 0)
        addView(headline); addView(body)
    }
    val header = LinearLayout(c).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(icon)
        addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    }
    val media = MediaView(c).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 160))
            .apply { topMargin = dp(c, 8) }
    }
    val cta = Button(c).apply {
        // Outlined, small corners: must not look like the app's own filled pill buttons.
        setTextColor(accent)
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = dp(c, 6).toFloat()
            setStroke(dp(c, 1), accent)
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 48))
            .apply { topMargin = dp(c, 8) }
    }
    column.addView(header); column.addView(media); column.addView(cta)
    root.addView(column)

    root.iconView = icon
    root.headlineView = headline
    root.bodyView = body
    root.mediaView = media
    root.callToActionView = cta
    return root
}

private fun bindNative(view: NativeAdView, ad: NativeAd) {
    (view.headlineView as TextView).text = ad.headline
    (view.bodyView as TextView).apply {
        text = ad.body; visibility = if (ad.body == null) View.GONE else View.VISIBLE
    }
    (view.callToActionView as Button).apply {
        text = ad.callToAction; visibility =
        if (ad.callToAction == null) View.GONE else View.VISIBLE
    }
    (view.iconView as ImageView).apply {
        setImageDrawable(ad.icon?.drawable)
        visibility = if (ad.icon == null) View.GONE else View.VISIBLE
    }
    view.mediaView?.apply {
        mediaContent = ad.mediaContent
        visibility = if (ad.mediaContent == null) View.GONE else View.VISIBLE
    }
    view.setNativeAd(ad)
}
