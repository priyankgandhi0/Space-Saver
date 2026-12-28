package com.app.spacesaver.ui.cleanup

import com.app.spacesaver.ui.components.formatSize
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import com.app.spacesaver.ui.theme.AppTheme
import kotlinx.coroutines.launch
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import com.app.spacesaver.ui.components.PackedGrid
import com.app.spacesaver.ui.components.gridDurationMs
import com.app.spacesaver.ui.components.gridProgressAt
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import com.app.spacesaver.R
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.data.model.CleanupResult
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.theme.Dimens

/**
 * Says only what MediaStore confirmed. On Android 11+ files go to Trash, so the text says
 * "Moved to Trash", never "Freed": space comes back when Trash is emptied.
 */
@Composable
fun ResultScreen(viewModel: CleanupViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    // The hero is dark purple in both themes, so the status bar icons stay white here.
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controls = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val before = controls?.isAppearanceLightStatusBars
        controls?.isAppearanceLightStatusBars = false
        onDispose { if (before != null) controls.isAppearanceLightStatusBars = before }
    }
    // Load the interstitial now so it is ready when the user taps Done. Only after a real cleanup.
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(result?.removed?.isNotEmpty()) {
        if (result?.removed?.isNotEmpty() == true) AdsManager.preloadInterstitial(context)
    }
    ResultContent(result, onDone, modifier)
}

@Composable
fun ResultContent(result: CleanupResult?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val title: String
    val body: String
    var extra: String? = null
    var headline: String? = null
    if (result == null) {
        title = stringResource(R.string.result_missing_title)
        body = stringResource(R.string.result_missing_body)
    } else if (result.removed.isEmpty()) {
        title = stringResource(R.string.result_title_none)
        body = stringResource(R.string.result_none_body)
    } else {
        title = stringResource(if (result.usedTrash) R.string.result_title_trashed else R.string.result_title_deleted)
        val n = result.removed.size
        headline = formatSize(context, result.removedBytes)
        body = pluralStringResource(R.plurals.files_count, n, n)
        if (result.usedTrash) extra = stringResource(R.string.result_trash_note)
    }
    val failedText = result?.failed?.takeIf { it.isNotEmpty() }?.let {
        stringResource(
            R.string.result_failed,
            pluralStringResource(R.plurals.files_count, it.size, it.size),
        )
    }

    if (headline != null && result != null) {
        SuccessContent(
            bytes = result.removedBytes,
            removedSizes = result.removed.map { it.sizeBytes },
            title = title,
            count = body,
            note = extra,
            failedText = failedText,
            onDone = onDone,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        extra?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        failedText?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        PrimaryButton(stringResource(R.string.action_done), onDone)
    }
}

/** Warm success screen: gradient hero like Home, a check that pops in, and a size that counts up. */
@Composable
private fun SuccessContent(
    bytes: Long,
    removedSizes: List<Long>,
    title: String,
    count: String,
    note: String?,
    failedText: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extra = AppTheme.extra
    // The packed-grid animation plays once per result (not again after a rotation), and is skipped
    // when the system has animations turned off.
    val animationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var played by rememberSaveable { mutableStateOf(false) }
    val seed = rememberSaveable { Random.nextInt(1, Int.MAX_VALUE) }
    val sizes = remember(removedSizes, seed) { removedSizes.shuffled(Random(seed)) }
    val grid = remember { Animatable(if (played || animationsOff || sizes.isEmpty()) 1f else 0f) }
    val pop = remember { Animatable(if (grid.value >= 1f) 1f else 0f) }
    LaunchedEffect(bytes) {
        if (grid.value < 1f) {
            delay(150)
            grid.animateTo(1f, tween(durationMillis = gridDurationMs(sizes.size, bytes), easing = LinearEasing))
        }
        played = true
        if (pop.value < 1f) {
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    val shownBytes = if (grid.value >= 1f) bytes else gridProgressAt(sizes, grid.value).bytes

    // Scrolls as a whole: the hero keeps its natural height and Done stays right under it, so a tall
    // native ad below can never squeeze the result or push Done off screen.
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(Brush.verticalGradient(listOf(extra.heroStart, extra.heroEnd)))
                // The gradient runs under the status bar; the content stays below it.
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(Dimens.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(Dimens.Md, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The packed grid clears, then fades out as the check pops in over the same spot.
            Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                PackedGrid(
                    sizes = sizes,
                    t = grid.value,
                    seed = seed,
                    color = extra.onHero,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = (1f - pop.value * 1.5f).coerceIn(0f, 1f) },
                )
                Box(
                    Modifier
                        .size(112.dp)
                        .scale(pop.value)
                        .clip(CircleShape)
                        .background(extra.onHero.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(76.dp).clip(CircleShape).background(extra.onHero),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = extra.heroEnd,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Dimens.Sm))
            Text(
                stringResource(R.string.result_cheer),
                style = MaterialTheme.typography.titleLarge,
                color = extra.onHero.copy(alpha = 0.9f),
            )
            Text(
                formatSize(context, shownBytes),
                style = MaterialTheme.typography.displayLarge,
                color = extra.onHero,
                textAlign = TextAlign.Center,
            )
            Text(
                "$title · $count",
                style = MaterialTheme.typography.titleMedium,
                color = extra.onHero.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(Dimens.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            note?.let {
                Text(
                    it,
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(Dimens.Md),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            failedText?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            PrimaryButton(stringResource(R.string.action_done), onDone)
            // Below Done, never between the result and its button; portrait only.
            if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT) NativeAdCard()
        }
    }
}
