package com.app.spacesaver.ui.cleanup

import android.app.Application
import android.content.IntentSender
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.DocumentRepository
import com.app.spacesaver.data.MediaRepository
import com.app.spacesaver.data.model.CleanupResult
import com.app.spacesaver.data.model.DuplicateGroup
import com.app.spacesaver.data.model.allExtras
import com.app.spacesaver.data.model.canSelect
import com.app.spacesaver.data.model.findDuplicates
import com.app.spacesaver.data.model.keepingOneCopy
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaKey
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.Selection
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.reconcile
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.MediaAccess
import com.app.spacesaver.ui.home.LARGE_FILE_MIN_BYTES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Which list the shared clean-up flow is showing. */
enum class CleanupSource { LargeFiles, Screenshots, Duplicates, FolderScan, Category }

/** A folder the user picked for documents. */
data class PickedFolder(val uri: android.net.Uri, val name: String)

sealed interface FileListState {
    data object Loading : FileListState
    data object NoAccess : FileListState
    data object Error : FileListState
    data class Ready(val items: List<MediaItem>) : FileListState
}

/**
 * Shared by Large files, Review and Result so the selection survives moving between them.
 * Deletion goes through the system confirmation on Android 11+, and the result is built only from
 * what MediaStore reports afterwards.
 */
class CleanupViewModel(app: Application) : AndroidViewModel(app) {
    private val media = MediaRepository(app)
    private val documents = DocumentRepository(app)
    private val access = AccessChecker(app)
    private val history = com.app.spacesaver.data.history.HistoryRepository(app)

    private val _state = MutableStateFlow<FileListState>(FileListState.Loading)
    val state: StateFlow<FileListState> = _state.asStateFlow()

    private val _selection = MutableStateFlow(Selection())
    val selection: StateFlow<Selection> = _selection.asStateFlow()

    /** Null means all types. */
    private val _filter = MutableStateFlow<MediaType?>(null)
    val filter: StateFlow<MediaType?> = _filter.asStateFlow()

    /** Folders the user picked for documents and other files. Refreshed on every [load]. */
    private val _folders = MutableStateFlow(documents.folders().map { PickedFolder(it, documents.folderName(it)) })
    val folders: StateFlow<List<PickedFolder>> = _folders.asStateFlow()

    /** Off by default: names starting with a dot (e.g. a gallery's `.globalTrash`) are left out of folder scans. */
    private val _showHidden = MutableStateFlow(false)
    val showHidden: StateFlow<Boolean> = _showHidden.asStateFlow()

    fun setShowHidden(show: Boolean) {
        if (_showHidden.value == show) return
        _showHidden.value = show
        load()
    }

    /** Stops scanning a folder. Files in it are not touched; any ticks on them are dropped by the reload. */
    fun removeFolder(folder: PickedFolder) {
        documents.removeFolder(folder.uri)
        load()
    }

    /** Result of the folder picker. Keeps access to the folder, then reloads the list. */
    fun addFolder(tree: android.net.Uri) {
        try {
            documents.addFolder(tree)
        } catch (_: SecurityException) {
            return
        }
        load()
    }

    private val _result = MutableStateFlow<CleanupResult?>(null)
    val result: StateFlow<CleanupResult?> = _result.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** True after the user dismissed the system confirmation. */
    private val _cancelled = MutableStateFlow(false)
    val cancelled: StateFlow<Boolean> = _cancelled.asStateFlow()

    private val finished = Channel<Unit>(Channel.BUFFERED)

    /** One event when a deletion attempt has been checked and [result] is ready. */
    val finishedEvents: Flow<Unit> = finished.receiveAsFlow()

    private var loadJob: Job? = null

    /** Duplicate groups when the source is Duplicates, else empty. */
    private val _groups = MutableStateFlow<List<DuplicateGroup>>(emptyList())
    val groups: StateFlow<List<DuplicateGroup>> = _groups.asStateFlow()

    /** Files checked so far and the total, while a duplicate scan runs. Null otherwise. */
    private val _scanProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val scanProgress: StateFlow<Pair<Int, Int>?> = _scanProgress.asStateFlow()

    /** Extra copies are ticked once, the first time Duplicates opens, never again over the user's choice. */
    private var preselectExtras = false

    private val _source = MutableStateFlow(CleanupSource.LargeFiles)
    val source: StateFlow<CleanupSource> = _source.asStateFlow()

    /** Which kind of file the Category source lists. Only read when the source is [CleanupSource.Category]. */
    private val _category = MutableStateFlow(MediaType.Image)
    val category: StateFlow<MediaType> = _category.asStateFlow()

    /** Switches the list (clearing the old one and any ticks) when [source] or [category] changes, then loads it. */
    fun open(source: CleanupSource, category: MediaType = _category.value) {
        val categoryChanged = source == CleanupSource.Category && _category.value != category
        if (_source.value != source || categoryChanged) {
            loadJob?.cancel()
            _source.value = source
            _category.value = category
            _state.value = FileListState.Loading
            _selection.value = Selection()
            _filter.value = null
            _groups.value = emptyList()
            preselectExtras = source == CleanupSource.Duplicates
        }
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val readable = buildSet {
                    if (access.mediaAccess(MediaType.Image) != MediaAccess.None) add(MediaType.Image)
                    if (access.mediaAccess(MediaType.Video) != MediaAccess.None) add(MediaType.Video)
                    if (access.mediaAccess(MediaType.Audio) != MediaAccess.None) add(MediaType.Audio)
                }
                val folders = documents.folders()
                _folders.value = folders.map { PickedFolder(it, documents.folderName(it)) }
                if (_source.value == CleanupSource.Duplicates) {
                    if (readable.isEmpty()) {
                        _state.value = FileListState.NoAccess
                        return@launch
                    }
                    if (_state.value !is FileListState.Ready) _state.value = FileListState.Loading
                    _scanProgress.value = 0 to 0
                    try {
                        val found = findDuplicates(
                            items = media.allItems(readable),
                            quickHash = { media.hash(it, firstBytes = 64L * 1024) },
                            fullHash = { media.hash(it) },
                            onProgress = { done, total -> _scanProgress.value = done to total },
                        )
                        val flat = found.flatMap { it.items }
                        val present = flat.map { it.key }.toSet()
                        var kept = Selection(_selection.value.keys.filterTo(mutableSetOf()) { it in present })
                        if (preselectExtras) {
                            kept = kept.with(found.allExtras().map { it.key })
                            preselectExtras = false
                        }
                        // Whatever happened, at least one copy of every group stays unticked.
                        _selection.value = kept.keepingOneCopy(found)
                        _groups.value = found
                        _state.value = FileListState.Ready(flat)
                    } finally {
                        _scanProgress.value = null
                    }
                    return@launch
                }
                if (_source.value == CleanupSource.Category) {
                    val type = _category.value
                    val items = if (type == MediaType.Other) {
                        // Documents come only from folders the user picked.
                        documents.largeItems(1L, limit = 1000, showHidden = _showHidden.value)
                    } else {
                        if (type !in readable) {
                            _state.value = FileListState.NoAccess
                            return@launch
                        }
                        media.largeItems(setOf(type), 1L, limit = 1000)
                    }
                    val present = items.map { it.key }.toSet()
                    _selection.value = Selection(_selection.value.keys.filterTo(mutableSetOf()) { it in present })
                    _state.value = FileListState.Ready(items)
                    return@launch
                }
                if (_source.value == CleanupSource.FolderScan) {
                    val files = documents.allFiles(showHidden = _showHidden.value)
                    val present = files.map { it.key }.toSet()
                    _selection.value = Selection(_selection.value.keys.filterTo(mutableSetOf()) { it in present })
                    _state.value = FileListState.Ready(files)
                    return@launch
                }
                if (_source.value == CleanupSource.Screenshots) {
                    if (MediaType.Image !in readable) {
                        _state.value = FileListState.NoAccess
                        return@launch
                    }
                    val shots = media.screenshots()
                    val present = shots.map { it.key }.toSet()
                    _selection.value = Selection(_selection.value.keys.filterTo(mutableSetOf()) { it in present })
                    _state.value = FileListState.Ready(shots)
                    return@launch
                }
                if (readable.isEmpty() && folders.isEmpty()) {
                    _state.value = FileListState.NoAccess
                    return@launch
                }
                val mediaItems = if (readable.isEmpty()) emptyList() else media.largeItems(readable, LARGE_FILE_MIN_BYTES)
                val items = (mediaItems + documents.largeItems(LARGE_FILE_MIN_BYTES, showHidden = _showHidden.value)).sortedByDescending { it.sizeBytes }
                // Drop ticks for files that are gone, so the bar never counts something that no longer exists.
                val present = items.map { it.key }.toSet()
                _selection.value = Selection(_selection.value.keys.filterTo(mutableSetOf()) { it in present })
                _state.value = FileListState.Ready(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value !is FileListState.Ready) _state.value = FileListState.Error
            }
        }
    }

    /** Stops a running scan (duplicates). Nothing was changed by it, so there is nothing to undo. */
    fun cancelScan() {
        loadJob?.cancel()
        _scanProgress.value = null
    }

    fun setFilter(type: MediaType?) {
        _filter.value = type
    }

    fun toggle(item: MediaItem) {
        val current = _selection.value
        if (_source.value == CleanupSource.Duplicates && !current.isSelected(item.key)) {
            // Never allow every copy of a file to be ticked.
            val group = _groups.value.firstOrNull { g -> g.items.any { it.key == item.key } }
            if (group != null && !current.canSelect(group, item.key)) return
        }
        _selection.value = current.toggle(item.key)
    }

    /** Ticks the extra copies of every group and leaves one copy of each unticked. */
    fun selectExtras(shown: List<DuplicateGroup> = _groups.value) {
        _selection.value = _selection.value.with(shown.allExtras().map { it.key }).keepingOneCopy(_groups.value)
    }

    /** Unticks everything in the duplicate groups. */
    fun clearDuplicates(shown: List<DuplicateGroup> = _groups.value) {
        _selection.value = _selection.value.without(shown.flatMap { g -> g.items.map { it.key } })
    }

    fun selectAll(items: List<MediaItem>) {
        val groups = _groups.value
        _selection.value = _selection.value.with(items.map { it.key }).keepingOneCopy(groups)
    }

    fun clear(items: List<MediaItem>) {
        _selection.value = _selection.value.without(items.map { it.key })
    }

    /** Selected items, in list order. */
    fun selectedItems(): List<MediaItem> =
        (_state.value as? FileListState.Ready)?.items.orEmpty()
            // Last line of defence for duplicates: even if the ticks were wrong, one copy of every group is kept.
            .let { _selection.value.keepingOneCopy(_groups.value).pick(it) }

    /**
     * Photos, videos and audio of the last result that went to Trash and can be put back (Android 11+).
     * Documents are deleted for good and never appear here. The caller keeps this list, so a later delete
     * can never change what an old Undo restores.
     */
    fun undoItems(): List<MediaItem> {
        val r = _result.value ?: return emptyList()
        if (Build.VERSION.SDK_INT < 30 || !r.usedTrash) return emptyList()
        return r.removed.filter { it.type != MediaType.Other }
    }

    /** Android 11+: the system confirmation to put [items] back from Trash. */
    fun undoRequest(items: List<MediaItem>): IntentSender? {
        if (Build.VERSION.SDK_INT < 30 || items.isEmpty()) return null
        return media.restoreRequest(items.map { it.uri })
    }

    /** How many of [items] MediaStore lists again, or null if that could not be checked (then nothing is claimed). */
    suspend fun countPutBack(items: List<MediaItem>): Int? = try {
        media.presentKeys(items).size
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Call when a new review starts, so an old result is never shown again. */
    fun beginReview() {
        _result.value = null
        _cancelled.value = false
    }

    /** Selected documents and other files. They can never go to Trash. */
    fun selectedDocuments(): List<MediaItem> = selectedItems().filter { it.type == MediaType.Other }

    /** Selected photos, videos and audio. */
    private fun selectedMedia(): List<MediaItem> = selectedItems().filter { it.type != MediaType.Other }

    /** Trash exists on Android 11+ and only for media: true when the selected media can go to Trash. */
    val usesTrash: Boolean
        get() = Build.VERSION.SDK_INT >= 30 && selectedMedia().isNotEmpty()

    /**
     * True when the app must ask for confirmation itself before anything happens: Android 10 and older
     * have no system dialog, and documents are deleted for good without one.
     */
    val needsOwnConfirmation: Boolean
        get() = Build.VERSION.SDK_INT < 30 || selectedDocuments().isNotEmpty()

    /**
     * Android 11+: the system confirmation to move the selected media to Trash.
     * Null if no media is selected or the phone is on Android 10 or older.
     */
    fun trashRequest(): IntentSender? {
        if (Build.VERSION.SDK_INT < 30) return null
        val items = selectedMedia()
        if (items.isEmpty()) return null
        _cancelled.value = false
        return media.trashRequest(items.map { it.uri })
    }

    /** The system confirmation came back. [approved] is false if the user backed out. */
    fun onSystemConfirmation(approved: Boolean) {
        if (!approved) {
            _cancelled.value = true
            return
        }
        // Documents were confirmed in the app before this dialog; they are deleted only after the user approved.
        val docs = selectedDocuments()
        finish(selectedItems(), usedTrash = docs.isEmpty()) { documents.delete(docs) }
    }

    /** Android 10 and older. The screen must have asked the user to confirm before calling this. */
    fun deleteLegacy() {
        val items = selectedItems()
        if (items.isEmpty()) return
        _cancelled.value = false
        finish(items, usedTrash = false) {
            media.deleteLegacy(items.filter { it.type != MediaType.Other })
            documents.delete(items.filter { it.type == MediaType.Other })
        }
    }

    private fun finish(requested: List<MediaItem>, usedTrash: Boolean, action: suspend () -> Unit) {
        if (requested.isEmpty() || _busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                try {
                    action()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Whatever happened, the check below decides what counts as removed.
                }
                val stillPresent: Set<MediaKey> = try {
                    media.presentKeys(requested.filter { it.type != MediaType.Other }) +
                        documents.presentKeys(requested.filter { it.type == MediaType.Other })
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Could not confirm anything, so claim nothing.
                    requested.map { it.key }.toSet()
                }
                val outcome = reconcile(requested, stillPresent, usedTrash)
                val gone = outcome.removed.map { it.key }.toSet()
                (_state.value as? FileListState.Ready)?.let { ready ->
                    _state.value = FileListState.Ready(ready.items.filterNot { it.key in gone })
                }
                _selection.value = _selection.value.without(gone)
                _result.value = outcome
                if (outcome.removed.isNotEmpty()) {
                    try {
                        history.add(_source.value.name, outcome.removed.size, outcome.removedBytes, outcome.usedTrash)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // History is a convenience; never let it break a finished cleanup.
                    }
                }
                finished.trySend(Unit)
            } finally {
                _busy.value = false
            }
        }
    }
}
