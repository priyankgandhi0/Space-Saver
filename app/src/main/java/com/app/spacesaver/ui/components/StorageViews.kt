package com.app.spacesaver.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.app.spacesaver.R
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/**
 * Ring showing used / total storage. Text is passed in already formatted so the ring
 * never invents numbers. [fraction] is used space from 0f to 1f.
 */
@Composable
fun StorageRing(
    fraction: Float,
    usedText: String,
    totalText: String,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val track = trackColor
    val progress = progressColor
    val target = fraction.coerceIn(0f, 1f)
    val percent = (target * 100).toInt()
    val inPreview = LocalInspectionMode.current
    val ringDescription =
        stringResource(R.string.storage_ring_description, usedText, totalText, percent)
    // Animates in on first show. Previews show the final value straight away.
    val animated = remember { Animatable(if (inPreview) target else 0f) }
    LaunchedEffect(target) { animated.animateTo(target, tween(900, easing = FastOutSlowInEasing)) }
    Box(
        modifier = modifier
            .size(Dimens.RingSize)
            .semantics { contentDescription = ringDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(Dimens.RingSize)) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                progress, -90f, 360f * animated.value, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                usedText,
                style = MaterialTheme.typography.headlineMedium,
                color = textColor,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.storage_used_of_total, totalText),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor.copy(alpha = 0.75f),
            )
        }
    }
}

/** [onClick] opens the category's detail screen; null for entries that have none (Apps, Other). */
data class CategorySegment(
    val label: String,
    val sizeText: String,
    val bytes: Long,
    val color: Color,
    val onClick: (() -> Unit)? = null,
)

/**
 * Thin segmented bar plus legend. Every colour is paired with a text label. [freeBytes] adds an empty track at the
 * end so the bar reads as the whole disk; pass 0 to fill the bar with the segments only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryBar(segments: List<CategorySegment>, modifier: Modifier = Modifier, freeBytes: Long = 0L) {
    val total = (segments.sumOf { it.bytes } + freeBytes.coerceAtLeast(0L)).coerceAtLeast(1L)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Md)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            segments.filter { it.bytes > 0 }.forEach { s ->
                Box(
                    Modifier
                        .weight(s.bytes.toFloat() / total)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(s.color),
                )
            }
            if (freeBytes > 0) {
                Box(
                    Modifier
                        .weight(freeBytes.toFloat() / total)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AppTheme.extra.track),
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            segments.forEach { s ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .heightIn(min = 32.dp)
                        .then(
                            if (s.onClick != null) Modifier.clickable(
                                role = Role.Button,
                                onClick = s.onClick
                            ) else Modifier
                        )
                        .padding(all = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(s.color))
                    Text(
                        "  ${s.label} · ${s.sizeText}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (s.onClick != null) {
                        Icon(
                            Icons.Rounded.ChevronRight, null,
                            Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StorageViewsPreview() {
    SpaceSaverTheme {
        val extra = AppTheme.extra
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Lg)) {
            StorageRing(0.62f, "79 GB", "128 GB")
            CategoryBar(
                listOf(
                    CategorySegment("Apps", "30 GB", 30, extra.chartApps),
                    CategorySegment("Videos", "20 GB", 20, extra.chartVideos),
                    CategorySegment("Photos", "15 GB", 15, extra.chartPhotos),
                    CategorySegment("Audio", "4 GB", 4, extra.chartAudio),
                    CategorySegment("Other", "10 GB", 10, extra.chartOther),
                ),
            )
        }
    }
}
