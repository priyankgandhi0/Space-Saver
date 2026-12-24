package com.app.spacesaver.ui.cleanup

import android.app.Application
import android.content.IntentSender
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.MediaRepository
import com.app.spacesaver.data.model.CleanupResult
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

sealed interface LargeFilesState {
    data object Loading : LargeFilesState
    data object NoAccess : LargeFilesState
    data object Error : LargeFilesState
    data class Ready(val items: List<MediaItem>) : LargeFilesState
}

/**
 * Shared by Large files, Review and Result so the selection survives moving between them.
 * Deletion goes through the system confirmation on Android 11+, and the result is built only from
 * what MediaStore reports afterwards.
 */
class CleanupViewModel(app: Application) : AndroidViewModel(app) {
    private val media = MediaRepository(app)
    private val access = AccessChecker(app)

    private val _state = MutableStateFlow<LargeFilesState>(LargeFilesState.Loading)
    val state: StateFlow<LargeFilesState> = _state.asStateFlow()

    private val _selection = MutableStateFlow(Selection())
    val selection: StateFlow<Selection> = _selection.asStateFlow()

    /** Null means all types. */
    private val _filter = MutableStateFlow<MediaType?>(null)
    val filter: StateFlow<MediaType?> = _filter.asStateFlow()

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

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val readable = buildSet {
                    if (access.mediaAccess(MediaType.Image) != MediaAccess.None) add(MediaType.Image)
                    if (access.mediaAccess(MediaType.Video) != MediaAccess.None) add(MediaType.Video)
                    if (access.mediaAccess(MediaType.Audio) != MediaAccess.None) add(MediaType.Audio)
                }
                if (readable.isEmpty()) {
                    _state.value = LargeFilesState.NoAccess
                    return@launch
                }
                val items = media.largeItems(readable, LARGE_FILE_MIN_BYTES)
                // Drop ticks for files that are gone, so the bar never counts something that no longer exists.
                val present = items.map { it.key }.toSet()
                _selection.value = Selection(_selection.value.keys.filterTo(mutableSetOf()) { it in present })
                _state.value = LargeFilesState.Ready(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value !is LargeFilesState.Ready) _state.value = LargeFilesState.Error
            }
        }
    }

    fun setFilter(type: MediaType?) {
        _filter.value = type
    }

    fun toggle(item: MediaItem) {
        _selection.value = _selection.value.toggle(item.key)
    }

    fun selectAll(items: List<MediaItem>) {
        _selection.value = _selection.value.with(items.map { it.key })
    }

    fun clear(items: List<MediaItem>) {
        _selection.value = _selection.value.without(items.map { it.key })
    }

    /** Selected items, in list order. */
    fun selectedItems(): List<MediaItem> =
        (_state.value as? LargeFilesState.Ready)?.items.orEmpty().let { _selection.value.pick(it) }

    /** Call when a new review starts, so an old result is never shown again. */
    fun beginReview() {
        _result.value = null
        _cancelled.value = false
    }

    val usesTrash: Boolean get() = Build.VERSION.SDK_INT >= 30

    /** Android 11+: the system confirmation to move the selected files to Trash. Null if nothing is selected. */
    fun trashRequest(): IntentSender? {
        if (!usesTrash) return null
        val items = selectedItems()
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
        finish(selectedItems(), usedTrash = true) { }
    }

    /** Android 10 and older. The screen must have asked the user to confirm before calling this. */
    fun deleteLegacy() {
        val items = selectedItems()
        if (items.isEmpty()) return
        _cancelled.value = false
        finish(items, usedTrash = false) { media.deleteLegacy(items) }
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
                    media.presentKeys(requested)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Could not confirm anything, so claim nothing.
                    requested.map { it.key }.toSet()
                }
                val outcome = reconcile(requested, stillPresent, usedTrash)
                val gone = outcome.removed.map { it.key }.toSet()
                (_state.value as? LargeFilesState.Ready)?.let { ready ->
                    _state.value = LargeFilesState.Ready(ready.items.filterNot { it.key in gone })
                }
                _selection.value = _selection.value.without(gone)
                _result.value = outcome
                finished.trySend(Unit)
            } finally {
                _busy.value = false
            }
        }
    }
}
