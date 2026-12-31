package com.app.spacesaver.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Left edge and width of the four segments at each step, in units of a 141-wide bar. The first step is the logo. */
private val steps = listOf(
    floatArrayOf(0f, 50f, 56f, 32f, 94f, 21f, 121f, 20f),
    floatArrayOf(0f, 24f, 30f, 52f, 88f, 30f, 124f, 17f),
    floatArrayOf(0f, 40f, 46f, 22f, 74f, 44f, 124f, 17f),
)

/**
 * Indeterminate loader: the logo's storage bar, with its segments growing and shrinking. The sizes are decoration
 * only, not real storage figures.
 */
@Composable
fun StorageLoader(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "storageLoader").animateFloat(
        initialValue = 0f,
        targetValue = steps.size.toFloat(),
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val extra = AppTheme.extra
    val colors = listOf(
        extra.chartApps,
        extra.chartVideos,
        extra.chartPhotos,
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f),
    )
    Canvas(
        modifier
            .size(width = 112.dp, height = 18.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        // Read here so each frame only redraws, without recomposing.
        val step = phase.toInt() % steps.size
        val from = steps[step]
        val to = steps[(step + 1) % steps.size]
        val t = FastOutSlowInEasing.transform(phase - phase.toInt())
        val unit = size.width / 141f
        val corner = CornerRadius(size.height * 0.36f)
        colors.forEachIndexed { i, color ->
            val left = lerp(from[i * 2], to[i * 2], t) * unit
            val width = lerp(from[i * 2 + 1], to[i * 2 + 1], t) * unit
            drawRoundRect(color, Offset(left, 0f), Size(width, size.height), corner)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StorageLoaderPreview() {
    SpaceSaverTheme { StorageLoader() }
}
