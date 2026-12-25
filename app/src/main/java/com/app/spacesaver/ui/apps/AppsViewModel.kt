package com.app.spacesaver.ui.apps

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.data.AppsRepository
import com.app.spacesaver.data.model.AppInfo
import com.app.spacesaver.data.permissions.AccessChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

enum class AppsTab { Unused, Largest, Cache }

sealed interface AppsState {
    data object Loading : AppsState

    /** Sizes and last-used time need Usage access, so nothing can be listed honestly without it. */
    data object NoUsageAccess : AppsState
    data object Error : AppsState
    data class Ready(val apps: List<AppInfo>) : AppsState
}

/** Apps without a recorded use for this long are listed as unused. */
val UNUSED_AFTER_MILLIS: Long = TimeUnit.DAYS.toMillis(30)

/**
 * Shared by the Apps list and App detail. Reload on resume so sizes are re-measured after the user
 * comes back from Android's uninstall or app-settings screens.
 */
class AppsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppsRepository(app)
    private val access = AccessChecker(app)

    private val _state = MutableStateFlow<AppsState>(AppsState.Loading)
    val state: StateFlow<AppsState> = _state.asStateFlow()

    private val _tab = MutableStateFlow(AppsTab.Unused)
    val tab: StateFlow<AppsTab> = _tab.asStateFlow()

    private var job: Job? = null

    fun setTab(tab: AppsTab) {
        _tab.value = tab
    }

    fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            if (!access.hasUsageAccess()) {
                _state.value = AppsState.NoUsageAccess
                return@launch
            }
            if (_state.value !is AppsState.Ready) _state.value = AppsState.Loading
            try {
                _state.value = AppsState.Ready(repo.apps())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_state.value !is AppsState.Ready) _state.value = AppsState.Error
            }
        }
    }

    fun find(packageName: String): AppInfo? =
        (_state.value as? AppsState.Ready)?.apps?.firstOrNull { it.packageName == packageName }
}

/** Apps for [tab]. System apps are never suggested for removal, so Unused leaves them out. */
fun List<AppInfo>.forTab(tab: AppsTab, now: Long = System.currentTimeMillis()): List<AppInfo> = when (tab) {
    AppsTab.Unused -> filterNot { it.isSystem }
        .filter { it.lastUsedMillis == null || now - it.lastUsedMillis >= UNUSED_AFTER_MILLIS }
        // Oldest use first; apps with no usage recorded come last because we cannot say they are unused.
        .sortedWith(compareBy<AppInfo> { it.lastUsedMillis == null }.thenBy { it.lastUsedMillis ?: 0L })
    AppsTab.Largest -> filter { it.appBytes != null }.sortedByDescending { it.appBytes }
    AppsTab.Cache -> filter { (it.cacheBytes ?: 0L) > 0L }.sortedByDescending { it.cacheBytes }
}
