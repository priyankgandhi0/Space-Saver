package com.app.spacesaver.ui.junk

import com.app.spacesaver.ui.components.bleedIntoGutter
import android.Manifest
import android.app.Activity
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.ads.BannerAd
import com.app.spacesaver.ads.NativeAdCard
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.data.JunkCategory
import com.app.spacesaver.data.JunkEntry
import com.app.spacesaver.data.JunkScan
import com.app.spacesaver.data.JunkKind
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.ui.components.AppCard
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.SelectCircle
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import java.io.File

private enum class GaugeMode { Idle, Scanning, Ready, Cleaning, Done }

/** Scan, choose, clean. The ring and the numbers follow the scanner's real counts; the animation is only motion. */
@Composable
fun JunkScreen(viewModel: JunkViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasAccess by viewModel.hasAccess.collectAsStateWithLifecycle()

    // The user may have turned access on or off in Settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshAccess() }
    // Stopping half way through a delete would leave a confusing result, so Back waits while cleaning.
    BackHandler(enabled = state is JunkState.Cleaning) {}

    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshAccess()
    }
    val allowAccess: () -> Unit = {
        if (JunkAccess.usesSettingsScreen()) JunkAccess.openSettings(context)
        else legacyPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    JunkContent(
        state = state,
        hasAccess = hasAccess,
        onBack = onBack,
        onScan = { viewModel.startScan() },
        onCancelScan = { viewModel.cancelScan() },
        onToggle = { viewModel.toggle(it) },
        onClean = { viewModel.clean() },
        onReset = { viewModel.reset() },
        onAllowAccess = allowAccess,
        modifier = modifier,
    )
}

@Composable
private fun JunkContent(
    state: JunkState,
    hasAccess: Boolean,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onToggle: (JunkKind) -> Unit,
    onClean: () -> Unit,
    onReset: () -> Unit,
    onAllowAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var confirmClean by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(
            title = stringResource(R.string.junk_title),
            onBack = {
                if (state is JunkState.Scanning) onCancelScan()
                if (state !is JunkState.Cleaning) onBack()
            },
            modifier = Modifier.padding(horizontal = Dimens.Xs),
        )
        // Only while choosing: not during the scan or the delete, and not on Done, which has its own ad.
        if ((state is JunkState.Intro || state is JunkState.Ready) && !LocalInspectionMode.current) {
            BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Xs))
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.Sm),
        ) {
            Spacer(Modifier.height(Dimens.Sm))
            when (val s = state) {
                JunkState.Intro -> {
                    Gauge(GaugeMode.Idle, 0f, formatSize(context, 0), stringResource(R.string.junk_gauge_idle))
                    IntroContent(hasAccess, onScan = onScan, onAllowAccess = onAllowAccess)
                }
                is JunkState.Scanning -> {
                    val found = animatedBytes(s.foundBytes)
                    Gauge(GaugeMode.Scanning, 0f, formatSize(context, found), stringResource(R.string.junk_scanning))
                    Text(
                        pluralStringResource(R.plurals.junk_scanning_count, s.checked, s.checked),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SecondaryButton(stringResource(R.string.action_cancel), onCancelScan)
                }
                is JunkState.Ready -> {
                    val total = s.scan.totalBytes
                    val fraction = if (total > 0) s.selectedBytes.toFloat() / total else 0f
                    Gauge(
                        GaugeMode.Ready, fraction, formatSize(context, animatedBytes(s.selectedBytes)),
                        stringResource(R.string.junk_gauge_selected),
                    )
                    if (s.scan.isEmpty) {
                        NothingFound(hasAccess = hasAccess, fullScan = s.fullScan, onScan = onScan, onAllowAccess = onAllowAccess)
                    } else {
                        Column(Modifier.fillMaxWidth()) {
                            s.scan.categories.forEachIndexed { index, category ->
                                CategoryRow(
                                    category = category,
                                    checked = category.kind in s.selected,
                                    index = index,
                                    scanKey = s.scan,
                                    onToggle = { onToggle(category.kind) },
                                )
                            }
                        }
                        if (!s.fullScan) PartialScanCard(hasAccess, onScan = onScan, onAllowAccess = onAllowAccess)
                    }
                }
                is JunkState.Cleaning -> {
                    val left = (s.totalBytes - s.freedBytes).coerceAtLeast(0)
                    val fraction = if (s.totalBytes > 0) left.toFloat() / s.totalBytes else 0f
                    Gauge(GaugeMode.Cleaning, fraction, formatSize(context, animatedBytes(left)), stringResource(R.string.junk_cleaning))
                    Text(
                        stringResource(R.string.junk_freed_so_far, formatSize(context, s.freedBytes)),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is JunkState.Done -> {
                    Gauge(GaugeMode.Done, 1f, formatSize(context, animatedBytes(s.result.freedBytes)), stringResource(R.string.junk_done_caption))
                    Text(
                        stringResource(R.string.junk_done_title),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        pluralStringResource(R.plurals.junk_done_removed, s.result.deleted, s.result.deleted),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (s.result.failed > 0) {
                        Text(
                            pluralStringResource(R.plurals.junk_done_failed, s.result.failed, s.result.failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.extra.warning,
                            textAlign = TextAlign.Center,
                        )
                    }
                    val cleaned = s.result.freedBytes > 0
                    // Load the interstitial while the result is on screen; it plays only after the user taps Done.
                    LaunchedEffect(Unit) { if (cleaned) AdsManager.preloadInterstitial(context) }
                    PrimaryButton(
                        stringResource(R.string.action_done),
                        onClick = {
                            val activity = context as? Activity
                            if (activity != null && cleaned) AdsManager.showInterstitialThen(activity, onBack) else onBack()
                        },
                    )
                    SecondaryButton(stringResource(R.string.junk_scan_again), onReset)
                    // Below the real result and apart from the buttons; portrait only, like the Result screen.
                    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT && !LocalInspectionMode.current) {
                        Spacer(Modifier.height(Dimens.Lg))
                        NativeAdCard()
                    }
                }
                JunkState.Error -> {
                    Gauge(GaugeMode.Idle, 0f, "!", stringResource(R.string.junk_error))
                    PrimaryButton(stringResource(R.string.junk_retry), onScan)
                }
            }
            Spacer(Modifier.height(Dimens.Lg))
        }
        // Fixed at the bottom, outside the scrolling list.
        (state as? JunkState.Ready)?.takeIf { !it.scan.isEmpty }?.let { s ->
            Hairline(Modifier.padding(horizontal = Dimens.ScreenGutter))
            PrimaryButton(
                stringResource(R.string.junk_clean_action, formatSize(context, s.selectedBytes)),
                onClick = { confirmClean = true },
                enabled = s.selectedCount > 0,
                modifier = Modifier.padding(start = Dimens.ScreenGutter, end = Dimens.ScreenGutter, top = Dimens.Sm, bottom = Dimens.Lg),
            )
        }
    }

    val ready = state as? JunkState.Ready
    if (confirmClean && ready != null) {
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text(stringResource(R.string.junk_confirm_title)) },
            text = {
                val body = stringResource(R.string.junk_confirm_body, formatSize(context, ready.selectedBytes))
                // Trash items are the ones Undo restores, so say so before they go for good.
                val note = if (JunkKind.Trashed in ready.selected) "\n\n" + stringResource(R.string.junk_confirm_trash_note) else ""
                Text(body + note)
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClean = false
                    onClean()
                }) { Text(stringResource(R.string.junk_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClean = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun IntroContent(hasAccess: Boolean, onScan: () -> Unit, onAllowAccess: () -> Unit) {
    Text(
        stringResource(R.string.junk_intro_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(R.string.junk_intro_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    if (!hasAccess) AccessCard(onAllowAccess)
    PrimaryButton(stringResource(R.string.junk_action_scan), onScan)
}

/** Explains why All files access is needed. On Android 10 a full scan is impossible, so it only says so. */
@Composable
private fun AccessCard(onAllowAccess: () -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.Lg), verticalArrangement = Arrangement.spacedBy(Dimens.Sm)) {
            if (JunkAccess.fullScanPossible()) {
                Text(stringResource(R.string.junk_access_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.junk_access_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondaryButton(stringResource(R.string.junk_access_button), onAllowAccess)
            } else {
                Text(
                    stringResource(R.string.junk_access_android10),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PartialScanCard(hasAccess: Boolean, onScan: () -> Unit, onAllowAccess: () -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.Lg), verticalArrangement = Arrangement.spacedBy(Dimens.Sm)) {
            Text(stringResource(R.string.junk_partial_note), style = MaterialTheme.typography.titleMedium)
            when {
                hasAccess -> {
                    Text(
                        stringResource(R.string.junk_access_now_allowed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SecondaryButton(stringResource(R.string.junk_scan_again), onScan)
                }
                JunkAccess.fullScanPossible() -> {
                    Text(
                        stringResource(R.string.junk_access_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SecondaryButton(stringResource(R.string.junk_access_button), onAllowAccess)
                }
                else -> Text(
                    stringResource(R.string.junk_access_android10),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NothingFound(hasAccess: Boolean, fullScan: Boolean, onScan: () -> Unit, onAllowAccess: () -> Unit) {
    Text(stringResource(R.string.junk_nothing_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
        stringResource(R.string.junk_nothing_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    if (!fullScan) PartialScanCard(hasAccess, onScan, onAllowAccess)
}

/** One junk group. The whole row is one checkbox; groups slide in one after the other. */
@Composable
private fun CategoryRow(
    category: JunkCategory,
    checked: Boolean,
    index: Int,
    scanKey: Any,
    onToggle: () -> Unit,
) {
    val context = LocalContext.current
    // Previews have no clock to wait on, so show the row straight away there.
    val inPreview = LocalInspectionMode.current
    var visible by remember(scanKey) { mutableStateOf(inPreview) }
    LaunchedEffect(scanKey) {
        delay(index * 110L)
        visible = true
    }
    val kindTexts = category.kind.texts()
    val titleRes = kindTexts.title
    val empty = category.entries.isEmpty()
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(320)) + slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 2 },
    ) {
        var expanded by rememberSaveable(scanKey, category.kind) { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth()) {
          Hairline()
          Column {
            Row(
                Modifier
                    .bleedIntoGutter()
                    .clickable(enabled = !empty) { expanded = !expanded }
                    .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    // Empty folders weigh nothing, so show how many there are instead of "0 B".
                    if (category.kind == JunkKind.EmptyFolders && !empty) stringResource(R.string.junk_item_count, category.count)
                    else formatSize(context, category.bytes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
                Icon(
                    Icons.Rounded.ExpandMore, null, Modifier.rotate(turn),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (empty) 0f else 1f),
                )
                Box(
                    Modifier
                        .size(Dimens.MinTouchTarget)
                        .clickable(enabled = !empty, role = Role.Checkbox, onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) { SelectCircle(checked && !empty, enabled = !empty) }
            }
            AnimatedVisibility(expanded && !empty) {
                Column(Modifier.padding(bottom = Dimens.Md)) {
                    category.entries.sortedByDescending { it.bytes }.take(MAX_LISTED).forEach { e ->
                        val f = File(e.path)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
                        ) {
                            JunkPreview(e)
                            Column(Modifier.weight(1f)) {
                                Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    f.parentFile?.name.orEmpty(), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (e.bytes > 0) {
                                Text(
                                    formatSize(context, e.bytes), style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (category.count > MAX_LISTED) {
                        Text(
                            stringResource(R.string.junk_more, category.count - MAX_LISTED),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
          }
        }
    }
}

private const val MAX_LISTED = 50

private data class KindTexts(val icon: ImageVector, val title: Int, val hint: Int)

private fun JunkKind.texts(): KindTexts = when (this) {
    JunkKind.Cache -> KindTexts(Icons.Rounded.Cached, R.string.junk_cache, R.string.junk_cache_hint)
    JunkKind.Temp -> KindTexts(Icons.Rounded.Description, R.string.junk_temp, R.string.junk_temp_hint)
    JunkKind.Packages -> KindTexts(Icons.Rounded.Android, R.string.junk_packages, R.string.junk_packages_hint)
    JunkKind.Trashed -> KindTexts(Icons.Rounded.Description, R.string.junk_trashed, R.string.junk_trashed)
    JunkKind.ChatMedia -> KindTexts(Icons.Rounded.Description, R.string.junk_chat, R.string.junk_chat)
    JunkKind.EmptyFolders -> KindTexts(Icons.Rounded.FolderOff, R.string.junk_empty, R.string.junk_empty_hint)
}

/** Smoothly counts a byte total up or down instead of jumping. */
@Composable
private fun animatedBytes(target: Long): Long {
    val value by animateFloatAsState(target.toFloat(), tween(800, easing = FastOutSlowInEasing), label = "junkBytes")
    return value.toLong()
}

/**
 * The hero ring. Scanning: a comet arc spins and soft rings pulse out. Ready: the arc is the share of the found
 * junk that is ticked. Cleaning: the arc drains and sparkles fly off. Done: a check draws itself and a burst fades.
 */
@Composable
private fun Gauge(mode: GaugeMode, fraction: Float, centerText: String, caption: String) {
    val accent = AppTheme.extra.accent
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant

    val infinite = rememberInfiniteTransition(label = "gauge")
    val spin by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "spin")
    val pulse by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pulse")
    val sparkle by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "sparkle")
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow), label = "arc")
    val check by animateFloatAsState(if (mode == GaugeMode.Done) 1f else 0f, tween(650, delayMillis = 200, easing = FastOutSlowInEasing), label = "check")
    val burst by animateFloatAsState(if (mode == GaugeMode.Done) 1f else 0f, tween(1300, easing = FastOutSlowInEasing), label = "burst")
    val entrance = remember { Animatable(0.82f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }

    Box(
        Modifier
            .size(Dimens.RingSize + 40.dp)
            .scale(entrance.value)
            .semantics(mergeDescendants = true) { contentDescription = "$centerText. $caption" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(Dimens.RingSize + 40.dp)) {
            val stroke = 16.dp.toPx()
            val ring = Dimens.RingSize.toPx()
            val topLeft = Offset((size.width - ring) / 2 + stroke / 2, (size.height - ring) / 2 + stroke / 2)
            val arcSize = Size(ring - stroke, ring - stroke)
            val c = center

            if (mode == GaugeMode.Scanning || mode == GaugeMode.Cleaning) {
                repeat(2) { i ->
                    val p = (pulse + i * 0.5f) % 1f
                    drawCircle(accent.copy(alpha = (1f - p) * 0.35f), radius = ring / 2 * (0.9f + 0.22f * p), center = c, style = Stroke(2.dp.toPx()))
                }
            }
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))

            when (mode) {
                GaugeMode.Scanning -> rotate(spin, c) {
                    drawArc(
                        brush = Brush.sweepGradient(0f to Color.Transparent, 0.34f to primary, 1f to Color.Transparent, center = c),
                        startAngle = 0f, sweepAngle = 120f, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
                GaugeMode.Idle -> Unit
                else -> if (shown > 0.002f) rotate(-90f, c) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(primary, accent, primary), center = c),
                        startAngle = 0f, sweepAngle = 360f * shown, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }

            if (mode == GaugeMode.Cleaning) {
                for (i in 0 until 14) {
                    val t = (sparkle + i / 14f) % 1f
                    val angle = Math.toRadians((i * 360.0 / 14) + (i % 3) * 9)
                    val r = ring / 2 * (0.55f + 0.6f * t)
                    drawCircle(
                        accent.copy(alpha = 1f - t),
                        radius = (2.5f + (i % 3) * 1.5f).dp.toPx() * (1f - 0.5f * t),
                        center = Offset(c.x + cos(angle).toFloat() * r, c.y + sin(angle).toFloat() * r),
                    )
                }
            }
            if (mode == GaugeMode.Done && burst < 0.98f) {
                for (i in 0 until 18) {
                    val angle = Math.toRadians(i * 20.0)
                    val r = ring / 2 * (0.6f + 0.55f * burst)
                    drawCircle(
                        if (i % 2 == 0) accent else primary,
                        radius = (3f + (i % 3) * 1.5f).dp.toPx() * (1f - burst * 0.6f),
                        center = Offset(c.x + cos(angle).toFloat() * r, c.y + sin(angle).toFloat() * r),
                        alpha = 1f - burst,
                    )
                }
            }
            if (mode == GaugeMode.Done && check > 0f) {
                val s = ring * 0.34f
                val path = Path().apply {
                    moveTo(c.x - s * 0.55f, c.y - s * 0.55f)
                    lineTo(c.x - s * 0.15f, c.y - s * 0.12f)
                    lineTo(c.x + s * 0.55f, c.y - s * 0.95f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val part = Path()
                measure.getSegment(0f, measure.length * check, part, true)
                drawPath(part, accent, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Column(
            Modifier.padding(horizontal = 36.dp).padding(top = if (mode == GaugeMode.Done) 70.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                centerText,
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(
                caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

private val previewScan = JunkScan(
    listOf(
        JunkCategory(
            JunkKind.Cache,
            listOf(
                JunkEntry("/storage/emulated/0/Android/data/app/cache", 180_000_000L, true),
                JunkEntry("/storage/emulated/0/DCIM/.thumbnails", 42_000_000L, true),
            ),
        ),
        JunkCategory(JunkKind.Temp, listOf(JunkEntry("/storage/emulated/0/Download/setup.tmp", 8_000_000L, false))),
        JunkCategory(JunkKind.Packages, listOf(JunkEntry("/storage/emulated/0/Download/app-release.apk", 64_000_000L, false))),
        JunkCategory(JunkKind.Trashed, emptyList()),
        JunkCategory(JunkKind.ChatMedia, emptyList()),
        JunkCategory(JunkKind.EmptyFolders, listOf(JunkEntry("/storage/emulated/0/Old", 0L, true))),
    ),
)

private val previewEmptyScan = JunkScan(JunkKind.entries.map { JunkCategory(it, emptyList()) })

@Composable
private fun JunkPreviewContent(state: JunkState, hasAccess: Boolean) {
    JunkContent(
        state = state,
        hasAccess = hasAccess,
        onBack = {},
        onScan = {},
        onCancelScan = {},
        onToggle = {},
        onClean = {},
        onReset = {},
        onAllowAccess = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun JunkIntroPreview() {
    SpaceSaverTheme { JunkPreviewContent(JunkState.Intro, hasAccess = false) }
}

@Preview(showBackground = true)
@Composable
private fun JunkIntroDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { JunkPreviewContent(JunkState.Intro, hasAccess = false) }
}

@Preview(showBackground = true)
@Composable
private fun JunkScanningPreview() {
    SpaceSaverTheme { JunkPreviewContent(JunkState.Scanning(checked = 1240, foundBytes = 96_000_000L), hasAccess = true) }
}

@Preview(showBackground = true)
@Composable
private fun JunkResultsPreview() {
    SpaceSaverTheme {
        JunkPreviewContent(JunkState.Ready(previewScan, setOf(JunkKind.Cache), fullScan = true), hasAccess = true)
    }
}

@Preview(showBackground = true)
@Composable
private fun JunkResultsDarkPreview() {
    SpaceSaverTheme(darkTheme = true) {
        JunkPreviewContent(JunkState.Ready(previewScan, setOf(JunkKind.Cache), fullScan = false), hasAccess = false)
    }
}

@Preview(showBackground = true)
@Composable
private fun JunkNothingFoundPreview() {
    SpaceSaverTheme {
        JunkPreviewContent(JunkState.Ready(previewEmptyScan, emptySet(), fullScan = true), hasAccess = true)
    }
}

@Preview(showBackground = true)
@Composable
private fun JunkCleaningPreview() {
    SpaceSaverTheme { JunkPreviewContent(JunkState.Cleaning(totalBytes = 200_000_000L, freedBytes = 80_000_000L), hasAccess = true) }
}
