package com.app.spacesaver.ui.storage

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.BrowserCategory
import com.app.spacesaver.data.BrowserEntry
import com.app.spacesaver.data.BrowserRepository
import com.app.spacesaver.data.BrowserOps
import com.app.spacesaver.data.BrowserSort
import com.app.spacesaver.data.NameResult
import com.app.spacesaver.data.OpSummary
import com.app.spacesaver.data.DocumentRepository
import com.app.spacesaver.data.StorageLocation
import com.app.spacesaver.data.MediaRepository
import com.app.spacesaver.data.StorageRepository
import com.app.spacesaver.data.model.MediaTotals
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.data.permissions.MediaAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import kotlinx.coroutines.launch

/** Everything the Storage page shows. Null values mean "not measured", never zero. */
data class StorageData(
    val summary: StorageSummary,
    val media: MediaTotals?,
    /** Documents and other files on shared storage. Null without All files access. */
    val documentsBytes: Long?,
    /** The phone's own storage first, then any SD card or USB drive. */
    val locations: List<StorageLocation> = emptyList(),
    /** The newest few files, for the Recent list. Empty without All files access. */
    val recent: List<BrowserEntry> = emptyList(),
) {
    /** Used space not explained by the measured categories (apps, system files, anything unmeasured). */
    val otherBytes: Long
        get() {
            val known = (media?.photosBytes ?: 0L) + (media?.videosBytes ?: 0L) +
                (media?.audioBytes ?: 0L) + (documentsBytes ?: 0L)
            return (summary.usedBytes - known).coerceAtLeast(0L)
        }
}

sealed interface StorageUiState {
    data object Loading : StorageUiState
    data class Ready(val data: StorageData) : StorageUiState
    data object Error : StorageUiState
}

class StorageViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = StorageRepository(app)
    private val media = MediaRepository(app)
    private val documents = DocumentRepository(app)
    private val browser = BrowserRepository(app)
    private val access = AccessChecker(app)

    private val _state = MutableStateFlow<StorageUiState>(StorageUiState.Loading)
    val state: StateFlow<StorageUiState> = _state.asStateFlow()

    private var job: Job? = null
    private val ops = BrowserOps()

    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    /** Paths of the ticked Recent files. Empty means normal browsing. */
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()

    private val _message = MutableStateFlow<BrowserMessage?>(null)
    val message: StateFlow<BrowserMessage?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun toggleSelect(path: String) = _selected.update { if (path in it) it - path else it + path }

    fun clearSelection() = _selected.update { emptySet() }

    fun showNoApp() {
        _message.value = BrowserMessage(MessageKind.NoApp)
    }

    fun messageShown() {
        _message.value = null
    }

    fun deleteSelected() {
        if (_busy.value) return
        val targets = _selected.value.map(::File)
        if (targets.isEmpty()) return
        _busy.value = true
        _selected.value = emptySet()
        viewModelScope.launch {
            try {
                // Each file is checked against the storage it lives on.
                val roots = browser.roots().map { it.path }
                val byRoot = targets.groupBy { t -> roots.firstOrNull { t.path.startsWith(it + File.separator) } }
                var total = OpSummary(0, 0)
                for ((root, group) in byRoot) {
                    total += if (root == null) OpSummary(0, group.size) else ops.delete(group, File(root))
                }
                _message.value = BrowserMessage(MessageKind.Deleted, total.done, total.failed)
            } finally {
                _busy.value = false
            }
            refresh()
        }
    }

    /** [onResult] gets Ok when it worked (the dialog closes) or the reason it did not (the dialog stays open). */
    fun renameSelected(newName: String, onResult: (NameResult) -> Unit) {
        val path = _selected.value.singleOrNull() ?: return
        viewModelScope.launch {
            val result = ops.rename(File(path), newName)
            if (result == NameResult.Ok) {
                _selected.value = emptySet()
                _message.value = BrowserMessage(MessageKind.Renamed)
                refresh()
            }
            onResult(result)
        }
    }

    /** Safe to call often (on resume, after a permission result). Cancels a running load. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            try {
                val data = load()
                // Forget ticks for files that are gone (deleted, moved, renamed).
                val present = data.recent.mapTo(HashSet()) { it.path }
                _selected.update { it.filterTo(HashSet()) { p -> p in present } }
                _state.value = StorageUiState.Ready(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep showing the previous data if we had some.
                if (_state.value !is StorageUiState.Ready) _state.value = StorageUiState.Error
            }
        }
    }

    private suspend fun load(): StorageData {
        val summary = storage.summary()
        val canReadAnyMedia = listOf(MediaType.Image, MediaType.Video, MediaType.Audio)
            .any { access.mediaAccess(it) != MediaAccess.None }
        val totals = if (canReadAnyMedia) media.totals() else null
        val documentsBytes = if (documents.hasAccess()) documents.totalBytes() else null
        // The phone's own storage uses the same figures as the big number (the whole device), so the page never
        // shows two different totals. An SD card or USB drive uses its own.
        val locations = browser.locations().map { if (it.root.isPrimary) it.copy(summary = summary) else it }
        val recent = if (JunkAccess.granted(getApplication())) {
            browser.byCategory(BrowserCategory.Recent, BrowserSort.Date).take(RECENT_COUNT)
        } else {
            emptyList()
        }
        return StorageData(summary, totals, documentsBytes, locations, recent)
    }

    private companion object {
        const val RECENT_COUNT = 5
    }
}
