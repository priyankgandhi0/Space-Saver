package com.app.spacesaver.ui.storage

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary

import androidx.activity.compose.BackHandler
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.app.spacesaver.ui.components.IconChip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.app.spacesaver.data.StorageLocation
import com.app.spacesaver.data.StorageRoot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.ads.BannerAd
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.data.model.MediaTotals
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.ActionRow
import com.app.spacesaver.ui.components.CategoryBar
import com.app.spacesaver.ui.components.CategorySegment
import com.app.spacesaver.ui.components.HeroNumber
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** The Storage page, opened from Home's Browse chip. [onNavigate] receives a route; the nav host decides how to open it. */
@Composable
fun StorageScreen(
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StorageViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<StorageDialog?>(null) }
    // Back first clears the ticks, then leaves the page.
    BackHandler(enabled = selected.isNotEmpty()) { viewModel.clearSelection() }
    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        snackbar.showSnackbar(messageText(context, m))
        viewModel.messageShown()
    }
    val recent = (state as? StorageUiState.Ready)?.data?.recent.orEmpty()
    val selectedEntries = recent.filter { it.path in selected }
    val actions = BrowserActions(
        onRowClick = { entry ->
            when {
                selected.isNotEmpty() -> viewModel.toggleSelect(entry.path)
                !entry.isDirectory && !FileActions.open(context, entry) -> viewModel.showNoApp()
            }
        },
        onRowLongClick = { entry ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.toggleSelect(entry.path)
        },
        onRename = { dialog = StorageDialog.Rename },
        onInfo = { dialog = StorageDialog.Info },
        onDelete = { dialog = StorageDialog.Delete },
        onShare = { if (!FileActions.share(context, selectedEntries)) viewModel.showNoApp() },
    )
    // Re-measure when returning from permission or settings screens.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    when (val s = state) {
        StorageUiState.Loading -> StateView(ViewState.Loading, modifier)
        StorageUiState.Error -> StateView(
            ViewState.Error(
                stringResource(R.string.home_error_title),
                stringResource(R.string.home_error_body),
                onRetry = viewModel::refresh,
            ),
            modifier,
        )

        is StorageUiState.Ready -> StorageContent(
            data = s.data,
            // The ViewModel outlives the screen on the back stack, so unselect before leaving or the tick is still there on return.
            onNavigate = { route ->
                viewModel.clearSelection()
                onNavigate(route)
            },
            onBack = { if (selected.isNotEmpty()) viewModel.clearSelection() else onBack() },
            modifier = modifier,
            selected = selected,
            busy = busy,
            actions = actions,
            snackbar = snackbar,
        )
    }

    when (dialog) {
        StorageDialog.Delete -> DeleteDialog(
            count = selected.size,
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                viewModel.deleteSelected()
            },
        )

        StorageDialog.Rename -> NameDialog(
            title = stringResource(R.string.fm_rename),
            confirm = stringResource(R.string.fm_rename),
            initial = selectedEntries.singleOrNull()?.name.orEmpty(),
            onDismiss = { dialog = null },
            onSubmit = viewModel::renameSelected,
        )

        StorageDialog.Info -> selectedEntries.singleOrNull()?.let { InfoDialog(it) { dialog = null } }

        null -> Unit
    }
}

private enum class StorageDialog { Delete, Rename, Info }

/** Header and the one banner stay at the top; the rest scrolls. */
@Composable
fun StorageContent(
    data: StorageData,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Ticked Recent files; non-empty shows the selection bar. */
    selected: Set<String> = emptySet(),
    busy: Boolean = false,
    actions: BrowserActions = BrowserActions(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val context = LocalContext.current
    val selecting = selected.isNotEmpty()
    fun size(bytes: Long): String = formatSize(context, bytes)
    val extra = AppTheme.extra
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier
            .widthIn(max = if (landscape) 960.dp else Dimens.ContentMaxWidth)
            .weight(1f)) {
            ScreenHeader(
                if (selecting) stringResource(R.string.selected_count, selected.size) else stringResource(R.string.storage_title),
                onBack,
                Modifier.padding(horizontal = Dimens.Xs),
                selecting = selecting,
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                BannerAd()
                Spacer(Modifier.height(Dimens.Xs))
                val primaryPath = data.locations.firstOrNull()?.root?.path
                // Summary, search and locations; portrait stacks it above the categories, landscape puts it beside them.
                val summaryPane: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
                    Kicker(stringResource(R.string.home_storage_used))
                    HeroNumber(size(data.summary.usedBytes))
                    Text(
                        stringResource(
                            R.string.home_card_total_free,
                            size(data.summary.totalBytes),
                            size(data.summary.freeBytes),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val segments = buildList {
                    data.media?.let { m ->
                        add(CategorySegment(stringResource(R.string.category_videos), size(m.videosBytes), m.videosBytes, extra.chartVideos))
                        add(CategorySegment(stringResource(R.string.category_photos), size(m.photosBytes), m.photosBytes, extra.chartPhotos))
                        add(CategorySegment(stringResource(R.string.category_audio), size(m.audioBytes), m.audioBytes, extra.chartAudio))
                    }
                    data.documentsBytes?.let {
                        add(CategorySegment(stringResource(R.string.category_documents), size(it), it, extra.chartDocuments))
                    }
                    // Apps are not measured here, so "Other" says what it holds.
                    add(
                        CategorySegment(
                            stringResource(R.string.category_other_unmeasured_apps),
                            size(data.otherBytes),
                            data.otherBytes,
                            extra.chartOther,
                        ),
                    )
                }.filter { it.bytes > 0L } // No empty "0 B" entries.
                CategoryBar(segments, freeBytes = data.summary.freeBytes)

                }

                val searchPane: @Composable () -> Unit = {
                if (primaryPath != null) {
                    SearchPill(onClick = { onNavigate(Routes.browser(primaryPath, search = true)) })
                }
                }

                val locationsPane: @Composable () -> Unit = {
                if (data.locations.isNotEmpty()) {
                    Column(Modifier.padding(top = Dimens.Sm)) {
                        Kicker(stringResource(R.string.storage_locations), Modifier.padding(bottom = Dimens.Sm))
                        data.locations.forEach { location ->
                            ActionRow(
                                rememberVectorPainter(if (location.root.isPrimary) Icons.Outlined.PhoneAndroid else Icons.Outlined.SdCard),
                                location.root.label ?: stringResource(R.string.storage_internal),
                                onClick = { onNavigate(Routes.browser(location.root.path)) },
                                subtitle = stringResource(
                                    R.string.storage_location_used,
                                    size(location.summary.usedBytes),
                                    size(location.summary.totalBytes),
                                ),
                            )
                        }
                    }
                }
                }

                val categoriesPane: @Composable () -> Unit = {
                Column(Modifier.padding(top = if (landscape) 0.dp else Dimens.Sm)) {
                    Kicker(stringResource(R.string.storage_categories), Modifier.padding(bottom = Dimens.Md))
                    // Unmeasured (no access yet) shows no size rather than "0 B"; the list screen asks for access.
                    val tiles = buildList {
                        add(CategoryTileData(Icons.Outlined.Image, stringResource(R.string.category_photos), data.media?.let { size(it.photosBytes) }) {
                            onNavigate(Routes.browserCategory("photos"))
                        })
                        add(CategoryTileData(Icons.Outlined.VideoLibrary, stringResource(R.string.category_videos), data.media?.let { size(it.videosBytes) }) {
                            onNavigate(Routes.browserCategory("videos"))
                        })
                        add(CategoryTileData(Icons.Outlined.MusicNote, stringResource(R.string.category_audio), data.media?.let { size(it.audioBytes) }) {
                            onNavigate(Routes.browserCategory("audio"))
                        })
                        add(CategoryTileData(Icons.Outlined.Description, stringResource(R.string.category_documents), data.documentsBytes?.let { size(it) }) {
                            onNavigate(Routes.browserCategory("documents"))
                        })
                        if (primaryPath != null) {
                            // A real folder, so Copy, Move and New folder work inside it.
                            add(CategoryTileData(Icons.Outlined.Download, stringResource(R.string.category_downloads), null) {
                                onNavigate(Routes.browser("$primaryPath/Download"))
                            })
                        }
                        add(CategoryTileData(Icons.Outlined.Android, stringResource(R.string.category_apks), null) {
                            onNavigate(Routes.browserCategory("apks"))
                        })
                    }
                    tiles.chunked(if (landscape) 3 else TILES_PER_ROW).forEachIndexed { index, rowTiles ->
                        if (index > 0) Spacer(Modifier.height(if (landscape) Dimens.Sm else Dimens.Md))
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.Md)) {
                            rowTiles.forEach { CategoryTile(it, Modifier.weight(1f).fillMaxHeight(), compact = landscape) }
                            repeat((if (landscape) 3 else TILES_PER_ROW) - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                }
                if (landscape) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.Xl)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.Md)) { summaryPane() }
                        Column(Modifier.weight(1.2f)) { categoriesPane() }
                    }
                    searchPane()
                    locationsPane()
                } else {
                    summaryPane()
                    searchPane()
                    locationsPane()
                    categoriesPane()
                }
                NativeAdCard()
                if (data.recent.isNotEmpty()) {
                    Column(Modifier.padding(top = Dimens.Lg)) {
                        Kicker(stringResource(R.string.category_recent), Modifier.padding(bottom = Dimens.Sm))
                        data.recent.forEach { entry ->
                            BrowserRow(
                                entry = entry,
                                showFolder = false,
                                selecting = selecting,
                                selected = entry.path in selected,
                                onClick = { actions.onRowClick(entry) },
                                onLongClick = { actions.onRowLongClick(entry) },
                            )
                        }
                        ActionRow(
                            rememberVectorPainter(Icons.Outlined.History),
                            stringResource(R.string.storage_recent_all),
                            onClick = { onNavigate(Routes.browserCategory("recent")) },
                        )
                    }
                }
                Spacer(Modifier.height(Dimens.Xl))
            }
            SnackbarHost(snackbar)
            if (selecting) {
                val onlyFiles = data.recent.none { it.path in selected && it.isDirectory }
                // Recent is a flat list across folders, so there is nothing to paste into: no Copy or Move here.
                FileSelectionBar(onlyFiles, inFolder = false, count = selected.size, actions = actions)
            }
        }
    }
}

private const val TILES_PER_ROW = 3

private class CategoryTileData(val icon: ImageVector, val title: String, val size: String?, val onClick: () -> Unit)

/** One category as a card: icon chip on top, then the name, then the size when it is known. Everything is centred. */
@Composable
private fun CategoryTile(tile: CategoryTileData, modifier: Modifier = Modifier, compact: Boolean = false) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = tile.onClick)
            .padding(horizontal = Dimens.Sm, vertical = if (compact) Dimens.Sm else Dimens.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else Dimens.Xs),
    ) {
        IconChip(tile.icon, size = if (compact) 36.dp else 52.dp)
        if (!compact) Spacer(Modifier.height(Dimens.Sm))
        Text(
            tile.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        tile.size?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/** Looks like a search field but is a button: tapping it opens the file manager with search ready to type. */
@Composable
private fun SearchPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val hint = stringResource(R.string.storage_search_hint)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClickLabel = hint, onClick = onClick)
            .padding(horizontal = Dimens.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val previewData = StorageData(
    summary = StorageSummary(128_000_000_000, 49_000_000_000),
    media = MediaTotals(15_000_000_000, 20_000_000_000, 4_000_000_000),
    documentsBytes = 3_000_000_000,
    locations = listOf(
        StorageLocation(StorageRoot("/storage/emulated/0", null, true), StorageSummary(128_000_000_000, 49_000_000_000)),
        StorageLocation(StorageRoot("/storage/1234-5678", "SD card", false), StorageSummary(64_000_000_000, 51_600_000_000)),
    ),
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun StoragePreview() {
    SpaceSaverTheme { StorageContent(previewData, onNavigate = {}, onBack = {}) }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 360)
@Composable
private fun StorageLandscapePreview() {
    SpaceSaverTheme(darkTheme = true) { StorageContent(previewData, onNavigate = {}, onBack = {}) }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun StorageDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { StorageContent(previewData, onNavigate = {}, onBack = {}) }
}
