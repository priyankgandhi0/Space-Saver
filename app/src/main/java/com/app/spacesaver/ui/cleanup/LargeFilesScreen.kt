package com.app.spacesaver.ui.cleanup

import android.text.format.Formatter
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    // Reload on every return, e.g. after granting access or after a deletion.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    val context = LocalContext.current

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(stringResource(R.string.large_title), onBack)
        when (val s = state) {
            LargeFilesState.Loading -> StateView(ViewState.Loading)
            LargeFilesState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.large_error_title),
                    stringResource(R.string.large_error_body),
                    onRetry = viewModel::load,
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
                            stringResource(R.string.large_empty_title),
                            stringResource(R.string.large_empty_body),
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
                        stringResource(R.string.large_subtitle),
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
                            Formatter.formatShortFileSize(context, visible.totalBytes()),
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
                                sizeText = Formatter.formatShortFileSize(context, item.sizeBytes),
                                selected = selection.isSelected(item.key),
                                onSelectedChange = { viewModel.toggle(item) },
                                thumbnail = { MediaThumbnail(item) },
                            )
                        }
                    }
                    SelectionBar(
                        count = selectedItems.size,
                        sizeText = Formatter.formatShortFileSize(context, selectedItems.totalBytes()),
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
}

internal fun MediaItem.dateText(format: DateFormat, unknown: String): String =
    if (dateModifiedSec > 0L) format.format(Date(dateModifiedSec * 1000L)) else unknown
