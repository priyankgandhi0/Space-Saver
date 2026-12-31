package com.app.spacesaver.ui.history

import com.app.spacesaver.ads.BannerAd

import android.app.Application
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.data.history.CleanupRecord
import com.app.spacesaver.data.history.HistoryRepository
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.HeroNumber
import com.app.spacesaver.ui.components.IconChip
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = HistoryRepository(app)

    /** Null until the first read, so the screen never flashes the empty message. */
    val records: StateFlow<List<CleanupRecord>?> =
        repo.records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun clear() {
        viewModelScope.launch { repo.clear() }
    }
}

@Composable
fun HistoryScreen(onBack: () -> Unit, viewModel: HistoryViewModel = viewModel()) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    HistoryContent(
        list = records,
        onBack = onBack,
        onClearClick = { confirmClear = true },
        banner = { BannerAd(Modifier.padding(top = Dimens.Sm)) },
    )

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_message)) },
            confirmButton = {
                TextButton(onClick = { viewModel.clear(); confirmClear = false }) {
                    Text(stringResource(R.string.history_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** Stateless body of the screen. [list] is null until the first read. The banner is a slot so previews skip the ad. */
@Composable
private fun HistoryContent(
    list: List<CleanupRecord>?,
    onBack: () -> Unit,
    onClearClick: () -> Unit,
    banner: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.history_title),
            onBack = onBack,
            modifier = Modifier.padding(horizontal = Dimens.Xs),
            actions = {
                if (!list.isNullOrEmpty()) {
                    IconButton(onClick = onClearClick) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.history_clear))
                    }
                }
            },
        )
        when {
            list == null -> Unit
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(Dimens.ScreenGutter), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.Sm)) {
                    Text(stringResource(R.string.history_empty_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.history_empty_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> {
                val context = LocalContext.current
                LazyColumn(
                    contentPadding = PaddingValues(start = Dimens.ScreenGutter, end = Dimens.ScreenGutter, bottom = Dimens.Xl),
                ) {
                    item {
                        // Only trashed bytes can still be restored, but both were removed from the normal listing.
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
                            Kicker(stringResource(R.string.history_total_caption), Modifier.padding(top = Dimens.Xs))
                            HeroNumber(formatSize(context, list.sumOf { it.bytes }), numberStyle = MaterialTheme.typography.displayMedium)
                        }
                    }
                    item(key = "ad") { banner() }
                    item { Spacer(Modifier.height(Dimens.Sm)) }
                    items(list, key = { it.id }) { RecordRow(it) }
                }
            }
        }
    }
}

@Composable
private fun RecordRow(record: CleanupRecord) {
    val context = LocalContext.current
    val size = formatSize(context, record.bytes)
    val files = pluralStringResource(R.plurals.files_count, record.fileCount, record.fileCount)
    val outcome = if (record.usedTrash) {
        stringResource(R.string.history_row_trash, files, size)
    } else {
        stringResource(R.string.history_row_deleted, files, size)
    }
    val whenText = DateUtils.formatDateTime(
        context, record.timestampMillis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().padding(vertical = Dimens.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            IconChip(sourceIcon(record.source))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(sourceLabel(record.source), style = MaterialTheme.typography.titleMedium)
                Text(outcome, style = MaterialTheme.typography.bodyMedium)
                Text(whenText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun sourceIcon(source: String): Painter = painterResource(when (source) {
    "Duplicates" -> R.drawable.ic_duplicate_media
    "Screenshots" -> R.drawable.ic_screenshot
    "FolderScan" -> R.drawable.ic_scan_a_folder
    "Junk" -> R.drawable.ic_junk_cleaner
    "Cache" -> R.drawable.ic_clean
    else -> R.drawable.ic_large_files
})

private val sampleRecords = listOf(
    CleanupRecord(1, 1_767_000_000_000, "LargeFiles", 4, 1_250_000_000L, true),
    CleanupRecord(2, 1_766_900_000_000, "Duplicates", 18, 320_000_000L, false),
    CleanupRecord(3, 1_766_800_000_000, "Screenshots", 42, 96_000_000L, true),
    CleanupRecord(4, 1_766_700_000_000, "Junk", 120, 540_000_000L, false),
    CleanupRecord(5, 1_766_600_000_000, "FolderScan", 7, 75_000_000L, true),
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun HistoryScreenPreview() {
    SpaceSaverTheme { HistoryContent(sampleRecords, onBack = {}, onClearClick = {}, banner = {}) }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun HistoryScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { HistoryContent(sampleRecords, onBack = {}, onClearClick = {}, banner = {}) }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun HistoryScreenEmptyPreview() {
    SpaceSaverTheme { HistoryContent(emptyList(), onBack = {}, onClearClick = {}, banner = {}) }
}

@Composable
private fun sourceLabel(source: String): String = stringResource(
    when (source) {
        "LargeFiles" -> R.string.history_source_large
        "Duplicates" -> R.string.history_source_duplicates
        "Screenshots" -> R.string.history_source_screenshots
        "FolderScan" -> R.string.history_source_folder
        "Junk" -> R.string.history_source_junk
        "Cache" -> R.string.history_source_cache
        else -> R.string.history_source_category
    },
)
