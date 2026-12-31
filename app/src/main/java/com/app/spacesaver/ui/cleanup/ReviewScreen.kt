package com.app.spacesaver.ui.cleanup

import android.app.Activity
import com.app.spacesaver.ui.components.formatSize
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.Selection
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.ui.components.DangerButton
import com.app.spacesaver.ui.components.FileRow
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.MediaThumbnail
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import java.text.DateFormat

/**
 * Last look before anything is removed: the exact list, the count and the total size.
 * The user can untick files here. Android 11+ then shows its own confirmation.
 */
@Composable
fun ReviewScreen(
    viewModel: CleanupViewModel,
    onBack: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val cancelled by viewModel.cancelled.collectAsStateWithLifecycle()
    var askConfirm by rememberSaveable { mutableStateOf(false) }

    val items = (state as? FileListState.Ready)?.items.orEmpty()
    val selected = selection.pick(items)
    val count = selected.size

    LaunchedEffect(viewModel) { viewModel.finishedEvents.collect { onFinished() } }
    // Everything was unticked here: there is nothing left to review.
    LaunchedEffect(count, busy) { if (count == 0 && !busy && viewModel.result.value == null) onBack() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onSystemConfirmation(it.resultCode == Activity.RESULT_OK)
    }

    ReviewContent(
        selected = selected,
        selection = selection,
        busy = busy,
        cancelled = cancelled,
        usesTrash = viewModel.usesTrash,
        askConfirm = askConfirm,
        onBack = onBack,
        onToggle = viewModel::toggle,
        onDelete = {
            if (viewModel.needsOwnConfirmation) {
                askConfirm = true
            } else {
                viewModel.trashRequest()?.let { launcher.launch(IntentSenderRequest.Builder(it).build()) }
            }
        },
        onDismissConfirm = { askConfirm = false },
        onConfirmDelete = {
            askConfirm = false
            // Media goes to Trash through Android's own dialog; documents are deleted after it is approved.
            val request = viewModel.trashRequest()
            if (request != null) {
                launcher.launch(IntentSenderRequest.Builder(request).build())
            } else {
                viewModel.deleteLegacy()
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun ReviewContent(
    selected: List<MediaItem>,
    selection: Selection,
    busy: Boolean,
    cancelled: Boolean,
    usesTrash: Boolean,
    askConfirm: Boolean,
    onBack: () -> Unit,
    onToggle: (MediaItem) -> Unit,
    onDelete: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val count = selected.size
    val bytes = selected.totalBytes()
    val sizeText = formatSize(context, bytes)
    val countText = pluralStringResource(R.plurals.files_count, count, count)
    val docs = selected.filter { it.type == MediaType.Other }
    // Only plain trash when nothing selected is a document: documents can never go to Trash.
    val trashOnly = usesTrash && docs.isEmpty()
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val unknownDate = stringResource(R.string.unknown_date)

    val noteText = stringResource(
        when {
            trashOnly -> R.string.review_note_trash
            usesTrash -> R.string.review_note_mixed
            else -> R.string.review_note_delete
        },
    )
    val actionText = if (trashOnly) {
        pluralStringResource(R.plurals.review_action_trash, count, count)
    } else {
        pluralStringResource(R.plurals.review_action_delete, count, count)
    }
    val status: @Composable () -> Unit = {
        if (cancelled) {
            Text(
                stringResource(R.string.review_cancelled),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (busy) {
            Text(stringResource(R.string.review_working), style = MaterialTheme.typography.bodyLarge)
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Wider than tall: too short for the summary and two stacked buttons around a list.
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(stringResource(R.string.review_title), onBack, Modifier.padding(horizontal = Dimens.Xs))
            if (landscape) {
                // Summary and note share one line; Cancel and the main action share one bar under the list.
                Row(
                    Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
                ) {
                    Kicker(stringResource(R.string.review_summary, countText, sizeText))
                    Text(
                        noteText,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            } else {
                Column(
                    Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Xs),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
                ) {
                    Kicker(stringResource(R.string.review_summary, countText, sizeText))
                    Text(
                        noteText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LazyColumn(Modifier.weight(1f).padding(vertical = Dimens.Sm)) {
                items(selected, key = { "${it.type}-${it.id}" }) { item ->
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
            Hairline(Modifier.padding(horizontal = Dimens.ScreenGutter))
            Column(
                Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = if (landscape) Dimens.Sm else Dimens.Md),
                verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
            ) {
                status()
                if (landscape) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Md), verticalAlignment = Alignment.CenterVertically) {
                        SecondaryButton(stringResource(R.string.action_cancel), onBack, Modifier.weight(1f), enabled = !busy)
                        DangerButton(actionText, onDelete, Modifier.weight(1f), enabled = count > 0 && !busy)
                    }
                } else {
                    DangerButton(actionText, onDelete, enabled = count > 0 && !busy)
                    SecondaryButton(stringResource(R.string.action_cancel), onBack, enabled = !busy)
                }
            }
        }
    }

    if (askConfirm) {
        // Android has no confirmation of its own for documents (deleted for good) or on Android 10 and older,
        // so we ask with the exact count and size of what cannot be restored.
        val docsCountText = pluralStringResource(R.plurals.files_count, docs.size, docs.size)
        val docsSizeText = formatSize(context, docs.totalBytes())
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            title = { Text(stringResource(R.string.review_confirm_delete_title)) },
            text = {
                Text(
                    if (docs.isNotEmpty() && usesTrash) {
                        stringResource(R.string.review_confirm_docs_body, docsCountText, docsSizeText)
                    } else {
                        stringResource(R.string.review_confirm_delete_body, countText, sizeText)
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) { Text(stringResource(R.string.review_action_delete_short)) }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private fun previewItems(): List<MediaItem> = listOf(
    MediaItem(1, "IMG_2041.jpg", "DCIM/Camera", 1_700_000_000L, 4_200_000L, MediaType.Image),
    MediaItem(2, "VID_0007.mp4", "DCIM/Camera", 1_699_000_000L, 320_000_000L, MediaType.Video),
    MediaItem(3, "Screenshot_1.png", "Pictures/Screenshots", 1_698_000_000L, 1_100_000L, MediaType.Image),
)

@Composable
private fun ReviewPreviewContent(selected: List<MediaItem> = previewItems(), busy: Boolean = false) {
    ReviewContent(
        selected = selected,
        selection = Selection(selected.map { it.key }.toSet()),
        busy = busy,
        cancelled = false,
        usesTrash = true,
        askConfirm = false,
        onBack = {},
        onToggle = {},
        onDelete = {},
        onDismissConfirm = {},
        onConfirmDelete = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun ReviewScreenPreview() {
    SpaceSaverTheme { ReviewPreviewContent() }
}

@Preview(showBackground = true)
@Composable
private fun ReviewScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { ReviewPreviewContent() }
}

@Preview(showBackground = true)
@Composable
private fun ReviewScreenWorkingPreview() {
    SpaceSaverTheme { ReviewPreviewContent(busy = true) }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 360)
@Composable
private fun ReviewScreenLandscapePreview() {
    SpaceSaverTheme(darkTheme = true) { ReviewPreviewContent() }
}
