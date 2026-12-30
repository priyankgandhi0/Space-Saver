package com.app.spacesaver.ui.cleanup

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.ads.BannerAd
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.Selection
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.ui.components.FileRow
import com.app.spacesaver.ui.components.MediaThumbnail
import com.app.spacesaver.ui.components.MediaTile
import com.app.spacesaver.ui.components.PermissionCard
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.ScreenSubtitle
import com.app.spacesaver.ui.components.SelectMorePhotosAction
import com.app.spacesaver.ui.components.SelectionBar
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.TextTabs
import com.app.spacesaver.ui.components.TileRow
import com.app.spacesaver.ui.components.rememberTileColumns
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import androidx.compose.ui.tooling.preview.Preview
import java.text.DateFormat
import java.util.Date

/** Files over 100 MB. The user ticks what to review; nothing is ticked at the start. */
@Composable
fun FileListScreen(
    viewModel: CleanupViewModel,
    onBack: () -> Unit,
    onReview: () -> Unit,
    onAllowAccess: () -> Unit,
    modifier: Modifier = Modifier,
    source: CleanupSource = CleanupSource.LargeFiles,
    /** Which kind of file to list when [source] is [CleanupSource.Category]. */
    category: MediaType = MediaType.Image,
) {
    val isCategory = source == CleanupSource.Category
    val currentSource by viewModel.source.collectAsStateWithLifecycle()
    val currentCategory by viewModel.category.collectAsStateWithLifecycle()
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    // The view model is shared, so until it switches to this source it still holds the previous list.
    // Show loading instead of that stale list.
    val state =
        if (currentSource == source && (!isCategory || currentCategory == category)) loaded else FileListState.Loading
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val hasFilesAccess by viewModel.hasFilesAccess.collectAsStateWithLifecycle()
    val showHidden by viewModel.showHidden.collectAsStateWithLifecycle()
    val filesPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.load()
        }
    // Reload on every return, e.g. after granting access or after a deletion.
    LaunchedEffect(source, category) { viewModel.open(source, category) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.open(source, category) }
    val context = LocalContext.current
    // API 30+: the All files access screen in Settings; API 26-28: the storage permission dialog.
    val requestFilesAccess: () -> Unit = {
        if (JunkAccess.usesSettingsScreen()) JunkAccess.openSettings(context)
        else filesPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
    FileListContent(
        source = source,
        category = category,
        state = state,
        selection = selection,
        filter = filter,
        hasFilesAccess = hasFilesAccess,
        showHidden = showHidden,
        onBack = onBack,
        onRetry = { viewModel.open(source, category) },
        onAllowAccess = onAllowAccess,
        onRequestFilesAccess = requestFilesAccess,
        onFilter = viewModel::setFilter,
        onShowHidden = viewModel::setShowHidden,
        onToggle = viewModel::toggle,
        onSelectAll = viewModel::selectAll,
        onClear = viewModel::clear,
        onReview = {
            viewModel.beginReview()
            onReview()
        },
        modifier = modifier,
    )
}

@Composable
private fun FileListContent(
    source: CleanupSource,
    category: MediaType,
    state: FileListState,
    selection: Selection,
    filter: MediaType?,
    hasFilesAccess: Boolean,
    showHidden: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onAllowAccess: () -> Unit,
    onRequestFilesAccess: () -> Unit,
    onFilter: (MediaType?) -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onToggle: (MediaItem) -> Unit,
    onSelectAll: (List<MediaItem>) -> Unit,
    onClear: (List<MediaItem>) -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isShots = source == CleanupSource.Screenshots
    val tileColumns = rememberTileColumns()
    val isFolder = source == CleanupSource.FolderScan
    val isCategory = source == CleanupSource.Category
    // The files-access card matters for documents (they need All files access) but not for photos, videos or audio.
    val showFolders = !isShots && !(isCategory && category != MediaType.Other)
    var sort by rememberSaveable { mutableStateOf(CategorySort.Largest) }
    var hideFolderCard by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val titleRes = when {
        isShots -> R.string.shots_title
        isFolder -> R.string.folder_title
        isCategory -> category.categoryTitle()
        else -> R.string.large_title
    }
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // While files are ticked, the back arrow becomes an X that unticks them (same as the storage screens).
        val readyItems = (state as? FileListState.Ready)?.items.orEmpty()
        val selecting = selection.pick(readyItems).isNotEmpty()
        ScreenHeader(
            stringResource(titleRes),
            if (selecting) ({ onClear(readyItems) }) else onBack,
            Modifier.padding(horizontal = Dimens.Xs),
            selecting = selecting,
        ) {
            // Photos and videos come from MediaStore, so "Select more photos" applies to every list except folder files.
            if (!isFolder && !(isCategory && category == MediaType.Other)) SelectMorePhotosAction()
        }
        // Shown above the list. When there are files it scrolls with them, so the list stays reachable in landscape.
        val folderBlock: @Composable () -> Unit = {
            if (showFolders && state !is FileListState.Loading && JunkAccess.fullScanPossible()) {
                if (!hasFilesAccess) {
                    if (!hideFolderCard) {
                        PermissionCard(
                            title = stringResource(R.string.files_access_title),
                            reason = stringResource(R.string.files_access_body),
                            onAllow = { onRequestFilesAccess() },
                            onNotNow = { hideFolderCard = true },
                            modifier = Modifier.padding(
                                horizontal = Dimens.ScreenGutter,
                                vertical = Dimens.Sm
                            ),
                            allowText = stringResource(R.string.action_allow),
                        )
                    }
                } else if (isFolder) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = Dimens.ScreenGutter - Dimens.Md, bottom = Dimens.Sm),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .toggleable(
                                    value = showHidden,
                                    role = Role.Checkbox,
                                    onValueChange = onShowHidden,
                                )
                                .padding(
                                    start = Dimens.Lg,
                                    end = Dimens.Md,
                                    top = Dimens.Sm,
                                    bottom = Dimens.Sm
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                        ) {
                            Text(
                                stringResource(R.string.folder_show_hidden),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Checkbox(checked = showHidden, onCheckedChange = null)
                        }
                    }
                }
            }
        }
        val headerInList = state is FileListState.Ready && state.items.isNotEmpty()
        if (!headerInList) {
            folderBlock()
        }
        when (val s = state) {
            FileListState.Loading -> StateView(ViewState.Loading)
            FileListState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.large_error_title),
                    stringResource(R.string.large_error_body),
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
                if (s.items.isEmpty()) {
                    StateView(
                        ViewState.Empty(
                            stringResource(
                                when {
                                    isShots -> R.string.shots_empty_title
                                    isFolder -> R.string.folder_empty_title
                                    isCategory -> R.string.category_empty_title
                                    else -> R.string.large_empty_title
                                },
                            ),
                            stringResource(
                                when {
                                    isShots -> R.string.shots_empty_body
                                    isFolder -> R.string.folder_empty_body
                                    isCategory && category == MediaType.Other -> R.string.category_empty_body_documents
                                    isCategory -> R.string.category_empty_body
                                    else -> R.string.large_empty_body
                                },
                            ),
                        ),
                    )
                } else {
                    // Only kinds that have files in this list get a chip.
                    val types = MediaType.entries.filter { t -> s.items.any { it.category == t } }
                    val activeFilter = filter?.takeIf { it in types }
                    val filtered =
                        if (activeFilter == null) s.items else s.items.filter { it.category == activeFilter }
                    val visible = if (isCategory) filtered.sortedWith(sort.comparator) else filtered
                    val selectedItems = selection.pick(s.items)
                    val allVisibleSelected =
                        visible.isNotEmpty() && visible.all { selection.isSelected(it.key) }
                    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
                    val unknownDate = stringResource(R.string.unknown_date)

                    LazyColumn(Modifier.weight(1f)) {
                        item(key = "header") {
                            Column {
                                // At the very top of every list, away from checkboxes and Review.
                                BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter))
                                folderBlock()

                                ScreenSubtitle(
                                    modifier = Modifier.padding(bottom = Dimens.Sm),
                                    text = stringResource(
                                        when {
                                            isShots -> R.string.shots_subtitle
                                            isFolder -> R.string.folder_subtitle
                                            isCategory -> R.string.category_subtitle
                                            else -> R.string.large_subtitle
                                        },
                                    ),
                                )
                                if (isCategory) {
                                    TextTabs(
                                        labels = CategorySort.entries.map { stringResource(it.label) },
                                        selectedIndex = CategorySort.entries.indexOf(sort),
                                        onSelect = { sort = CategorySort.entries[it] },
                                    )
                                }
                                // Screenshots are all photos and a category screen is one kind by definition: no chips there.
                                if (!isShots && !isCategory) {
                                    TypeFilterChips(
                                        filter = activeFilter,
                                        types = types,
                                        onFilter = onFilter
                                    )
                                }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Dimens.ScreenGutter),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        formatSize(context, visible.totalBytes()),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    // The icon sits in a 48 dp button, the row checkboxes are 20 dp wide. Shift the button
                                    // right so the icon's centre lines up with the checkboxes below it.
                                    IconButton(modifier = Modifier.offset(x = 11.dp), onClick = {
                                        if (allVisibleSelected) onClear(visible) else onSelectAll(
                                            visible
                                        )
                                    }) {
                                        Icon(
                                            if (allVisibleSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                                            contentDescription = stringResource(
                                                if (allVisibleSelected) R.string.action_clear_selection else R.string.action_select_all,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        if (isShots) {
                            items(
                                visible.chunked(tileColumns),
                                key = { "r-${it.first().type}-${it.first().id}" }) { rowItems ->
                                TileRow(rowItems, columns = tileColumns) { item ->
                                    MediaTile(
                                        name = item.name,
                                        date = item.dateText(dateFormat, unknownDate),
                                        sizeText = formatSize(context, item.sizeBytes),
                                        selected = selection.isSelected(item.key),
                                        onSelectedChange = { onToggle(item) },
                                        thumbnail = { MediaThumbnail(item) },
                                    )
                                }
                            }
                        } else {
                            items(visible, key = { "${it.type}-${it.id}" }) { item ->
                                FileRow(
                                    name = item.name,
                                    folder = item.folder,
                                    date = item.dateText(dateFormat, unknownDate),
                                    sizeText = formatSize(context, item.sizeBytes),
                                    selected = selection.isSelected(item.key),
                                    onSelectedChange = { onToggle(item) },
                                    thumbnail = { MediaThumbnail(item) },
                                )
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

/** Order of the list on the Category detail screen. */
enum class CategorySort(@StringRes val label: Int, val comparator: Comparator<MediaItem>) {
    Largest(R.string.sort_largest, compareByDescending { it.sizeBytes }),
    Newest(R.string.sort_newest, compareByDescending { it.dateModifiedSec }),
    Oldest(R.string.sort_oldest, compareBy { it.dateModifiedSec }),
}

/** "All" plus one chip per kind in [types]. [filter] null means all. */
@Composable
internal fun TypeFilterChips(
    filter: MediaType?,
    types: List<MediaType>,
    onFilter: (MediaType?) -> Unit
) {
    val all = listOf<MediaType?>(null) + types
    TextTabs(
        labels = all.map { stringResource(it?.filterLabel() ?: R.string.filter_all) },
        selectedIndex = all.indexOf(filter).coerceAtLeast(0),
        onSelect = { onFilter(all[it]) },
    )
}

internal fun MediaType.categoryTitle(): Int = when (this) {
    MediaType.Video -> R.string.category_videos
    MediaType.Image -> R.string.category_photos
    MediaType.Audio -> R.string.category_audio
    MediaType.Other -> R.string.category_documents
}

internal fun MediaType.filterLabel(): Int = when (this) {
    MediaType.Video -> R.string.filter_videos
    MediaType.Image -> R.string.filter_photos
    MediaType.Audio -> R.string.filter_audio
    MediaType.Other -> R.string.filter_documents
}

internal fun MediaItem.dateText(format: DateFormat, unknown: String): String =
    if (dateModifiedSec > 0L) format.format(Date(dateModifiedSec * 1000L)) else unknown

private val previewFiles = listOf(
    MediaItem(1, "VID_0007.mp4", "DCIM/Camera", 1_699_000_000L, 820_000_000L, MediaType.Video),
    MediaItem(2, "Holiday.mov", "Movies", 1_698_000_000L, 460_000_000L, MediaType.Video),
    MediaItem(3, "backup.zip", "Download", 1_697_000_000L, 210_000_000L, MediaType.Other),
    MediaItem(4, "IMG_2041.jpg", "DCIM/Camera", 1_696_000_000L, 120_000_000L, MediaType.Image),
)

@Composable
private fun FileListPreviewContent(
    state: FileListState,
    source: CleanupSource = CleanupSource.LargeFiles,
    category: MediaType = MediaType.Image,
    selected: Set<MediaItem> = emptySet(),
) {
    FileListContent(
        source = source,
        category = category,
        state = state,
        selection = Selection(selected.map { it.key }.toSet()),
        filter = null,
        hasFilesAccess = true,
        showHidden = false,
        onBack = {},
        onRetry = {},
        onAllowAccess = {},
        onRequestFilesAccess = {},
        onFilter = {},
        onShowHidden = {},
        onToggle = {},
        onSelectAll = {},
        onClear = {},
        onReview = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun FileListScreenPreview() {
    SpaceSaverTheme {
        FileListPreviewContent(FileListState.Ready(previewFiles), selected = setOf(previewFiles[0]))
    }
}

@Preview(showBackground = true)
@Composable
private fun FileListScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) {
        FileListPreviewContent(FileListState.Ready(previewFiles), selected = setOf(previewFiles[0]))
    }
}

@Preview(showBackground = true)
@Composable
private fun FileListCategoryPreview() {
    SpaceSaverTheme {
        FileListPreviewContent(FileListState.Ready(previewFiles), CleanupSource.Category, MediaType.Video)
    }
}

@Preview(showBackground = true)
@Composable
private fun FileListLoadingPreview() {
    SpaceSaverTheme { FileListPreviewContent(FileListState.Loading) }
}

@Preview(showBackground = true)
@Composable
private fun FileListEmptyPreview() {
    SpaceSaverTheme { FileListPreviewContent(FileListState.Ready(emptyList())) }
}

@Preview(showBackground = true)
@Composable
private fun FileListErrorPreview() {
    SpaceSaverTheme { FileListPreviewContent(FileListState.Error) }
}
