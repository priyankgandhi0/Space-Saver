package com.app.spacesaver.widget

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.app.spacesaver.MainActivity
import com.app.spacesaver.R
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.ThemeMode
import com.app.spacesaver.data.history.HistoryRepository
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface CacheState {
    /** Android's prompt is in front. */
    data object Asking : CacheState
    data object Clearing : CacheState
    data class Done(val freedBytes: Long) : CacheState
    data object NeedsAccess : CacheState
    data object Unsupported : CacheState
    data object Failed : CacheState
}

/**
 * Space really available on the data partition. Not `StorageStatsManager.getFreeBytes`, which already counts
 * cache as free and would show no change.
 */
private fun availableBytes(): Long = StatFs(Environment.getDataDirectory().path).availableBytes

class ClearCacheViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<CacheState>(CacheState.Asking)
    val state: StateFlow<CacheState> = _state.asStateFlow()

    fun show(state: CacheState) {
        _state.value = state
    }

    /** Called after the user allowed Android's prompt. Waits for free space to settle, then reports the change. */
    fun measure(before: Long) {
        _state.value = CacheState.Clearing
        viewModelScope.launch {
            var last = withContext(Dispatchers.IO) { availableBytes() }
            var waited = 0L
            while (waited < MAX_WAIT_MS) {
                delay(STEP_MS)
                waited += STEP_MS
                val next = withContext(Dispatchers.IO) { availableBytes() }
                val settled = next == last
                last = next
                if (settled && waited >= MIN_WAIT_MS) break
            }
            val freed = (last - before).coerceAtLeast(0L)
            if (freed > 0) {
                try {
                    HistoryRepository(app).add("Cache", 0, freed, usedTrash = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The history is a convenience; the result is still true.
                }
            }
            WidgetUpdater.refresh(app)
            _state.value = CacheState.Done(freed)
        }
    }

    private companion object {
        const val STEP_MS = 500L
        const val MIN_WAIT_MS = 2_000L
        const val MAX_WAIT_MS = 8_000L
    }
}

/** A dialog over the home screen for the Clear cache widget. It carries no ads: it looks outside the app. */
class ClearCacheActivity : ComponentActivity() {
    private val viewModel: ClearCacheViewModel by viewModels()
    private var before = 0L
    private var asked = false

    private val prompt = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.measure(before) else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        before = savedInstanceState?.getLong(KEY_BEFORE) ?: 0L
        asked = savedInstanceState?.getBoolean(KEY_ASKED) ?: false
        setContent {
            val prefs = remember { AppPreferences(applicationContext) }
            val mode by prefs.themeMode.collectAsState(initial = ThemeMode.System)
            val state by viewModel.state.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            SpaceSaverTheme(darkTheme = dark) {
                CacheDialog(
                    state = state,
                    onClose = ::finish,
                    onAllowAccess = {
                        JunkAccess.openSettings(this)
                        finish()
                    },
                    onViewDetails = { bytes ->
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .putExtra(MainActivity.EXTRA_ROUTE, Routes.cacheResult(bytes))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        )
                        finish()
                    },
                )
            }
        }
        if (!asked) ask()
    }

    private fun ask() {
        asked = true
        if (Build.VERSION.SDK_INT < 30) return viewModel.show(CacheState.Unsupported)
        if (!JunkAccess.granted(this)) return viewModel.show(CacheState.NeedsAccess)
        before = availableBytes()
        try {
            prompt.launch(Intent(StorageManager.ACTION_CLEAR_APP_CACHE))
        } catch (_: ActivityNotFoundException) {
            viewModel.show(CacheState.Failed)
        } catch (_: SecurityException) {
            viewModel.show(CacheState.Failed)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_BEFORE, before)
        outState.putBoolean(KEY_ASKED, asked)
    }

    private companion object {
        const val KEY_BEFORE = "before"
        const val KEY_ASKED = "asked"
    }
}

@Composable
private fun CacheDialog(
    state: CacheState,
    onClose: () -> Unit,
    onAllowAccess: () -> Unit,
    onViewDetails: (Long) -> Unit,
) {
    // Nothing of ours is drawn while Android's prompt is up.
    if (state == CacheState.Asking) return
    Box(Modifier.fillMaxSize().padding(Dimens.Xxxl), contentAlignment = Alignment.Center) {
        Surface(
            Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(Dimens.Xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                when (state) {
                    CacheState.Clearing -> {
                        CircularProgressIndicator(Modifier.size(96.dp), color = AppTheme.extra.accent, strokeWidth = 8.dp)
                        Message(stringResource(R.string.cache_clearing))
                    }
                    is CacheState.Done -> DoneContent(state.freedBytes, onClose, onViewDetails)
                    CacheState.NeedsAccess -> {
                        Text(stringResource(R.string.cache_needs_access_title), style = MaterialTheme.typography.titleMedium)
                        Message(stringResource(R.string.cache_needs_access_body))
                        PrimaryButton(stringResource(R.string.widgets_allow), onAllowAccess)
                        SecondaryButton(stringResource(R.string.cache_close), onClose)
                    }
                    else -> {
                        Message(
                            stringResource(
                                if (state == CacheState.Unsupported) R.string.cache_unsupported else R.string.cache_failed,
                            ),
                        )
                        PrimaryButton(stringResource(R.string.cache_close), onClose)
                    }
                }
            }
        }
    }
}

@Composable
private fun DoneContent(freedBytes: Long, onClose: () -> Unit, onViewDetails: (Long) -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = "tick")
    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(72.dp * scale), tint = AppTheme.extra.accent)
    if (freedBytes > 0) {
        Text(formatSize(androidx.compose.ui.platform.LocalContext.current, freedBytes), style = MaterialTheme.typography.displayMedium)
        Message(stringResource(R.string.cache_done_freed))
    } else {
        Message(stringResource(R.string.cache_done_nothing))
    }
    PrimaryButton(stringResource(R.string.cache_done), onClose)
    SecondaryButton(stringResource(R.string.cache_view_details), { onViewDetails(freedBytes) })
}

@Composable
private fun Message(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

@Preview
@Composable
private fun CacheDonePreview() {
    SpaceSaverTheme { CacheDialog(CacheState.Done(1_600_000_000), {}, {}, {}) }
}

@Preview
@Composable
private fun CacheDoneDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { CacheDialog(CacheState.Done(1_600_000_000), {}, {}, {}) }
}
