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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.border
import com.app.spacesaver.ui.components.HeroNumber
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.theme.Dimens
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/**
 * Says only what MediaStore confirmed. On Android 11+ files go to Trash, so the text says
 * "Moved to Trash", never "Freed": space comes back when Trash is emptied.
 */
@Composable
fun ResultScreen(viewModel: CleanupViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    // Load the interstitial now so it is ready when the user taps Done. Only after a real cleanup.
    val context = LocalContext.current
    LaunchedEffect(result?.removed?.isNotEmpty()) {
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
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        // Three parts so portrait stacks them and landscape puts the animation beside the text and Done.
        val animation: @Composable () -> Unit = {
            // The packed grid clears, then fades out as the check pops in over the same spot.
            Box(Modifier.fillMaxWidth().height(if (landscape) 180.dp else 200.dp), contentAlignment = Alignment.Center) {
                PackedGrid(
                    sizes = sizes,
                    t = grid.value,
                    seed = seed,
                    color = extra.accent,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = (1f - pop.value * 1.5f).coerceIn(0f, 1f) },
                )
                Box(
                    Modifier
                        .size(88.dp)
                        .scale(pop.value)
                        .border(1.6.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        val summary: @Composable () -> Unit = {
            Kicker(title)
            HeroNumber(formatSize(context, shownBytes))
            Text(
                "${stringResource(R.string.result_cheer)} $count",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        val footer: @Composable () -> Unit = {
            note?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            failedText?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            PrimaryButton(stringResource(R.string.action_done), onDone)
        }
        if (landscape) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { animation() }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    summary()
                    footer()
                }
            }
            // Below the result and Done, off screen until scrolled to, so it never pushes Done away.
            Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter)) { NativeAdCard(compact = true) }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Lg),
                verticalArrangement = Arrangement.spacedBy(Dimens.Md, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                animation()
                summary()
            }
            Column(
                Modifier.fillMaxWidth().padding(Dimens.ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                footer()
                // Below Done, never between the result and its button; portrait only.
                NativeAdCard()
            }
        }
    }
}

private fun previewItem(id: Long, name: String, sizeBytes: Long) = MediaItem(
    id = id,
    name = name,
    folder = "DCIM/Camera",
    dateModifiedSec = 1_700_000_000L,
    sizeBytes = sizeBytes,
    type = MediaType.Video,
)

private val previewResult = CleanupResult(
    removed = listOf(
        previewItem(1, "VID_0001.mp4", 420_000_000L),
        previewItem(2, "VID_0002.mp4", 180_000_000L),
        previewItem(3, "VID_0003.mp4", 95_000_000L),
    ),
    failed = emptyList(),
    usedTrash = true,
)

@Preview(showBackground = true)
@Composable
private fun ResultSuccessPreview() {
    SpaceSaverTheme { ResultContent(result = previewResult, onDone = {}) }
}

@Preview(showBackground = true)
@Composable
private fun ResultSuccessDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { ResultContent(result = previewResult, onDone = {}) }
}

@Preview(showBackground = true)
@Composable
private fun ResultNothingRemovedPreview() {
    SpaceSaverTheme {
        ResultContent(
            result = CleanupResult(removed = emptyList(), failed = previewResult.removed, usedTrash = true),
            onDone = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ResultMissingPreview() {
    SpaceSaverTheme { ResultContent(result = null, onDone = {}) }
}
