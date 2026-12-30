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
fun BannerAd(modifier: Modifier = Modifier, holder: BannerAdHolder? = rememberBannerAdHolder()) {
    if (holder == null) return
    AdSlot(holder.loaded, modifier.padding(vertical = 8.dp)) {
        AndroidView(factory = { holder.adView }, modifier = Modifier.fillMaxWidth())
    }
}

/** A banner and its loaded flag. Hold one above a lazy list so scrolling the row away does not discard the ad. */
class BannerAdHolder internal constructor(internal val adView: AdView) {
    var loaded by mutableStateOf(false)
        internal set
}

/** Creates and loads the banner once; null while ads are not allowed (previews, no consent, ads off, no unit ID). */
@Composable
fun rememberBannerAdHolder(): BannerAdHolder? {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return null // no Firebase/Ads in previews
    if (!rememberAdsAllowed(native = false)) return null
    val config by AdsManager.config.collectAsStateWithLifecycle()
    val unitId = AdsManager.bannerUnitId(config)
    if (unitId.isBlank()) return null // no ID yet (release before the first fetch): no ad, no space
    val context = LocalContext.current
    // 20dp gutters on both sides, then the ad card's 12dp padding and 1dp border on both sides.
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val widthDp = with(LocalDensity.current) { containerWidthPx.toDp().value.toInt() } - 40 - 26
    val holder = remember(widthDp, unitId) {
        val view = AdView(context).apply {
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
            adUnitId = unitId
        }
        BannerAdHolder(view).also { h ->
            view.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    h.loaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    h.loaded = false
                }
            }
        }
    }
    LaunchedEffect(holder) { holder.adView.loadAd(AdRequest.Builder().build()) }
    DisposableEffect(holder) { onDispose { holder.adView.destroy() } }
    return holder
}

/** The loaded native ad. Hold one above a lazy list so scrolling the card away does not discard the ad. */
class NativeAdHolder internal constructor() {
    var ad by mutableStateOf<NativeAd?>(null)
        internal set
}

/** Loads one native ad; null while ads are not allowed (previews, no consent, ads off, no unit ID). */
@Composable
fun rememberNativeAdHolder(): NativeAdHolder? {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return null // no Firebase/Ads in previews
    if (!rememberAdsAllowed(native = true)) return null
    val config by AdsManager.config.collectAsStateWithLifecycle()
    val unitId = AdsManager.nativeUnitId(config)
    if (unitId.isBlank()) return null // no ID yet (release before the first fetch): no ad, no space
    val context = LocalContext.current
    val holder = remember(unitId) { NativeAdHolder() }
    LaunchedEffect(holder) {
        AdLoader.Builder(context, unitId)
            .forNativeAd { loadedAd ->
                val old = holder.ad
                holder.ad = loadedAd
                old?.destroy()
            }
            .build()
            .loadAd(AdRequest.Builder().build())
    }
    DisposableEffect(holder) { onDispose { holder.ad?.destroy() } }
    return holder
}

/** Native ad shown as a labelled card. Takes no space until loaded; place it below real content. */
@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier,
    holder: NativeAdHolder? = rememberNativeAdHolder(),
    /** One short row (icon, text, button) for use among list rows. A video ad still gets its media, as AdMob requires. */
    compact: Boolean = false,
) {
    if (holder == null) return
    val ad = holder.ad
    // A short landscape screen: media beside the text, at 120dp (the smallest size AdMob allows for video).
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val sideBySide = configuration.screenWidthDp > configuration.screenHeightDp
    val text = MaterialTheme.colorScheme.onSurface.toArgb()
    val subtext = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val accent = AppTheme.extra.accent.toArgb()
    val compactRow = compact && ad?.mediaContent?.hasVideoContent() != true
    AdSlot(ad != null, modifier.padding(vertical = 8.dp)) {
        androidx.compose.runtime.key(compactRow) {
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { buildNativeView(it, text, subtext, accent, sideBySide, compactRow) },
                update = { view -> ad?.let { bindNative(view, it) } },
            )
        }
    }
}

private fun dp(context: Context, v: Int) =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v.toFloat(),
        context.resources.displayMetrics
    ).toInt()

private fun buildNativeView(c: Context, text: Int, subtext: Int, accent: Int, sideBySide: Boolean, compact: Boolean = false): NativeAdView {
    val root = NativeAdView(c)
    if (compact) return buildCompactNativeView(c, root, text, subtext, accent)
    val column = LinearLayout(c).apply { orientation = if (sideBySide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }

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
        layoutParams = if (sideBySide) {
            LinearLayout.LayoutParams(dp(c, 120), dp(c, 120)).apply { marginEnd = dp(c, 12) }
        } else {
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 160)).apply { topMargin = dp(c, 8) }
        }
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
    if (sideBySide) {
        column.addView(media)
        column.addView(
            LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(header); addView(cta)
            },
            LinearLayout.LayoutParams(0, dp(c, 120), 1f),
        )
    } else {
        column.addView(header); column.addView(media); column.addView(cta)
    }
    root.addView(column)

    root.iconView = icon
    root.headlineView = headline
    root.bodyView = body
    root.mediaView = media
    root.callToActionView = cta
    return root
}

private fun buildCompactNativeView(c: Context, root: NativeAdView, text: Int, subtext: Int, accent: Int): NativeAdView {
    val icon = ImageView(c).apply { layoutParams = LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)) }
    val headline = TextView(c).apply {
        setTextColor(text); setTypeface(typeface, Typeface.BOLD); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
    }
    val body = TextView(c).apply {
        setTextColor(subtext); setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
    }
    val texts = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 12), 0, dp(c, 8), 0)
        addView(headline); addView(body)
    }
    val cta = Button(c).apply {
        setTextColor(accent); setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
        setPadding(dp(c, 14), 0, dp(c, 14), 0)
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = dp(c, 6).toFloat()
            setStroke(dp(c, 1), accent)
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, 36))
    }
    val row = LinearLayout(c).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(icon)
        addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(cta)
    }
    root.addView(row)
    root.iconView = icon
    root.headlineView = headline
    root.bodyView = body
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
