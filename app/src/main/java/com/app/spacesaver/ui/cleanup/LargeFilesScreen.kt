package com.app.spacesaver.ui.cleanup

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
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
fun LargeFilesScreen(
    viewModel: CleanupViewModel,
    onBack: () -> Unit,
    onReview: () -> Unit,
    onAllowAccess: () -> Unit,
    modifier: Modifier = Modifier,
    source: CleanupSource = CleanupSource.LargeFiles,
) {
    val isShots = source == CleanupSource.Screenshots
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    var hideFolderCard by rememberSaveable { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) viewModel.addFolder(tree)
    }
    // Reload on every return, e.g. after granting access or after a deletion.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.open(source) }
    val context = LocalContext.current

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(stringResource(if (isShots) R.string.shots_title else R.string.large_title), onBack)
        if (!isShots && state !is LargeFilesState.Loading) {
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
                if (folders.isNotEmpty()) {
                    Row(
                        Modifier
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
                TextButton(
                    onClick = { folderPicker.launch(null) },
                    modifier = Modifier.padding(horizontal = Dimens.Sm),
                ) {
                    Text(stringResource(if (folders.isEmpty()) R.string.folders_choose else R.string.folders_add_more))
                }
            }
        }
        when (val s = state) {
            LargeFilesState.Loading -> StateView(ViewState.Loading)
            LargeFilesState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.large_error_title),
                    stringResource(R.string.large_error_body),
                    onRetry = { viewModel.open(source) },
                ),
            )
            LargeFilesState.NoAccess -> StateView(
                ViewState.PermissionDenied(
                    stringResource(R.string.large_no_access_title),
                    stringResource(R.string.large_no_access_body),
                    stringResource(R.string.action_allow),
                    onAllowAccess,
                ),
            )
            is LargeFilesState.Ready -> {
                if (s.items.isEmpty()) {
                    StateView(
                        ViewState.Empty(
                            stringResource(if (isShots) R.string.shots_empty_title else R.string.large_empty_title),
                            stringResource(if (isShots) R.string.shots_empty_body else R.string.large_empty_body),
                        ),
                    )
                } else {
                    val visible = if (filter == null) s.items else s.items.filter { it.type == filter }
                    val selectedItems = selection.pick(s.items)
                    val allVisibleSelected = visible.isNotEmpty() && visible.all { selection.isSelected(it.key) }
                    val types = s.items.map { it.type }.distinct()
                    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
                    val unknownDate = stringResource(R.string.unknown_date)

                    Text(
                        stringResource(if (isShots) R.string.shots_subtitle else R.string.large_subtitle),
                        Modifier.padding(horizontal = Dimens.ScreenGutter),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (types.size > 1) {
                        Row(
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                        ) {
                            FilterChip(filter == null, { viewModel.setFilter(null) }, { Text(stringResource(R.string.filter_all)) })
                            types.forEach { type ->
                                FilterChip(
                                    filter == type, { viewModel.setFilter(type) },
                                    { Text(stringResource(type.filterLabel())) },
                                )
                            }
                        }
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
                        TextButton(onClick = {
                            if (allVisibleSelected) viewModel.clear(visible) else viewModel.selectAll(visible)
                        }) {
                            Text(
                                stringResource(
                                    if (allVisibleSelected) R.string.action_clear_selection else R.string.action_select_all,
                                ),
                            )
                        }
                    }
                    LazyColumn(Modifier.weight(1f)) {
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

internal fun MediaType.filterLabel(): Int = when (this) {
    MediaType.Video -> R.string.filter_videos
    MediaType.Image -> R.string.filter_photos
    MediaType.Audio -> R.string.filter_audio
    MediaType.Other -> R.string.filter_documents
}

internal fun MediaItem.dateText(format: DateFormat, unknown: String): String =
    if (dateModifiedSec > 0L) format.format(Date(dateModifiedSec * 1000L)) else unknown
