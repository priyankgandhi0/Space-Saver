package com.app.spacesaver.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.AppsRepository
import com.app.spacesaver.data.DocumentRepository
import com.app.spacesaver.data.MediaRepository
import com.app.spacesaver.data.StorageRepository
import com.app.spacesaver.data.model.MediaTotals
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.MediaAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

const val LARGE_FILE_MIN_BYTES = 100L * 1000 * 1000

data class CountAndSize(val count: Int, val bytes: Long)

/** Everything Home shows. Null values mean "not measured", never zero. */
data class HomeData(
    val summary: StorageSummary,
    val mediaAccess: MediaAccess,
    val media: MediaTotals?,
    val appsBytes: Long?,
    val large: CountAndSize?,
    val screenshots: CountAndSize?,
    /** Total size of documents and other files in the folders the user picked. Null if no folder is picked. */
    val documentsBytes: Long? = null,
) {
    /** Used space not explained by the measured categories. */
    val otherBytes: Long
        get() {
            val known = (media?.photosBytes ?: 0L) + (media?.videosBytes ?: 0L) +
                (media?.audioBytes ?: 0L) + (appsBytes ?: 0L) + (documentsBytes ?: 0L)
            return (summary.usedBytes - known).coerceAtLeast(0L)
        }
}

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(val data: HomeData) : HomeUiState
    data object Error : HomeUiState
}

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = StorageRepository(app)
    private val media = MediaRepository(app)
    private val documentsRepo = DocumentRepository(app)
    private val apps = AppsRepository(app)
    private val access = AccessChecker(app)

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Safe to call often (on resume, after a permission result). Cancels a running load. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            try {
                _state.value = HomeUiState.Ready(load())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep showing the previous data if we had some.
                if (_state.value !is HomeUiState.Ready) _state.value = HomeUiState.Error
            }
        }
    }

    private suspend fun load(): HomeData {
        val summary = storage.summary()
        val photos = access.mediaAccess(MediaType.Image)
        val videos = access.mediaAccess(MediaType.Video)
        val audio = access.mediaAccess(MediaType.Audio)
        val canReadAnyMedia = listOf(photos, videos, audio).any { it != MediaAccess.None }

        val totals = if (canReadAnyMedia) media.totals() else null
        val readable = buildSet {
            if (photos != MediaAccess.None) add(MediaType.Image)
            if (videos != MediaAccess.None) add(MediaType.Video)
            if (audio != MediaAccess.None) add(MediaType.Audio)
        }
        val documents = if (documentsRepo.folders().isEmpty()) emptyList() else documentsRepo.largeItems(LARGE_FILE_MIN_BYTES)
        val large = if (readable.isEmpty() && documents.isEmpty()) null else {
            val items = (if (readable.isEmpty()) emptyList() else media.largeItems(readable, LARGE_FILE_MIN_BYTES)) + documents
            CountAndSize(items.size, items.sumOf { i -> i.sizeBytes })
        }
        val shots = if (photos == MediaAccess.None) null else {
            media.screenshots().let { CountAndSize(it.size, it.sumOf { i -> i.sizeBytes }) }
        }
        val appsBytes = if (access.hasUsageAccess()) {
            apps.apps().mapNotNull { it.appBytes }.takeIf { it.isNotEmpty() }?.sum()
        } else null

        // Photos and Videos share the overall level shown to the user: partial if either is partial.
        val overall = when {
            photos == MediaAccess.Full || videos == MediaAccess.Full || audio == MediaAccess.Full -> MediaAccess.Full
            photos == MediaAccess.Partial || videos == MediaAccess.Partial -> MediaAccess.Partial
            else -> MediaAccess.None
        }
        val documentsBytes = if (documentsRepo.folders().isEmpty()) null else documentsRepo.totalBytes()
        return HomeData(summary, overall, totals, appsBytes, large, shots, documentsBytes)
    }
}
