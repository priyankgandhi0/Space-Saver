package com.app.spacesaver.ui.components

import androidx.compose.ui.layout.layout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.spacesaver.R
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import androidx.compose.ui.text.TextStyle

/**
 * Building blocks of the editorial look. Everything reads colours from the theme, so light and dark both work.
 */

/** Small tracked-out label such as "STORAGE USED". Always upper case. */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = color)
}

/** Muted line of explanation under the header. The screen's title is in the header itself. */
@Composable
fun ScreenSubtitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 1dp divider in the theme's outline colour. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline),
    )
}

/** Rounded square with an indigo glyph: the leading icon of list rows. */
@Composable
fun IconChip(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = Dimens.IconChip) =
    IconChip(rememberVectorPainter(icon), modifier, size)

/** Same chip for the app's own drawable icons (`R.drawable.ic_*`). */
@Composable
fun IconChip(icon: Painter, modifier: Modifier = Modifier, size: Dp = Dimens.IconChip) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = AppTheme.extra.accent)
    }
}

/**
 * Widens a row that sits inside the screen gutter out to both screen edges, so it can be tapped and highlights
 * across the whole width. Put the same gutter back as padding after the click modifier.
 */
fun Modifier.bleedIntoGutter(gutter: Dp = Dimens.ScreenGutter): Modifier = layout { measurable, constraints ->
    val extra = gutter.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-extra, 0) }
}

/**
 * Icon chip, title, optional subtitle, optional trailing text and an arrow, over a hairline.
 * Place it inside a column that already has the screen gutter.
 */
@Composable
fun ActionRow(
    icon: Painter,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null,
    /** Rows that sit side by side use the same [minHeight] and [subtitleMaxLines] so they all come out the same size. */
    minHeight: Dp = 64.dp,
    subtitleMaxLines: Int = Int.MAX_VALUE,
    /** False where rows sit side by side, so one row's tap area does not cover its neighbour. */
    edgeToEdge: Boolean = true,
) {
    val inset = if (edgeToEdge) Dimens.ScreenGutter else 0.dp
    Column(modifier.fillMaxWidth()) {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .bleedIntoGutter(inset)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = minHeight)
                .padding(horizontal = inset, vertical = Dimens.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            IconChip(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Text(trailing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                painterResource(R.drawable.ic_back), null,
                Modifier.size(20.dp).rotate(180f),
            )
        }
    }
}

/** Round tick mark that replaces the square checkbox. The row around it handles the click. */
@Composable
fun SelectCircle(selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val base = Modifier
        .size(22.dp)
        .clip(CircleShape)
    Box(
        modifier.then(
            if (selected) {
                base.background(scheme.primary.copy(alpha = if (enabled) 1f else 0.4f))
            } else {
                base.border(1.6.dp, if (enabled) scheme.onSurfaceVariant else scheme.outline, CircleShape)
            },
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = scheme.onPrimary)
    }
}

/**
 * Plain text tabs with an underline under the selected one, replacing filter chips.
 * [labels] and [selectedIndex] are by position; [selectedIndex] -1 selects none.
 */
@Composable
fun TextTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The hairline runs along the bottom; the selected tab's indicator is drawn on top of it.
    Box(modifier.fillMaxWidth()) {
        Hairline(Modifier.align(Alignment.BottomCenter).padding(horizontal = Dimens.ScreenGutter))
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenGutter),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Xl),
        ) {
            labels.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Column(
                    Modifier
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                        .width(IntrinsicSize.Max)
                        .height(Dimens.MinTouchTarget),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent),
                    )
                }
            }
        }
    }
}

/**
 * A formatted size such as "86 GB" drawn as a very light big number with a small unit next to it.
 * Falls back to the whole text when there is no unit.
 */
@Composable
fun HeroNumber(
    text: String,
    modifier: Modifier = Modifier,
    numberStyle: TextStyle = MaterialTheme.typography.displayLarge,
) {
    val cut = text.lastIndexOfAny(charArrayOf(' ', '\u00A0', '\u202F'))
    val number = if (cut > 0) text.substring(0, cut) else text
    val unit = if (cut > 0) text.substring(cut + 1) else ""
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(number, style = numberStyle, fontWeight = FontWeight.Medium, maxLines = 1)
        if (unit.isNotEmpty()) {
            Text(
                unit,
                Modifier.padding(start = 6.dp, bottom = 10.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
