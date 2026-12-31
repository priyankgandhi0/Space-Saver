package com.app.spacesaver.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.app.spacesaver.ui.theme.AppTheme
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Splash decoration: rows of blocks like a storage map, clear in the middle so the logo and name stand out.
 * The pattern is fixed (seeded) and is not a storage figure.
 */
@Composable
fun SplashBackground(modifier: Modifier = Modifier) {
    val extra = AppTheme.extra
    val neutral = MaterialTheme.colorScheme.onBackground
    val neutralAlpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.10f else 0.09f
    val accents = listOf(extra.chartApps, extra.chartVideos, extra.chartPhotos)

    Canvas(modifier) {
        val random = Random(7)
        val widths = listOf(42.dp, 64.dp, 96.dp)
        val height = 52.dp.toPx()
        val gap = 8.dp.toPx()
        val corner = CornerRadius(16.dp.toPx())

        var top = -gap
        while (top < size.height) {
            var left = -random.nextInt(0, 40).dp.toPx()
            while (left < size.width) {
                val width = widths.random(random).toPx()
                // About one block in four takes a category colour.
                val accent = if (random.nextInt(4) == 0) accents.random(random) else null
                // 0 around the centre of the screen, rising to 1 towards the edges.
                val distance = hypot(
                    (left + width / 2 - center.x) / 210.dp.toPx(),
                    (top + height / 2 - center.y) / 380.dp.toPx(),
                )
                val fade = ((distance - 0.35f) / 0.65f).coerceIn(0f, 1f)
                drawRoundRect(
                    color = accent ?: neutral,
                    topLeft = Offset(left, top),
                    size = Size(width - gap, height),
                    cornerRadius = corner,
                    alpha = fade * if (accent != null) 0.20f else neutralAlpha,
                )
                left += width
            }
            top += height + gap
        }
    }
}
