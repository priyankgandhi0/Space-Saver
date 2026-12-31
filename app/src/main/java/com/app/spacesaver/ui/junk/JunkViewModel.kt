package com.app.spacesaver.ui.junk

import android.app.Application
import android.os.Environment
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.JunkDeleteResult
import com.app.spacesaver.data.JunkEntry
import com.app.spacesaver.data.JunkKind
import com.app.spacesaver.data.JunkScan
import com.app.spacesaver.data.JunkScanner
import com.app.spacesaver.data.history.HistoryRepository
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.widget.JunkCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface JunkState {
    /** Nothing scanned yet. */
    data object Intro : JunkState

    /** [checked] files and folders looked at and [foundBytes] of junk found so far: the real running numbers. */
    data class Scanning(val checked: Int, val foundBytes: Long) : JunkState

    /** [fullScan] is false when only this app's own cache could be scanned (no storage access). */
    data class Ready(val scan: JunkScan, val selected: Set<JunkKind>, val fullScan: Boolean) : JunkState {
        val selectedBytes: Long get() = scan.categories.filter { it.kind in selected }.sumOf { it.bytes }
        val selectedCount: Int get() = scan.categories.filter { it.kind in selected }.sumOf { it.count }
    }

    /** [freedBytes] so far, out of [totalBytes] that was selected. */
    data class Cleaning(val totalBytes: Long, val freedBytes: Long) : JunkState

    data class Done(val result: JunkDeleteResult) : JunkState
    data object Error : JunkState
}

/**
 * Drives the junk cleaner: scan, choose, clean. Only the Cache group starts ticked (it is rebuilt by apps
 * and Gallery on its own); the user ticks anything else. Files are deleted for good, so the screen asks first.
 * The numbers shown are the scanner's real counts; the minimum durations below only keep the animation from
 * flashing by when the scan or clean is very quick.
 */
class JunkViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<JunkState>(JunkState.Intro)
    val state: StateFlow<JunkState> = _state.asStateFlow()

    private val _hasAccess = MutableStateFlow(JunkAccess.granted(app))

    /** True when the app may walk shared storage. */
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    private var job: Job? = null

    /** Call when the screen comes back to the front: the user may have changed the access in Settings. */
    fun refreshAccess() {
        _hasAccess.value = JunkAccess.granted(app)
    }

    private fun newScanner(): JunkScanner {
        val roots = if (JunkAccess.granted(app)) listOf(Environment.getExternalStorageDirectory()) else emptyList()
        return JunkScanner(roots, listOfNotNull(app.cacheDir, app.externalCacheDir))
    }

    fun startScan() {
        if (_state.value is JunkState.Scanning || _state.value is JunkState.Cleaning) return
        refreshAccess()
        _state.value = JunkState.Scanning(0, 0)
        val full = _hasAccess.value
        job = viewModelScope.launch {
            try {
                val started = SystemClock.elapsedRealtime()
                val scan = withContext(Dispatchers.IO) {
                    val running = coroutineContext[Job]
                    newScanner().scan(
                        isCancelled = { running?.isActive == false },
                        onProgress = { checked, found -> _state.value = JunkState.Scanning(checked, found) },
                    )
                }
                JunkCache.save(app, scan.totalBytes)
                holdAtLeast(started, MIN_SCAN_MS)
                _state.value = JunkState.Ready(scan, setOf(JunkKind.Cache), full)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = JunkState.Error
            }
        }
    }

    fun cancelScan() {
        job?.cancel()
        _state.value = JunkState.Intro
    }

    fun toggle(kind: JunkKind) {
        val s = _state.value as? JunkState.Ready ?: return
        _state.value = s.copy(selected = if (kind in s.selected) s.selected - kind else s.selected + kind)
    }

    fun clean() {
        val s = _state.value as? JunkState.Ready ?: return
        val entries: List<JunkEntry> = s.scan.categories.filter { it.kind in s.selected }.flatMap { it.entries }
        if (entries.isEmpty()) return
        val total = s.selectedBytes
        _state.value = JunkState.Cleaning(total, 0)
        job = viewModelScope.launch {
            try {
                val started = SystemClock.elapsedRealtime()
                val result = withContext(Dispatchers.IO) {
                    val running = coroutineContext[Job]
                    newScanner().delete(
                        entries,
                        isCancelled = { running?.isActive == false },
                        onProgress = { freed, _ -> _state.value = JunkState.Cleaning(total, freed) },
                    )
                }
                holdAtLeast(started, MIN_CLEAN_MS)
                // Only what was really deleted is recorded and shown.
                try {
                    HistoryRepository(app).add("Junk", result.deleted, result.freedBytes, usedTrash = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The history is a convenience; failing to save it must not hide that the cleanup worked.
                }
                JunkCache.save(app, (s.scan.totalBytes - result.freedBytes).coerceAtLeast(0L))
                _state.value = JunkState.Done(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = JunkState.Error
            }
        }
    }

    /** Back to the start, e.g. to scan again after cleaning. */
    fun reset() {
        job?.cancel()
        _state.value = JunkState.Intro
    }

    private suspend fun holdAtLeast(startedAt: Long, minMs: Long) {
        val left = minMs - (SystemClock.elapsedRealtime() - startedAt)
        if (left > 0) delay(left)
    }

    private companion object {
        const val MIN_SCAN_MS = 2_200L
        const val MIN_CLEAN_MS = 1_800L
    }
}
