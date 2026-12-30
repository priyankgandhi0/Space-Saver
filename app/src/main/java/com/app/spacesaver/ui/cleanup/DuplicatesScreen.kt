package com.app.spacesaver.ui.cleanup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.ads.BannerAd
import com.app.spacesaver.data.model.DuplicateGroup
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.Selection
import com.app.spacesaver.data.model.canSelect
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.ui.components.MediaTile
import com.app.spacesaver.ui.components.TileRow
import com.app.spacesaver.ui.components.rememberTileColumns
import com.app.spacesaver.ui.components.MediaThumbnail
import com.app.spacesaver.ui.components.SelectMorePhotosAction
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SelectionBar
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import androidx.compose.ui.tooling.preview.Preview
import java.text.DateFormat

/**
 * Files with exactly the same content, in groups. The oldest copy of each group is the original. Extra copies are
 * ticked for you; at least one copy of every group can never be ticked, so no file is ever removed completely.
 */
@Composable
fun DuplicatesScreen(
    viewModel: CleanupViewModel,
    onBack: () -> Unit,
    onReview: () -> Unit,
    onAllowAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val progress by viewModel.scanProgress.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.open(CleanupSource.Duplicates) }
    DuplicatesContent(
        state = state,
        selection = selection,
        groups = groups,
        progress = progress,
        filter = filter,
        onBack = onBack,
        onCancelScan = {
            viewModel.cancelScan()
            onBack()
        },
        onRetry = { viewModel.open(CleanupSource.Duplicates) },
        onAllowAccess = onAllowAccess,
        onFilter = viewModel::setFilter,
        onSelectExtras = viewModel::selectExtras,
        onClearDuplicates = viewModel::clearDuplicates,
        onToggle = viewModel::toggle,
        onReview = {
            viewModel.beginReview()
            onReview()
        },
        modifier = modifier,
    )
}

@Composable
private fun DuplicatesContent(
    state: FileListState,
    selection: Selection,
    groups: List<DuplicateGroup>,
    progress: Pair<Int, Int>?,
    filter: MediaType?,
    onBack: () -> Unit,
    onCancelScan: () -> Unit,
    onRetry: () -> Unit,
    onAllowAccess: () -> Unit,
    onFilter: (MediaType?) -> Unit,
    onSelectExtras: (List<DuplicateGroup>) -> Unit,
    onClearDuplicates: (List<DuplicateGroup>) -> Unit,
    onToggle: (MediaItem) -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
    val unknownDate = stringResource(R.string.unknown_date)

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // While files are ticked, the back arrow becomes an X that unticks them (same as the storage screens).
        val selecting = selection.pick((state as? FileListState.Ready)?.items.orEmpty()).isNotEmpty()
        ScreenHeader(
            stringResource(R.string.dup_title),
            if (selecting) ({ onClearDuplicates(groups) }) else onBack,
            Modifier.padding(horizontal = Dimens.Xs),
            selecting = selecting,
        ) { SelectMorePhotosAction() }
        when (val s = state) {
            FileListState.Loading -> Scanning(progress, onCancelScan)
            FileListState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.large_error_title),
                    stringResource(R.string.dup_error_body),
                    onRetry = onRetry,
                ),
            )
            FileListState.NoAccess -> StateView(
                ViewState.PermissionDenied(
                    stringResource(R.string.large_no_access_title),
                    stringResource(R.string.large_no_access_body),
                    stringResource(R.string.action_allow),
                    onAllowAccess,
                ),
            )
            is FileListState.Ready -> {
                if (groups.isEmpty()) {
                    // A rescan after returning from Review can still be running; keep showing its progress.
                    if (progress != null) Scanning(progress, onCancelScan)
                    else StateView(ViewState.Empty(stringResource(R.string.dup_empty_title), stringResource(R.string.dup_empty_body)))
                } else {
                    val tileColumns = rememberTileColumns()
                    val selectedItems = selection.pick(s.items)
                    val extrasCount = groups.sumOf { it.extras.size }
                    // Groups hold one kind of file each, so the type filter picks whole groups.
                    val types = MediaType.entries.filter { t -> groups.any { it.keeper.type == t } }
                    val activeFilter = filter?.takeIf { it in types }
                    val shown = if (activeFilter == null) groups else groups.filter { it.keeper.type == activeFilter }
                    val allExtrasTicked = shown.all { g -> g.extras.all { selection.isSelected(it.key) } }
                    LazyColumn(Modifier.weight(1f)) {
                        // Everything above the groups scrolls with them, so the list stays reachable in landscape.
                        item(key = "header") {
                            Column {
                                // At the very top of the list, away from checkboxes and Review.
                                BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter))
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.dup_summary,
                                            pluralStringResource(R.plurals.dup_groups, groups.size, groups.size),
                                            pluralStringResource(R.plurals.dup_extras, extrasCount, extrasCount),
                                            formatSize(context, groups.sumOf { it.extraBytes }),
                                        ),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        stringResource(R.string.dup_rule),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TypeFilterChips(filter = activeFilter, types = types, onFilter = onFilter)
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    // TextButton has 12 dp of side padding; shift it so the text ends at the screen gutter,
                                    // in line with the row checkboxes below.
                                    TextButton(
                                        modifier = Modifier.offset(x = Dimens.Md),
                                        onClick = { if (allExtrasTicked) onClearDuplicates(shown) else onSelectExtras(shown) },
                                    ) {
                                        Text(stringResource(if (allExtrasTicked) R.string.action_clear_selection else R.string.dup_select_extras))
                                    }
                                }
                            }
                        }
                        shown.forEachIndexed { index, group ->
                            item(key = "h-$index-${group.keeper.type}-${group.keeper.id}") { GroupHeader(index + 1, group) }
                            items(group.items.chunked(tileColumns), key = { "r-${it.first().type}-${it.first().id}" }) { rowItems ->
                                TileRow(rowItems, columns = tileColumns) { item ->
                                    val ticked = selection.isSelected(item.key)
                                    // The last copy left unticked cannot be ticked.
                                    val locked = !ticked && !selection.canSelect(group, item.key)
                                    MediaTile(
                                        name = item.name,
                                        date = item.dateText(dateFormat, unknownDate),
                                        sizeText = formatSize(context, item.sizeBytes),
                                        selected = ticked,
                                        onSelectedChange = { onToggle(item) },
                                        badge = if (locked) stringResource(R.string.dup_kept_badge) else null,
                                        enabled = !locked,
                                        thumbnail = { MediaThumbnail(item) },
                                    )
                                }
                            }
                        }
                    }
                    SelectionBar(
                        count = selectedItems.size,
                        sizeText = formatSize(context, selectedItems.totalBytes()),
                        actionText = stringResource(R.string.action_review),
                        onAction = onReview,
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(number: Int, group: DuplicateGroup) {
    val context = LocalContext.current
    Text(
        stringResource(
            R.string.dup_group_header,
            number,
            pluralStringResource(R.plurals.dup_copies, group.items.size, group.items.size),
            formatSize(context, group.keeper.sizeBytes),
        ).uppercase(),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Dimens.ScreenGutter, end = Dimens.ScreenGutter, top = Dimens.Lg, bottom = Dimens.Xs),
    )
}

@Composable
private fun Scanning(progress: Pair<Int, Int>?, onCancel: () -> Unit) {
    ScanningScreen(
        title = stringResource(R.string.dup_scanning_title),
        body = stringResource(R.string.dup_scanning_body),
        progress = progress,
        onCancel = onCancel,
    )
}

private val previewGroups = listOf(
    DuplicateGroup(
        listOf(
            MediaItem(1, "IMG_2041.jpg", "DCIM/Camera", 1_690_000_000L, 4_200_000L, MediaType.Image),
            MediaItem(2, "IMG_2041 (1).jpg", "Download", 1_700_000_000L, 4_200_000L, MediaType.Image),
            MediaItem(3, "IMG_2041_copy.jpg", "WhatsApp/Media", 1_701_000_000L, 4_200_000L, MediaType.Image),
        ),
    ),
    DuplicateGroup(
        listOf(
            MediaItem(4, "Screenshot_1.png", "Pictures/Screenshots", 1_690_000_000L, 1_100_000L, MediaType.Image),
            MediaItem(5, "Screenshot_1 (1).png", "Download", 1_700_000_000L, 1_100_000L, MediaType.Image),
        ),
    ),
)

@Composable
private fun DuplicatesPreviewContent(state: FileListState, groups: List<DuplicateGroup>, progress: Pair<Int, Int>? = null) {
    val ticked = groups.flatMap { it.extras }.map { it.key }.toSet()
    DuplicatesContent(
        state = state,
        selection = Selection(ticked),
        groups = groups,
        progress = progress,
        filter = null,
        onBack = {},
        onCancelScan = {},
        onRetry = {},
        onAllowAccess = {},
        onFilter = {},
        onSelectExtras = {},
        onClearDuplicates = {},
        onToggle = {},
        onReview = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun DuplicatesScreenPreview() {
    SpaceSaverTheme {
        DuplicatesPreviewContent(FileListState.Ready(previewGroups.flatMap { it.items }), previewGroups)
    }
}

@Preview(showBackground = true)
@Composable
private fun DuplicatesScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) {
        DuplicatesPreviewContent(FileListState.Ready(previewGroups.flatMap { it.items }), previewGroups)
    }
}

@Preview(showBackground = true)
@Composable
private fun DuplicatesScanningPreview() {
    SpaceSaverTheme { DuplicatesPreviewContent(FileListState.Loading, emptyList(), progress = 40 to 120) }
}

@Preview(showBackground = true)
@Composable
private fun DuplicatesEmptyPreview() {
    SpaceSaverTheme { DuplicatesPreviewContent(FileListState.Ready(emptyList()), emptyList()) }
}
