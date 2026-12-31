package com.app.spacesaver.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.app.spacesaver.R
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.StorageLoader
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.widget.WidgetData
import com.app.spacesaver.widget.WidgetKind
import com.app.spacesaver.widget.WidgetRenderer
import com.app.spacesaver.widget.WidgetUpdater
import com.app.spacesaver.widget.loadWidgetData

/** Every widget with a live preview and an Add button. One column in portrait, two in landscape. */
@Composable
fun WidgetsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var resumes by remember { mutableIntStateOf(0) }
    var filesAccess by remember { mutableStateOf(JunkAccess.granted(context)) }
    var showManual by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        filesAccess = JunkAccess.granted(context)
        resumes++
        WidgetUpdater.refresh(context)
        AdsManager.preloadRewarded(context)
    }
    val data by produceState<WidgetData?>(null, resumes) { value = loadWidgetData(context) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val adReady by AdsManager.rewardedReady.collectAsStateWithLifecycle()
    // The widget waiting for the user to accept the ad, and the one ready to be placed.
    var asking by rememberSaveable { mutableStateOf<WidgetKind?>(null) }
    var unlocked by rememberSaveable { mutableStateOf<WidgetKind?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(unlocked) {
        val kind = unlocked ?: return@LaunchedEffect
        // Android only accepts the pin request from the app on screen, so wait until the ad has gone.
        lifecycle.withResumed {
            // The launcher's own prompt then shows the widget with real figures.
            val preview = data?.let { WidgetRenderer(context, it, dark, clickable = false).render(kind) }
            if (!pin(context, kind, preview)) showManual = true
            unlocked = null
        }
    }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(stringResource(R.string.widgets_title), onBack, Modifier.padding(horizontal = Dimens.Xs))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = if (maxWidth > maxHeight) 2 else 1
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = if (columns == 2) 960.dp else Dimens.ContentMaxWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                Text(
                    stringResource(R.string.widgets_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WidgetKind.entries.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Md)) {
                        row.forEach { kind ->
                            val needsAndroid11 = kind == WidgetKind.Cache && Build.VERSION.SDK_INT < 30
                            val needsAccess = kind == WidgetKind.Cache && !needsAndroid11 && !filesAccess
                            WidgetCard(
                                kind = kind,
                                data = data,
                                buttonText = stringResource(
                                    when {
                                        needsAndroid11 -> R.string.widgets_needs_android11
                                        needsAccess -> R.string.widgets_allow
                                        else -> R.string.widgets_add
                                    },
                                ),
                                enabled = !needsAndroid11,
                                onClick = {
                                    when {
                                        needsAccess -> JunkAccess.openSettings(context)
                                        // No ad when there is none to show, during ad-free time, or if it cannot be pinned.
                                        adReady && !AdsManager.isAdFree() && canPin(context) -> asking = kind
                                        else -> unlocked = kind
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
                NativeAdCard()
                Spacer(Modifier.height(Dimens.Xl))
            }
        }
    }

    asking?.let { kind ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(stringResource(R.string.widgets_ad_title)) },
            text = { Text(stringResource(R.string.widgets_ad_body)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    (context as? Activity)?.let { AdsManager.showRewardedToUnlock(it) { unlocked = kind } }
                }) { Text(stringResource(R.string.widgets_ad_watch)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showManual) {
        AlertDialog(
            onDismissRequest = { showManual = false },
            title = { Text(stringResource(R.string.widgets_manual_title)) },
            text = { Text(stringResource(R.string.widgets_manual_body)) },
            confirmButton = {
                TextButton(onClick = { showManual = false }) { Text(stringResource(R.string.widgets_ok)) }
            },
        )
    }
}

private fun canPin(context: Context) = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

/** Asks the launcher to place the widget. False when this launcher cannot. */
private fun pin(context: Context, kind: WidgetKind, preview: RemoteViews?): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    val extras = preview?.let { Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, it) } }
    return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(kind.component(context), extras, null)
}

@Composable
private fun WidgetCard(
    kind: WidgetKind,
    data: WidgetData?,
    buttonText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(Dimens.CardRadius)
    Column(
        modifier.clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(Dimens.Md),
        verticalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(Dimens.Md)
                // A picture of the widget: its texts would only repeat for a screen reader.
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            val previewSize = Modifier.widthIn(max = kind.widthDp.dp).fillMaxWidth().height(kind.heightDp.dp)
            if (data == null) {
                // Same size as the preview, so the card does not jump when the figures arrive.
                Box(previewSize, contentAlignment = Alignment.Center) { StorageLoader() }
            } else {
                WidgetPreview(kind, data, previewSize)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Md)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(kind.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    kind.sizeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick, Modifier.heightIn(min = Dimens.MinTouchTarget), enabled = enabled) {
                Text(buttonText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The widget's real layout, drawn in the app's current theme. Taps are not wired up. */
@Composable
private fun WidgetPreview(kind: WidgetKind, data: WidgetData, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val context = LocalContext.current
    val views = remember(kind, data, dark) { WidgetRenderer(context, data, dark, clickable = false).render(kind) }
    AndroidView(
        factory = { FrameLayout(it) },
        update = { host ->
            host.removeAllViews()
            val view: View = views.apply(host.context.applicationContext, host)
            host.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        },
        modifier = modifier,
    )
}
