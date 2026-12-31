package com.app.spacesaver.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/**
 * The app logo: the Home storage bar (apps, videos, photos, free space) on a rounded square. Same geometry as the
 * launcher icon. Pass a transparent [background] for the bare bar; [size] then matches the system splash at 192dp.
 */
@Composable
fun LogoMark(
    background: Color,
    free: Color,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    val extra = AppTheme.extra
    Canvas(modifier.size(size)) {
        val w = this.size.width
        drawRoundRect(background, cornerRadius = CornerRadius(w * 0.26f))
        // Units of the launcher icon's visible 72x72 area.
        val unit = w / 72f
        val height = 14f * unit
        fun segment(left: Float, width: Float, color: Color) = drawRoundRect(
            color,
            topLeft = Offset(left * unit, (w - height) / 2),
            size = Size(width * unit, height),
            cornerRadius = CornerRadius(minOf(5.04f, width / 2) * unit, 5.04f * unit),
        )
        segment(9f, 19f, extra.chartApps)
        segment(30.5f, 12f, extra.chartVideos)
        segment(45f, 8f, extra.chartPhotos)
        segment(55.5f, 7.5f, free)
    }
}

@Preview
@Composable
private fun LogoMarkPreview() {
    SpaceSaverTheme {
        LogoMark(background = MaterialTheme.colorScheme.primary, free = AppTheme.extra.track)
    }
}
