package com.app.spacesaver.ui.cleanup

import com.app.spacesaver.ads.BannerAd

import com.app.spacesaver.ui.components.formatSize
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.ui.components.FileRow
import com.app.spacesaver.ui.components.MediaThumbnail
import com.app.spacesaver.ui.components.SelectMorePhotosAction
import com.app.spacesaver.ui.components.PermissionCard
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SelectionBar
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.theme.Dimens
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
    val isShots = source == CleanupSource.Screenshots
    val isFolder = source == CleanupSource.FolderScan
    val isCategory = source == CleanupSource.Category
    // Folders matter for documents (they come from picked folders) but not for photos, videos or audio.
    val showFolders = !isShots && !(isCategory && category != MediaType.Other)
    val currentSource by viewModel.source.collectAsStateWithLifecycle()
    val currentCategory by viewModel.category.collectAsStateWithLifecycle()
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    var sort by rememberSaveable { mutableStateOf(CategorySort.Largest) }
    // The view model is shared, so until it switches to this source it still holds the previous list.
    // Show loading instead of that stale list.
    val state = if (currentSource == source && (!isCategory || currentCategory == category)) loaded else FileListState.Loading
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val showHidden by viewModel.showHidden.collectAsStateWithLifecycle()
    var hideFolderCard by rememberSaveable { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) viewModel.addFolder(tree)
    }
    // Reload on every return, e.g. after granting access or after a deletion.
    LaunchedEffect(source, category) { viewModel.open(source, category) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.open(source, category) }
    val context = LocalContext.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            stringResource(
                when {
                    isShots -> R.string.shots_title
                    isFolder -> R.string.folder_title
                    isCategory -> category.categoryTitle()
                    else -> R.string.large_title
                },
            ),
            onBack,
        ) {
            // Photos and videos come from MediaStore, so "Select more photos" applies to every list except folder files.
            if (!isFolder && !(isCategory && category == MediaType.Other)) SelectMorePhotosAction()
        }
        // Shown above the list. When there are files it scrolls with them, so the list stays reachable in landscape.
        val folderBlock: @Composable () -> Unit = {
        if (showFolders && state !is FileListState.Loading) {
            if (folders.isEmpty() && !hideFolderCard) {
                PermissionCard(
                    title = stringResource(R.string.folders_title),
                    reason = stringResource(R.string.folders_body),
                    onAllow = { folderPicker.launch(null) },
                    onNotNow = { hideFolderCard = true },
                    modifier = Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
                    allowText = stringResource(R.string.folders_choose),
                )
            } else {
                // Picked folders, each removable. Removing only stops scanning; files are never touched.
                val chips: @Composable (Modifier) -> Unit = { chipModifier ->
                    Row(
                        chipModifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Xs),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                    ) {
                        folders.forEach { folder ->
                            val removeLabel = stringResource(R.string.folders_remove, folder.name)
                            InputChip(
                                selected = false,
                                onClick = { viewModel.removeFolder(folder) },
                                label = { Text(folder.name) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = removeLabel,
                                        modifier = Modifier.size(InputChipDefaults.IconSize),
                                    )
                                },
                            )
                        }
                    }
                }
                val addButton: @Composable () -> Unit = {
                    TextButton(
                        onClick = { folderPicker.launch(null) },
                        modifier = Modifier.padding(horizontal = Dimens.Sm),
                    ) {
                        Text(stringResource(if (folders.isEmpty()) R.string.folders_choose else R.string.folders_add_more))
                    }
                }
                val hiddenToggle: @Composable () -> Unit = {
                    if (isFolder && folders.isNotEmpty()) {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .toggleable(
                                    value = showHidden,
                                    role = Role.Checkbox,
                                    onValueChange = { viewModel.setShowHidden(it) },
                                )
                                .padding(start = Dimens.Lg, end = Dimens.Md, top = Dimens.Sm, bottom = Dimens.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                        ) {
                            Text(
                                stringResource(R.string.folder_show_hidden),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Checkbox(checked = showHidden, onCheckedChange = null)
                        }
                    }
                }
                // The toggle pill has its own 12 dp end padding, so the checkbox itself ends at the
                // screen gutter, in line with the row checkboxes below.
                val endInset = Dimens.ScreenGutter - Dimens.Md
                if (landscape && folders.isNotEmpty()) {
                    // Landscape has little height: chips, "Add another folder" and the toggle share one line.
                    Row(
                        Modifier.fillMaxWidth().padding(end = endInset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        chips(Modifier.weight(1f))
                        addButton()
                        hiddenToggle()
                    }
                } else {
                    if (folders.isNotEmpty()) chips(Modifier)
                    Row(
                        Modifier.fillMaxWidth().padding(end = endInset, bottom = Dimens.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        addButton()
                        hiddenToggle()
                    }
                }
            }
        }
        }
        val headerInList = state is FileListState.Ready && state.items.isNotEmpty()
        if (!headerInList) folderBlock()
        when (val s = state) {
            FileListState.Loading -> StateView(ViewState.Loading)
            FileListState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.large_error_title),
                    stringResource(R.string.large_error_body),
                    onRetry = { viewModel.open(source, category) },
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
                    val filtered = if (activeFilter == null) s.items else s.items.filter { it.category == activeFilter }
                    val visible = if (isCategory) filtered.sortedWith(sort.comparator) else filtered
                    val selectedItems = selection.pick(s.items)
                    val allVisibleSelected = visible.isNotEmpty() && visible.all { selection.isSelected(it.key) }
                    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
                    val unknownDate = stringResource(R.string.unknown_date)

                    LazyColumn(Modifier.weight(1f)) {
                        item(key = "header") {
                            Column {
                                // Category detail only, at the very top, away from checkboxes and Review.
                                if (isCategory) BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter))
                                folderBlock()

                    Text(
                        stringResource(
                            when {
                                isShots -> R.string.shots_subtitle
                                isFolder -> R.string.folder_subtitle
                                isCategory -> R.string.category_subtitle
                                else -> R.string.large_subtitle
                            },
                        ),
                        Modifier.padding(horizontal = Dimens.ScreenGutter),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isCategory) {
                        Row(
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                        ) {
                            CategorySort.entries.forEach { option ->
                                FilterChip(sort == option, { sort = option }, { Text(stringResource(option.label)) })
                            }
                        }
                    }
                    // Screenshots are all photos and a category screen is one kind by definition: no chips there.
                    if (!isShots && !isCategory) {
                        TypeFilterChips(filter = activeFilter, types = types, onFilter = viewModel::setFilter)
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
                            if (allVisibleSelected) viewModel.clear(visible) else viewModel.selectAll(visible)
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
                        items(visible, key = { "${it.type}-${it.id}" }) { item ->
                            FileRow(
                                name = item.name,
                                folder = item.folder,
                                date = item.dateText(dateFormat, unknownDate),
                                sizeText = formatSize(context, item.sizeBytes),
                                selected = selection.isSelected(item.key),
                                onSelectedChange = { viewModel.toggle(item) },
                                thumbnail = { MediaThumbnail(item) },
                            )
                        }
                    }
                    SelectionBar(
                        count = selectedItems.size,
                        sizeText = formatSize(context, selectedItems.totalBytes()),
                        actionText = stringResource(R.string.action_review),
                        onAction = {
                            viewModel.beginReview()
                            onReview()
                        },
                    )
                }
            }
        }
    }
}

/** Order of the list on the Category detail screen. */
enum class CategorySort(@androidx.annotation.StringRes val label: Int, val comparator: Comparator<MediaItem>) {
    Largest(R.string.sort_largest, compareByDescending { it.sizeBytes }),
    Newest(R.string.sort_newest, compareByDescending { it.dateModifiedSec }),
    Oldest(R.string.sort_oldest, compareBy { it.dateModifiedSec }),
}

/** "All" plus one chip per kind in [types]. [filter] null means all. */
@Composable
internal fun TypeFilterChips(filter: MediaType?, types: List<MediaType>, onFilter: (MediaType?) -> Unit) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
    ) {
        FilterChip(filter == null, { onFilter(null) }, { Text(stringResource(R.string.filter_all)) })
        types.forEach { type ->
            FilterChip(filter == type, { onFilter(type) }, { Text(stringResource(type.filterLabel())) })
        }
    }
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
