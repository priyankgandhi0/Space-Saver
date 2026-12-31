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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary

import android.Manifest
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import android.media.ThumbnailUtils
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.ads.BannerAd
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.ads.rememberBannerAdHolder
import kotlin.random.Random
import com.app.spacesaver.ads.rememberNativeAdHolder
import com.app.spacesaver.data.BrowserCategory
import com.app.spacesaver.data.BrowserEntry
import com.app.spacesaver.data.BrowserSort
import com.app.spacesaver.data.NameResult
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.IconChip
import com.app.spacesaver.ui.components.PermissionCard
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.components.SelectCircle
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import java.io.File

private enum class BrowserDialog { Delete, Rename, NewFolder, Info }

/** Everything a row or bar can ask the browser to do. The defaults do nothing, so previews stay short. */
class BrowserActions(
    val onRowClick: (BrowserEntry) -> Unit = {},
    val onRowLongClick: (BrowserEntry) -> Unit = {},
    val onCopy: () -> Unit = {},
    val onMove: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onInfo: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onPaste: () -> Unit = {},
    val onCancelPaste: () -> Unit = {},
    val onNewFolder: () -> Unit = {},
)

/**
 * The file manager: folders and files of one storage, with a breadcrumb, sorting, search by name and file
 * operations (select, copy, move, rename, delete, share, new folder). No ads here, ever.
 */
@Composable
fun BrowserScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BrowserViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<BrowserDialog?>(null) }
    // The user may have turned access on in Settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    // Always handled here: clear the selection or step inside the browser if possible, otherwise leave.
    BackHandler { if (!viewModel.goUp()) onBack() }
    // Android 10 and older ask in a dialog; Android 11 and later open a Settings screen.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
    // The message is cleared only when the snackbar goes away, so a new message restarts this cleanly.
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(messageText(context, message))
        viewModel.messageShown()
    }

    val selectedEntries = state.entries.filter { it.path in state.selected }
    val haptic = LocalHapticFeedback.current
    val actions = BrowserActions(
        onRowClick = { entry ->
            when {
                state.selected.isNotEmpty() -> viewModel.toggleSelect(entry.path)
                entry.isDirectory -> viewModel.open(entry.path)
                !FileActions.open(context, entry) -> viewModel.showNoApp()
            }
        },
        onRowLongClick = { entry ->
            if (!state.searching) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.toggleSelect(entry.path)
            }
        },
        onCopy = viewModel::copySelected,
        onMove = viewModel::moveSelected,
        onRename = { dialog = BrowserDialog.Rename },
        onInfo = { dialog = BrowserDialog.Info },
        onDelete = { dialog = BrowserDialog.Delete },
        onShare = { if (!FileActions.share(context, selectedEntries)) viewModel.showNoApp() },
        onPaste = viewModel::paste,
        onCancelPaste = viewModel::cancelPaste,
        onNewFolder = { dialog = BrowserDialog.NewFolder },
    )

    BrowserContent(
        state = state,
        onBack = { if (!viewModel.goUp()) onBack() },
        onOpen = viewModel::open,
        onSort = viewModel::setSort,
        onToggleSearch = {
            when {
                !state.searching -> viewModel.openSearch()
                state.startedInSearch -> onBack() // X on a search opened from the Storage page leaves, like Back
                else -> viewModel.closeSearch()
            }
        },
        onQuery = viewModel::setQuery,
        onAllow = {
            if (JunkAccess.usesSettingsScreen()) JunkAccess.openSettings(context)
            else launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        },
        onLeave = onBack,
        modifier = modifier,
        actions = actions,
        snackbar = snackbar,
    )

    when (dialog) {
        BrowserDialog.Delete -> DeleteDialog(
            count = state.selected.size,
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                viewModel.deleteSelected()
            },
        )

        BrowserDialog.Rename -> NameDialog(
            title = stringResource(R.string.fm_rename),
            confirm = stringResource(R.string.fm_rename),
            initial = selectedEntries.singleOrNull()?.name.orEmpty(),
            onDismiss = { dialog = null },
            onSubmit = viewModel::renameSelected,
        )

        BrowserDialog.Info -> selectedEntries.singleOrNull()?.let { InfoDialog(it) { dialog = null } }

        BrowserDialog.NewFolder -> NameDialog(
            title = stringResource(R.string.fm_new_folder),
            confirm = stringResource(R.string.fm_create),
            initial = "",
            onDismiss = { dialog = null },
            onSubmit = viewModel::createFolder,
        )

        null -> Unit
    }
}

internal fun messageText(context: Context, message: BrowserMessage): String {
    val res = context.resources
    val plural = when (message.kind) {
        MessageKind.Copied -> R.plurals.fm_done_copied
        MessageKind.Moved -> R.plurals.fm_done_moved
        MessageKind.Deleted -> R.plurals.fm_done_deleted
        MessageKind.Renamed -> return res.getString(R.string.fm_done_renamed)
        MessageKind.FolderCreated -> return res.getString(R.string.fm_done_folder)
        MessageKind.NoApp -> return res.getString(R.string.fm_no_app)
    }
    return when {
        message.failed == 0 -> res.getQuantityString(plural, message.done, message.done)
        message.done == 0 -> res.getString(R.string.fm_done_failed)
        else -> res.getString(R.string.fm_done_partial, message.done, message.failed)
    }
}

@Composable
fun BrowserContent(
    state: BrowserUiState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onSort: (BrowserSort) -> Unit,
    onToggleSearch: () -> Unit,
    onQuery: (String) -> Unit,
    onAllow: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    actions: BrowserActions = BrowserActions(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val supported = JunkAccess.fullScanPossible()
    val rootName = state.rootLabel ?: stringResource(R.string.storage_internal)
    val selecting = state.selected.isNotEmpty()
    val title = when {
        selecting -> stringResource(R.string.selected_count, state.selected.size)
        state.category != null -> stringResource(categoryLabel(state.category))
        state.searching && state.startedInSearch -> stringResource(R.string.storage_title) // searching every storage
        state.currentPath == state.rootPath -> rootName
        else -> File(state.currentPath).name
    }
    val usable = supported && state.hasAccess
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Landscape uses the full width, like the Large files list.
        Column(Modifier
            .then(if (landscape) Modifier.fillMaxWidth() else Modifier.widthIn(max = Dimens.ContentMaxWidth))
            .weight(1f)) {
            ScreenHeader(title, onBack, Modifier.padding(horizontal = Dimens.Xs), selecting = selecting) {
                // A type list has no folder to add to and no search of its own.
                if (usable && !selecting && state.category == null) {
                    if (!state.searching) {
                        IconButton(onClick = actions.onNewFolder) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = stringResource(R.string.fm_new_folder))
                        }
                    }
                    IconButton(onClick = onToggleSearch) {
                        Icon(
                            if (state.searching) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = stringResource(if (state.searching) R.string.action_back else R.string.browser_search),
                        )
                    }
                }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                !supported -> Notice(stringResource(R.string.browser_unsupported_title), stringResource(R.string.browser_unsupported_body))
                !state.hasAccess -> PermissionCard(
                    title = stringResource(R.string.files_access_title),
                    reason = stringResource(R.string.files_access_body),
                    onAllow = onAllow,
                    onNotNow = onLeave,
                    modifier = Modifier.padding(horizontal = Dimens.ScreenGutter),
                )

                else -> Column(Modifier.weight(1f)) {
                    BrowserList(state, rootName, onOpen, onSort, onQuery, actions, Modifier.weight(1f))
                    SnackbarHost(snackbar)
                    when {
                        selecting -> SelectionBar(state, actions)
                        state.clipboard != null -> PasteBar(state.clipboard, actions)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowserList(
    state: BrowserUiState,
    rootName: String,
    onOpen: (String) -> Unit,
    onSort: (BrowserSort) -> Unit,
    onQuery: (String) -> Unit,
    actions: BrowserActions,
    modifier: Modifier = Modifier,
) {
    val items = if (state.searching) state.results else state.entries
    // Held out here: LazyColumn drops rows that scroll away, which would reload the ad on every scroll back.
    val nativeHolder = rememberNativeAdHolder()
    // An empty list has no rows to put a native ad between, so it gets a banner instead.
    val bannerHolder = rememberBannerAdHolder()
    // Fixed per folder and view, so the ad does not jump while scrolling or when the list updates.
    val adSeed = remember(state.currentPath, state.category, state.searching) { Random.nextInt(0, 1000) }
    Column(modifier.fillMaxSize()) {
        if (state.searching) {
            SearchField(state.query, onQuery, Modifier.padding(horizontal = Dimens.ScreenGutter))
            // Room between the rounded field and the first row's straight hairline.
            Spacer(Modifier.height(Dimens.Md))
        } else {
            if (state.category == null) Breadcrumbs(state, rootName, onOpen) else Spacer(Modifier.height(Dimens.Sm))
            SortRow(state.sort, state.entries.size, onSort)
        }
        val empty = !state.loading && !state.searchRunning && items.isEmpty()
        if (empty && (!state.searching || state.query.isNotBlank())) {
            Text(
                stringResource(
                    when {
                        state.searching -> R.string.browser_no_results
                        state.category != null -> R.string.browser_category_empty
                        else -> R.string.browser_empty
                    },
                ),
                Modifier.padding(Dimens.ScreenGutter),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter), holder = bannerHolder)
        }
        val selecting = state.selected.isNotEmpty()
        LazyColumn(Modifier.weight(1f)) {
            // One native ad after a random row (2nd to 8th); needs 3+ rows so it is never first or last.
            val adAfter = if (items.size >= 3) 2 + adSeed % (minOf(items.size - 1, 8) - 1) else Int.MAX_VALUE
            itemsIndexed(items, key = { _, it -> it.path }) { index, entry ->
                BrowserRow(
                    entry = entry,
                    showFolder = state.searching,
                    selecting = selecting,
                    selected = entry.path in state.selected,
                    onClick = { actions.onRowClick(entry) },
                    onLongClick = { actions.onRowLongClick(entry) },
                    dividerInset = Dimens.ScreenGutter,
                )
                if (index == adAfter - 1) NativeAdCard(Modifier.padding(horizontal = Dimens.ScreenGutter), holder = nativeHolder, compact = true)
            }
            // Too few rows for a native ad between them: a banner under the rows instead.
            if (items.size in 1..2) item { BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter), holder = bannerHolder) }
            if (items.isNotEmpty()) item { Spacer(Modifier.height(Dimens.Xl)) }
        }
    }
}

/** Copy, Move, Rename (one item), Delete and Share (files only) for the ticked items. */
@Composable
private fun SelectionBar(state: BrowserUiState, actions: BrowserActions) {
    val onlyFiles = state.entries.none { it.path in state.selected && it.isDirectory }
    // A type list has no folder to paste into, so Copy and Move belong to the folder view only.
    FileSelectionBar(onlyFiles, inFolder = state.category == null, count = state.selected.size, actions = actions)
}

/**
 * Bottom bar while items are ticked: Copy and Move (folder view only), Rename (one item), Share (files only) and
 * Delete. The X in the header unticks everything.
 */
@Composable
internal fun FileSelectionBar(onlyFiles: Boolean, inFolder: Boolean, count: Int, actions: BrowserActions) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
        Hairline(Modifier.padding(horizontal = Dimens.ScreenGutter))
        Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.Xs, vertical = Dimens.Xs)) {
            val each = Modifier.weight(1f)
            if (inFolder) BarAction(Icons.Outlined.ContentCopy, R.string.fm_copy, actions.onCopy, each)
            if (inFolder) BarAction(Icons.AutoMirrored.Outlined.DriveFileMove, R.string.fm_move, actions.onMove, each)
            if (count == 1) BarAction(Icons.Outlined.Edit, R.string.fm_rename, actions.onRename, each)
            if (onlyFiles) BarAction(Icons.Outlined.Share, R.string.fm_share, actions.onShare, each)
            BarAction(Icons.Outlined.Delete, R.string.fm_delete, actions.onDelete, each, danger = true)
            if (count == 1) BarAction(Icons.Outlined.Info, R.string.fm_info, actions.onInfo, each)
        }
    }
}

/** Name, type, size, date and full path of one file or folder. */
@Composable
internal fun InfoDialog(entry: BrowserEntry, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val type = when {
        entry.isDirectory -> stringResource(R.string.fm_info_folder)
        entry.mimeType.isNotBlank() -> entry.mimeType
        else -> entry.name.substringAfterLast('.', "").uppercase()
    }
    val size = if (entry.isDirectory) {
        pluralStringResource(R.plurals.browser_items, entry.childCount, entry.childCount)
    } else {
        formatSize(context, entry.sizeBytes)
    }
    val modified = DateUtils.formatDateTime(
        context, entry.modifiedMs,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR,
    )
    val previewable = !entry.isDirectory &&
        (entry.mimeType.startsWith("image/") || entry.mimeType.startsWith("video/") || entry.mimeType.startsWith("audio/"))
    // A larger picture than the row thumbnail, loaded once for this dialog.
    val cover by produceState<ImageBitmap?>(null, entry.path) {
        if (previewable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            value = withContext(Dispatchers.IO) { loadThumb(entry, 640) }
        }
    }
    val dimensions by produceState<String?>(null, entry.path) {
        value = withContext(Dispatchers.IO) { dimensionsOf(entry) }
    }
    val badge = when {
        entry.isDirectory -> stringResource(R.string.fm_info_folder)
        else -> entry.name.substringAfterLast('.', "").uppercase().ifEmpty { type }
    }
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    val accent = AppTheme.extra.accent
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = container) {
            Column {
                // Picture (or the type icon) fading into the card, with the name over the fade.
                Box(Modifier.fillMaxWidth().height(170.dp)) {
                    val shown = cover
                    if (shown != null) {
                        Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            Icon(iconFor(entry), null, Modifier.size(56.dp), tint = accent)
                        }
                    }
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(0.35f to Color.Transparent, 1f to container),
                        ),
                    )
                    Text(
                        entry.name,
                        Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(Modifier.padding(horizontal = 22.dp).padding(top = Dimens.Sm, bottom = 22.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoPill(size)
                        InfoPill(badge)
                        dimensions?.let { InfoPill(it) }
                    }
                    Spacer(Modifier.height(Dimens.Md))
                    InfoLine(stringResource(R.string.fm_info_modified), modified)
                    InfoLine(stringResource(R.string.fm_info_location), entry.path) {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(entry.name, entry.path))
                                // Android 13 and later show their own "copied" confirmation.
                                if (Build.VERSION.SDK_INT < 33) {
                                    android.widget.Toast.makeText(context, R.string.fm_info_copied, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.fm_info_copy_location),
                                Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(Modifier.padding(top = Dimens.Md), horizontalArrangement = Arrangement.spacedBy(Dimens.Sm)) {
                        if (!entry.isDirectory) {
                            // Outlined pill with a line icon, same size as the Done button beside it.
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    if (!FileActions.share(context, listOf(entry))) {
                                        android.widget.Toast.makeText(context, R.string.fm_no_app, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = Dimens.ButtonHeight),
                                shape = RoundedCornerShape(Dimens.PillRadius),
                                // The theme's outline colour is too faint on this card, so use the text colour at half strength.
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)),
                                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.fm_share), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        PrimaryButton(stringResource(R.string.action_done), onDismiss, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    // Same chip as the size badge on the photo grid tiles (`MediaTile`).
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface) {
        Text(text, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** One label and value with a hairline above; [trailing] is for an action such as copy. */
@Composable
private fun InfoLine(label: String, value: String, trailing: @Composable (() -> Unit)? = null) {
    Column {
        Hairline()
        Row(Modifier.fillMaxWidth().padding(vertical = Dimens.Sm), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.width(78.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
            trailing?.invoke()
        }
    }
}

/** "width × height" for a photo or video, or null when unknown. */
private fun dimensionsOf(entry: BrowserEntry): String? = try {
    when {
        entry.mimeType.startsWith("image/") -> {
            val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(entry.path, options)
            if (options.outWidth > 0 && options.outHeight > 0) "${options.outWidth} × ${options.outHeight}" else null
        }

        entry.mimeType.startsWith("video/") -> {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(entry.path)
                val w = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                val h = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                if (w != null && h != null) "$w × $h" else null
            } finally {
                retriever.release()
            }
        }

        else -> null
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** Asks before deleting; nothing is removed until [onConfirm]. */
@Composable
internal fun DeleteDialog(count: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.fm_delete_title, count, count)) },
        text = { Text(stringResource(R.string.fm_delete_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.fm_delete), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun BarAction(icon: ImageVector, label: Int, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = Dimens.MinTouchTarget)
            .padding(horizontal = Dimens.Xs, vertical = Dimens.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = color)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Shown after Copy or Move: browse to the target folder, then paste. */
@Composable
private fun PasteBar(clipboard: BrowserClipboard, actions: BrowserActions) {
    val count = clipboard.paths.size
    val label = pluralStringResource(if (clipboard.move) R.plurals.fm_paste_move else R.plurals.fm_paste_copy, count, count)
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
        Hairline(Modifier.padding(horizontal = Dimens.ScreenGutter))
        Column(
            Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
            verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Sm), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton(stringResource(R.string.action_cancel), actions.onCancelPaste, Modifier.weight(1f))
                PrimaryButton(stringResource(R.string.fm_paste_here), actions.onPaste, Modifier.weight(1f))
            }
        }
    }
}

/** A name box for Rename and New folder. Stays open and shows the reason when the name is refused. */
@Composable
internal fun NameDialog(
    title: String,
    confirm: String,
    initial: String,
    onDismiss: () -> Unit,
    onSubmit: (String, (NameResult) -> Unit) -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    var error by remember { mutableStateOf<NameResult?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    error = null
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                label = { Text(stringResource(R.string.fm_name_label)) },
                isError = error != null,
                supportingText = error?.let { e ->
                    {
                        Text(
                            stringResource(
                                when (e) {
                                    NameResult.Exists -> R.string.fm_name_exists
                                    NameResult.Failed -> R.string.fm_name_failed
                                    else -> R.string.fm_name_invalid
                                },
                            ),
                        )
                    }
                },
            )
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(text.text) { result -> if (result == NameResult.Ok) onDismiss() else error = result } }) {
                Text(confirm)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Root name, then each folder down to the current one. Earlier crumbs jump back; the last is the current folder. */
@Composable
private fun Breadcrumbs(state: BrowserUiState, rootName: String, onOpen: (String) -> Unit) {
    val relative = state.currentPath.removePrefix(state.rootPath).trim('/')
    val parts = if (relative.isEmpty()) emptyList() else relative.split('/')
    val crumbs = buildList {
        add(rootName to state.rootPath)
        var path = state.rootPath
        parts.forEach { part ->
            path = "$path/$part"
            add(part to path)
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(state.currentPath) { scroll.scrollTo(Int.MAX_VALUE) }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = Dimens.ScreenGutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEachIndexed { index, (label, path) ->
            val last = index == crumbs.lastIndex
            Text(
                label,
                Modifier
                    .heightIn(min = Dimens.MinTouchTarget)
                    .then(if (last) Modifier else Modifier.clickable(role = Role.Button) { onOpen(path) })
                    .padding(vertical = 14.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal,
                color = if (last) MaterialTheme.colorScheme.onSurface else AppTheme.extra.accent,
                maxLines = 1,
            )
            if (!last) {
                Text(
                    "  ›  ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SortRow(sort: BrowserSort, count: Int, onSort: (BrowserSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenGutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box {
            Row(
                Modifier
                    .heightIn(min = Dimens.MinTouchTarget)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { expanded = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sortLabel(sort), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Outlined.ArrowDropDown, null)
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                BrowserSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(sortLabel(option)) },
                        onClick = {
                            expanded = false
                            onSort(option)
                        },
                    )
                }
            }
        }
        Text(
            pluralStringResource(R.plurals.browser_items, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun categoryLabel(category: BrowserCategory): Int = when (category) {
    BrowserCategory.Photos -> R.string.category_photos
    BrowserCategory.Videos -> R.string.category_videos
    BrowserCategory.Audio -> R.string.category_audio
    BrowserCategory.Documents -> R.string.category_documents
    BrowserCategory.Apks -> R.string.category_apks
    BrowserCategory.Recent -> R.string.category_recent
}

@Composable
private fun sortLabel(sort: BrowserSort): String = stringResource(
    when (sort) {
        BrowserSort.Name -> R.string.browser_sort_name
        BrowserSort.Date -> R.string.browser_sort_date
        BrowserSort.Size -> R.string.browser_sort_size
    },
)

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus),
        placeholder = { Text(stringResource(R.string.storage_search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/**
 * Icon chip, name and a line of detail. Tap opens a folder or the file; long press starts selecting. While
 * selecting, every row shows a circle and a tap ticks it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BrowserRow(
    entry: BrowserEntry,
    showFolder: Boolean,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    // Lines up the divider with the row's content where the list itself is edge to edge.
    dividerInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val detail = if (entry.isDirectory) {
        pluralStringResource(R.plurals.browser_items, entry.childCount, entry.childCount)
    } else {
        formatSize(context, entry.sizeBytes)
    }
    val tail = if (showFolder) {
        File(entry.path).parentFile?.name.orEmpty()
    } else {
        DateUtils.formatDateTime(
            context, entry.modifiedMs,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR,
        )
    }
    Column(modifier.fillMaxWidth()) {
        Hairline(Modifier.padding(horizontal = dividerInset))
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            FileThumb(entry)
            Column(Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (tail.isEmpty()) detail else "$detail · $tail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                selecting -> SelectCircle(selected)
                entry.isDirectory -> Icon(painterResource(R.drawable.ic_back), null, Modifier.size(20.dp).rotate(180f))
            }
        }
    }
}

/** A loaded picture, or null when the file has none (cached so scrolling back does not decode again). */
private class Thumb(val bitmap: ImageBitmap?)

private val thumbCache = android.util.LruCache<String, Thumb>(300)

@androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
private fun loadThumb(entry: BrowserEntry, px: Int = 192): ImageBitmap? {
    val file = File(entry.path)
    val size = android.util.Size(px, px)
    return try {
        when {
            entry.mimeType.startsWith("image/") -> ThumbnailUtils.createImageThumbnail(file, size, null)
            entry.mimeType.startsWith("video/") -> ThumbnailUtils.createVideoThumbnail(file, size, null)
            // Embedded cover art; throws when the file has none.
            else -> ThumbnailUtils.createAudioThumbnail(file, size, null)
        }.asImageBitmap()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** Picture preview for photos and videos and cover art for audio; the type icon when there is none. */
@Composable
private fun FileThumb(entry: BrowserEntry) {
    val previewable = !entry.isDirectory &&
        (entry.mimeType.startsWith("image/") || entry.mimeType.startsWith("video/") || entry.mimeType.startsWith("audio/"))
    if (!previewable || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || LocalInspectionMode.current) {
        IconChip(iconFor(entry))
        return
    }
    val key = "${entry.path}|${entry.modifiedMs}"
    val bitmap by produceState(thumbCache.get(key)?.bitmap, key) {
        if (thumbCache.get(key) == null) {
            val loaded = withContext(Dispatchers.IO) { loadThumb(entry) }
            thumbCache.put(key, Thumb(loaded))
            value = loaded
        }
    }
    val shown = bitmap
    if (shown != null) {
        Image(
            shown,
            contentDescription = null,
            modifier = Modifier.size(Dimens.IconChip).clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        IconChip(iconFor(entry))
    }
}

@Composable
private fun Notice(title: String, body: String) {
    Column(Modifier.padding(Dimens.ScreenGutter), verticalArrangement = Arrangement.spacedBy(Dimens.Sm)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")

private fun iconFor(entry: BrowserEntry): ImageVector = when {
    entry.isDirectory -> Icons.Outlined.Folder
    entry.mimeType.startsWith("image/") -> Icons.Outlined.Image
    entry.mimeType.startsWith("video/") -> Icons.Outlined.VideoLibrary
    entry.mimeType.startsWith("audio/") -> Icons.Outlined.MusicNote
    entry.mimeType == "application/vnd.android.package-archive" -> Icons.Outlined.Android
    entry.name.substringAfterLast('.', "").lowercase() in archiveExtensions -> Icons.Outlined.FolderZip
    entry.mimeType == "application/pdf" || entry.mimeType.startsWith("text/") ||
        entry.mimeType.startsWith("application/vnd.") || entry.mimeType.startsWith("application/msword") -> Icons.Outlined.Description
    else -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

private val previewEntries = listOf(
    BrowserEntry("/storage/emulated/0/Download/Reports", "Reports", true, 0, 1_766_000_000_000, 6, ""),
    BrowserEntry("/storage/emulated/0/Download/Invoice_Dec.pdf", "Invoice_Dec.pdf", false, 540_000, 1_766_000_000_000, 0, "application/pdf"),
    BrowserEntry("/storage/emulated/0/Download/backup_nov.zip", "backup_nov.zip", false, 1_100_000_000, 1_764_000_000_000, 0, "application/zip"),
    BrowserEntry("/storage/emulated/0/Download/photo_share.png", "photo_share.png", false, 2_400_000, 1_762_000_000_000, 0, "image/png"),
)

private val previewState = BrowserUiState(
    rootPath = "/storage/emulated/0",
    rootLabel = null,
    currentPath = "/storage/emulated/0/Download",
    loading = false,
    entries = previewEntries,
)

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun BrowserPreview() {
    SpaceSaverTheme { BrowserContent(previewState, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun BrowserDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { BrowserContent(previewState, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun BrowserSelectingPreview() {
    SpaceSaverTheme {
        BrowserContent(
            previewState.copy(selected = setOf(previewEntries[1].path)),
            {}, {}, {}, {}, {}, {}, {},
        )
    }
}
