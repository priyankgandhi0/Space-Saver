package com.app.spacesaver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.app.spacesaver.R
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Card with an 18dp radius, 1dp outline and no shadow. Used for ads, permission cards and other boxed content. */
@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val shape = RoundedCornerShape(18.dp)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, border = border) { content() }
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, border = border) { content() }
    }
}

/** Thumbnail slot, name, folder, date, size, round tick. Row is selectable as a whole. */
@Composable
fun FileRow(
    name: String,
    folder: String,
    date: String,
    sizeText: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    thumbnail: @Composable () -> Unit = {},
    /** False for a row that cannot be ticked, e.g. the copy that is always kept. */
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        // Line above each row (like ActionRow), so the last row has none under it.
        Hairline(Modifier.padding(horizontal = Dimens.ScreenGutter))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget)
                .clickable(enabled = enabled, role = Role.Checkbox) { onSelectedChange(!selected) }
                // Padding after clickable, so the tap area and highlight reach both screen edges.
                .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { thumbnail() }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(folder, date).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(sizeText, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectCircle(selected, enabled = enabled)
        }
    }
}

/**
 * One cell of the 3-column grid: square thumbnail with a round tick and the size in its corner, then name and date
 * under it. [badge] is a small label on the thumbnail (e.g. "Kept"). A tile with [enabled] false cannot be ticked,
 * so it shows no tick at all.
 */
@Composable
fun MediaTile(
    name: String,
    date: String,
    sizeText: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    enabled: Boolean = true,
    thumbnail: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = enabled, role = Role.Checkbox) { onSelectedChange(!selected) },
            contentAlignment = Alignment.Center,
        ) {
            thumbnail()
            if (badge != null) {
                Surface(
                    Modifier.align(Alignment.BottomStart).padding(6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Text(badge, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            Surface(
                Modifier.align(Alignment.BottomEnd).padding(6.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Text(sizeText, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
            }
            if (enabled) {
                // A soft dark disc keeps the empty tick visible on bright pictures.
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(2.dp),
                ) { SelectCircle(selected) }
            }
        }
        Text(
            name,
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            date,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * How many tiles fit across: 3 on a phone held upright, more on wide windows (landscape, tablets) so a tile stays
 * about 120 dp wide instead of growing into a huge square.
 */
@Composable
fun rememberTileColumns(): Int {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return (widthDp / 120).coerceIn(3, 8)
}

/** A row of up to [columns] tiles; a short last row keeps the same tile width. Use as one item of a LazyColumn. */
@Composable
fun <T> TileRow(cells: List<T>, modifier: Modifier = Modifier, columns: Int = 3, tile: @Composable (T) -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Xs),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
    ) {
        cells.forEach { Box(Modifier.weight(1f)) { tile(it) } }
        repeat(columns - cells.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Icon slot, name, last used, app size, cache size. */
@Composable
fun AppRow(
    name: String,
    lastUsed: String,
    appSizeText: String,
    cacheSizeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .bleedIntoGutter()
                .heightIn(min = Dimens.MinTouchTarget)
                .clickable(onClick = onClick)
                .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { icon() }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    lastUsed,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(appSizeText, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    cacheSizeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Sticky bottom bar: "12 selected" over the size, and the action. Hidden when nothing is selected. */
@Composable
fun SelectionBar(
    count: Int,
    sizeText: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count == 0) return
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Hairline(Modifier.padding(horizontal = Dimens.ScreenGutter))
        Row(
            Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.selected_count, count), style = MaterialTheme.typography.labelLarge)
                Text(sizeText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PrimaryButton(actionText, onAction, Modifier.width(150.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RowsPreview() {
    SpaceSaverTheme {
        Column(Modifier.padding(Dimens.ScreenGutter)) {
            ActionRow(painterResource(R.drawable.ic_large_files), "Large files", {}, subtitle = "14 files · 8.4 GB")
            FileRow("VID_2024.mp4", "Camera", "12 Mar 2024", "812 MB", true, {})
            AppRow("Example", "No usage recorded", "120 MB", "Cache 34 MB", {})
            SelectionBar(12, "1.4 GB", "Review", {})
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RowsDarkPreview() {
    SpaceSaverTheme(darkTheme = true) {
        Column(Modifier.padding(Dimens.ScreenGutter)) {
            ActionRow(painterResource(R.drawable.ic_large_files), "Large files", {}, subtitle = "14 files · 8.4 GB")
            FileRow("VID_2024.mp4", "Camera", "12 Mar 2024", "812 MB", true, {})
            AppRow("Example", "No usage recorded", "120 MB", "Cache 34 MB", {})
            SelectionBar(12, "1.4 GB", "Review", {})
        }
    }
}
