package com.app.spacesaver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.app.spacesaver.R
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Card with 20dp radius, 1dp outline and no shadow. */
@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val shape = RoundedCornerShape(Dimens.CardRadius)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, border = border) { content() }
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, border = border) { content() }
    }
}

/** Icon, title, real reclaimable size, chevron. */
@Composable
fun CleanupCard(
    icon: ImageVector,
    title: String,
    sizeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier.fillMaxWidth(), onClick) {
        Row(
            Modifier
                .heightIn(min = 72.dp)
                .padding(Dimens.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Lg),
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.IconSize))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    sizeText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Thumbnail slot, name, folder, date, size, checkbox. Row is selectable as a whole. */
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
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .clickable(enabled = enabled, role = Role.Checkbox) { onSelectedChange(!selected) }
            // Padding after clickable, so the tap area and highlight reach both screen edges.
            .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Box(
            Modifier
                .size(56.dp)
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
        Text(sizeText, style = MaterialTheme.typography.labelLarge)
        Checkbox(checked = selected, onCheckedChange = null, enabled = enabled)
    }
}

/** One cell of the 3-column grid: thumbnail slot, size badge, checkbox. */
@Composable
fun MediaGridItem(
    sizeText: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    thumbnail: @Composable () -> Unit = {},
) {
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Checkbox) { onSelectedChange(!selected) },
    ) {
        thumbnail()
        Surface(
            Modifier
                .align(Alignment.BottomStart)
                .padding(Dimens.Xs),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Text(sizeText, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
        }
        Checkbox(selected, null, Modifier.align(Alignment.TopEnd))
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
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = Dimens.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                lastUsed,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(appSizeText, style = MaterialTheme.typography.labelLarge)
            Text(
                cacheSizeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Sticky bottom bar: "12 selected · 1.4 GB" and the action. Hidden when nothing is selected. */
@Composable
fun SelectionBar(
    count: Int,
    sizeText: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count == 0) return
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        Row(
            Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            Text(
                stringResource(R.string.selected_count_size, count, sizeText),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            PrimaryButton(actionText, onAction, Modifier.width(160.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RowsPreview() {
    SpaceSaverTheme {
        Column(Modifier.padding(Dimens.ScreenGutter), verticalArrangement = Arrangement.spacedBy(Dimens.Md)) {
            CleanupCard(Icons.Rounded.Videocam, "Large videos", "2.1 GB", {})
            FileRow("VID_2024.mp4", "Camera", "12 Mar 2024", "812 MB", true, {})
            AppRow("Example", "No usage recorded", "120 MB", "34 MB", {})
            SelectionBar(12, "1.4 GB", "Review", {})
            Spacer(Modifier.size(1.dp))
        }
    }
}
