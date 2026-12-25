package com.app.spacesaver.ui.cleanup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.app.spacesaver.data.model.DuplicateGroup
import com.app.spacesaver.data.model.canSelect
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.ui.components.FileRow
import com.app.spacesaver.ui.components.MediaThumbnail
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SelectionBar
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.Dimens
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
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.open(CleanupSource.Duplicates) }
    val context = LocalContext.current
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
    val unknownDate = stringResource(R.string.unknown_date)

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(stringResource(R.string.dup_title), onBack)
        when (val s = state) {
            LargeFilesState.Loading -> Scanning(progress)
            LargeFilesState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.large_error_title),
                    stringResource(R.string.dup_error_body),
                    onRetry = { viewModel.open(CleanupSource.Duplicates) },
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
                if (groups.isEmpty()) {
                    // A rescan after returning from Review can still be running; keep showing its progress.
                    if (progress != null) Scanning(progress)
                    else StateView(ViewState.Empty(stringResource(R.string.dup_empty_title), stringResource(R.string.dup_empty_body)))
                } else {
                    val selectedItems = selection.pick(s.items)
                    val extrasCount = groups.sumOf { it.extras.size }
                    val allExtrasTicked = groups.all { g -> g.extras.all { selection.isSelected(it.key) } }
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
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenGutter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { if (allExtrasTicked) viewModel.clearDuplicates() else viewModel.selectExtras() }) {
                            Text(stringResource(if (allExtrasTicked) R.string.action_clear_selection else R.string.dup_select_extras))
                        }
                    }
                    LazyColumn(Modifier.weight(1f)) {
                        groups.forEachIndexed { index, group ->
                            item(key = "h-$index-${group.keeper.type}-${group.keeper.id}") { GroupHeader(index + 1, group) }
                            items(group.items, key = { "${it.type}-${it.id}" }) { item ->
                                val ticked = selection.isSelected(item.key)
                                // The last copy left unticked cannot be ticked.
                                val locked = !ticked && !selection.canSelect(group, item.key)
                                val dateText = if (locked) {
                                    stringResource(R.string.dup_kept)
                                } else {
                                    item.dateText(dateFormat, unknownDate)
                                }
                                FileRow(
                                    name = item.name,
                                    folder = item.folder,
                                    date = dateText,
                                    sizeText = formatSize(context, item.sizeBytes),
                                    selected = ticked,
                                    onSelectedChange = { viewModel.toggle(item) },
                                    thumbnail = { MediaThumbnail(item) },
                                    enabled = !locked,
                                )
                            }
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

@Composable
private fun GroupHeader(number: Int, group: DuplicateGroup) {
    val context = LocalContext.current
    Text(
        stringResource(
            R.string.dup_group_header,
            number,
            pluralStringResource(R.plurals.dup_copies, group.items.size, group.items.size),
            formatSize(context, group.keeper.sizeBytes),
        ),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
    )
}

@Composable
private fun Scanning(progress: Pair<Int, Int>?) {
    // Same loading look as everywhere else in the app (StateView), with the progress filled in.
    val done = progress?.first ?: 0
    val total = progress?.second ?: 0
    val body = stringResource(R.string.dup_scanning_body)
    StateView(
        ViewState.Progress(
            title = stringResource(R.string.dup_scanning_title),
            detail = if (total > 0) stringResource(R.string.dup_scanning_progress, done, total) + "\n" + body else body,
            progress = if (total > 0) done.toFloat() / total else null,
        ),
    )
}
