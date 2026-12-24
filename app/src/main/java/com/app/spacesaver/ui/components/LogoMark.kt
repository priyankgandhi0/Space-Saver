package com.app.spacesaver.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/**
 * Rounded square with three stacked storage bars. The top bar is short: freed space.
 * Colours are passed in so the logo follows the theme.
 */
@Composable
fun LogoMark(
    background: Color,
    bars: Color,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        drawRoundRect(background, cornerRadius = CornerRadius(w * 0.26f))
        val barH = w * 0.11f
        val left = w * 0.22f
        val full = w * 0.56f
        val gap = w * 0.085f
        val top = (w - (barH * 3 + gap * 2)) / 2
        val radius = CornerRadius(barH / 2)
        // Top bar: short, showing freed space.
        drawRoundRect(bars.copy(alpha = 0.55f), Offset(left, top), Size(full * 0.45f, barH), radius)
        drawRoundRect(bars, Offset(left, top + barH + gap), Size(full, barH), radius)
        drawRoundRect(bars, Offset(left, top + (barH + gap) * 2), Size(full, barH), radius)
    }
}

@Preview
@Composable
private fun LogoMarkPreview() {
    SpaceSaverTheme {
        LogoMark(background = Color(0xFF4F46E5), bars = Color.White)
    }
}
