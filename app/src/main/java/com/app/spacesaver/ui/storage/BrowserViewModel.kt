package com.app.spacesaver.ui.storage

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.BrowserCategory
import com.app.spacesaver.data.BrowserEntry
import com.app.spacesaver.data.BrowserFiles
import com.app.spacesaver.data.BrowserOps
import com.app.spacesaver.data.BrowserRepository
import com.app.spacesaver.data.BrowserSort
import com.app.spacesaver.data.NameResult
import com.app.spacesaver.data.OpSummary
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.navigation.Routes
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

/** Items waiting to be pasted. [move] true means cut (the originals go once pasted). */
data class BrowserClipboard(val paths: List<String>, val move: Boolean)

enum class MessageKind { Copied, Moved, Deleted, Renamed, FolderCreated, NoApp }

/** A one-time result line, shown once in a snackbar. [done] and [failed] count items for copy, move and delete. */
data class BrowserMessage(val kind: MessageKind, val done: Int = 0, val failed: Int = 0)

data class BrowserUiState(
    /** The storage this browser was opened on. Going up stops here. */
    val rootPath: String,
    /** Name of an SD card or USB drive; null for the phone's own storage. */
    val rootLabel: String?,
    val currentPath: String,
    val sort: BrowserSort = BrowserSort.Name,
    val loading: Boolean = true,
    val hasAccess: Boolean = true,
    val entries: List<BrowserEntry> = emptyList(),
    val searching: Boolean = false,
    val query: String = "",
    val results: List<BrowserEntry> = emptyList(),
    val searchRunning: Boolean = false,
    /** True while the browser is still in the search it was opened with (from the Storage page's search field). */
    val startedInSearch: Boolean = false,
    /** Paths ticked in the current folder. Empty means normal browsing. */
    val selected: Set<String> = emptySet(),
    val clipboard: BrowserClipboard? = null,
    /** When set, the list is every file of this type on all storages instead of one folder. */
    val category: BrowserCategory? = null,
    /** A copy, move or delete is running. */
    val busy: Boolean = false,
    val message: BrowserMessage? = null,
)

private const val SEARCH_LIMIT = 300

@OptIn(FlowPreview::class)
class BrowserViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = BrowserRepository(app)
    private val ops = BrowserOps()
    private val queries = MutableStateFlow("")
    private var loadJob: Job? = null

    private val _state: MutableStateFlow<BrowserUiState>
    val state: StateFlow<BrowserUiState>

    /** The folder this screen was opened on (e.g. Downloads). Back stops here instead of climbing to its parent. */
    private val entryPath: String

    init {
        val roots = repo.roots()
        val requested = handle.get<String>(Routes.BROWSER_PATH_ARG).orEmpty()
            .ifEmpty { Environment.getExternalStorageDirectory().path }
        // The storage that contains the requested folder; going up never leaves it.
        val root = roots.firstOrNull { requested == it.path || requested.startsWith(it.path + File.separator) }
            ?: roots.first()
        entryPath = requested
        val category = BrowserCategory.fromKey(handle.get<String>(Routes.BROWSER_CATEGORY_ARG))
        _state = MutableStateFlow(
            BrowserUiState(
                rootPath = root.path,
                rootLabel = root.label,
                currentPath = requested,
                category = category,
                // A type list reads best newest first.
                sort = if (category != null) BrowserSort.Date else BrowserSort.Name,
                searching = handle.get<Boolean>(Routes.BROWSER_SEARCH_ARG) == true,
                startedInSearch = handle.get<Boolean>(Routes.BROWSER_SEARCH_ARG) == true,
            ),
        )
        state = _state.asStateFlow()
        viewModelScope.launch {
            queries.debounce(300.milliseconds).collectLatest { runSearch(it) }
        }
    }

    /** Safe to call often (on resume, after the user grants access). */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (!JunkAccess.granted(getApplication())) {
                _state.update { it.copy(loading = false, hasAccess = false, entries = emptyList()) }
                return@launch
            }
            _state.update { it.copy(loading = true, hasAccess = true) }
            val s = _state.value
            val list = if (s.category != null) repo.byCategory(s.category, s.sort) else repo.list(File(s.currentPath), s.sort)
            // Forget ticks for things that are gone (deleted, moved, renamed).
            val present = list.mapTo(HashSet()) { it.path }
            _state.update { it.copy(loading = false, entries = list, selected = it.selected.filterTo(HashSet()) { p -> p in present }) }
        }
    }

    fun open(path: String) {
        _state.update {
            it.copy(
                currentPath = path, searching = false, query = "", results = emptyList(), startedInSearch = false,
                selected = emptySet(),
            )
        }
        queries.value = ""
        refresh()
    }

    /**
     * Handles one Back: clears the selection, closes search, or goes to the parent folder. False when the browser
     * should be left: already at the storage's top, or the search was the reason it opened (then Back returns to
     * the Storage page).
     */
    fun goUp(): Boolean {
        val s = _state.value
        return when {
            s.selected.isNotEmpty() -> {
                clearSelection()
                true
            }

            s.category != null -> false

            s.searching && s.startedInSearch -> false

            s.searching -> {
                closeSearch()
                true
            }

            s.currentPath == entryPath -> false

            s.currentPath != s.rootPath -> {
                open(File(s.currentPath).parent ?: s.rootPath)
                true
            }

            else -> false
        }
    }

    fun setSort(sort: BrowserSort) {
        if (_state.value.category != null) {
            // The whole list is already loaded: just reorder it instead of walking every folder again.
            _state.update { it.copy(sort = sort, entries = it.entries.sortedWith(BrowserFiles.comparator(sort))) }
        } else {
            _state.update { it.copy(sort = sort) }
            refresh()
        }
    }

    fun openSearch() = _state.update { it.copy(searching = true) }

    fun closeSearch() {
        _state.update { it.copy(searching = false, query = "", results = emptyList(), searchRunning = false) }
        queries.value = ""
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query, searchRunning = query.isNotBlank()) }
        queries.value = query
    }

    // ---- selection ----

    fun toggleSelect(path: String) = _state.update {
        it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path)
    }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    // ---- clipboard and file operations ----

    fun copySelected() = holdSelected(move = false)

    fun moveSelected() = holdSelected(move = true)

    private fun holdSelected(move: Boolean) = _state.update {
        if (it.selected.isEmpty()) it else it.copy(clipboard = BrowserClipboard(it.selected.toList(), move), selected = emptySet())
    }

    fun cancelPaste() = _state.update { it.copy(clipboard = null) }

    fun paste() {
        val s = _state.value
        val clip = s.clipboard ?: return
        val dest = File(s.currentPath)
        launchOp {
            val files = clip.paths.map(::File)
            val result = if (clip.move) ops.move(files, dest) else ops.copy(files, dest)
            _state.update { it.copy(clipboard = null) }
            result.toMessage(if (clip.move) MessageKind.Moved else MessageKind.Copied)
        }
    }

    fun deleteSelected() {
        val s = _state.value
        if (s.selected.isEmpty()) return
        val targets = s.selected.map(::File)
        launchOp {
            _state.update { it.copy(selected = emptySet()) }
            // Each item is checked against the storage it lives on (a type list spans phone, SD card and USB).
            val roots = repo.roots().map { it.path }
            targets.groupBy { t -> roots.firstOrNull { t.path.startsWith(it + File.separator) } ?: s.rootPath }
                .map { (root, group) -> ops.delete(group, File(root)) }
                .fold(OpSummary(0, 0)) { total, part -> total + part }
                .toMessage(MessageKind.Deleted)
        }
    }

    /** [onResult] gets Ok when it worked (the dialog closes) or the reason it did not (the dialog stays open). */
    fun renameSelected(newName: String, onResult: (NameResult) -> Unit) {
        val path = _state.value.selected.singleOrNull() ?: return
        viewModelScope.launch {
            val result = ops.rename(File(path), newName)
            if (result == NameResult.Ok) {
                _state.update { it.copy(selected = emptySet(), message = BrowserMessage(MessageKind.Renamed)) }
                refresh()
            }
            onResult(result)
        }
    }

    fun createFolder(name: String, onResult: (NameResult) -> Unit) {
        val parent = File(_state.value.currentPath)
        viewModelScope.launch {
            val result = ops.createFolder(parent, name)
            if (result == NameResult.Ok) {
                _state.update { it.copy(message = BrowserMessage(MessageKind.FolderCreated)) }
                refresh()
            }
            onResult(result)
        }
    }

    fun showNoApp() = _state.update { it.copy(message = BrowserMessage(MessageKind.NoApp)) }

    fun messageShown() = _state.update { it.copy(message = null) }

    /** One write operation at a time; the list refreshes when it ends. */
    private fun launchOp(block: suspend () -> BrowserMessage) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val message = try {
                block()
            } finally {
                _state.update { it.copy(busy = false) }
            }
            _state.update { it.copy(message = message) }
            refresh()
        }
    }

    private fun OpSummary.toMessage(kind: MessageKind) = BrowserMessage(kind, done, failed)

    private suspend fun runSearch(query: String) {
        if (query.isBlank()) {
            _state.update { it.copy(results = emptyList(), searchRunning = false) }
            return
        }
        val s = _state.value
        // Search opened from the Storage page covers every storage (phone, SD card, USB); inside a folder it stays there.
        val results = if (s.startedInSearch) {
            repo.roots().flatMap { repo.search(File(it.path), query) }
                .sortedWith(BrowserFiles.comparator(BrowserSort.Name))
                .take(SEARCH_LIMIT)
        } else {
            repo.search(File(s.currentPath), query)
        }
        _state.update { it.copy(results = results, searchRunning = false) }
    }
}
