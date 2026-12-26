package com.app.spacesaver.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.ThemeMode
import android.app.Activity
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.reminder.StorageReminder
import com.app.spacesaver.ui.components.AppCard
import com.app.spacesaver.ui.theme.Dimens
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = AppPreferences(app)

    val theme: StateFlow<ThemeMode> =
        prefs.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.System)
    val reminder: StateFlow<Boolean> =
        prefs.reminderEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setReminder(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setReminderEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled) StorageReminder.schedule(app) else StorageReminder.cancel(app)
        }
    }
}

@Composable
fun SettingsScreen(
    onOpenHistory: () -> Unit,
    onOpenLegal: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val reminder by viewModel.reminder.collectAsStateWithLifecycle()
    var canNotify by remember { mutableStateOf(StorageReminder.canNotify(context)) }
    // The user may change the notification permission in Android settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canNotify = StorageReminder.canNotify(context) }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = granted
        // Turn the reminder on only if the user allowed notifications; otherwise nothing could ever be shown.
        if (granted) viewModel.setReminder(true)
    }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Text(stringResource(R.string.settings_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

        SectionLabel(R.string.settings_section_appearance)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = Dimens.Sm)) {
                Text(
                    stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = Dimens.Lg, vertical = Dimens.Xs),
                )
                ThemeOption(R.string.settings_theme_system, theme == ThemeMode.System) { viewModel.setTheme(ThemeMode.System) }
                ThemeOption(R.string.settings_theme_light, theme == ThemeMode.Light) { viewModel.setTheme(ThemeMode.Light) }
                ThemeOption(R.string.settings_theme_dark, theme == ThemeMode.Dark) { viewModel.setTheme(ThemeMode.Dark) }
            }
        }

        if (Build.VERSION.SDK_INT >= 33) {
            SectionLabel(R.string.settings_section_language)
            LanguagePicker()
        }

        SectionLabel(R.string.settings_section_reminders)
        AppCard(Modifier.fillMaxWidth()) {
            val on = reminder && canNotify
            Column(Modifier.padding(Dimens.Lg), verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget)
                        .toggleable(
                            value = on,
                            role = Role.Switch,
                            onValueChange = { want ->
                                if (!want) {
                                    viewModel.setReminder(false)
                                } else if (canNotify) {
                                    viewModel.setReminder(true)
                                } else if (Build.VERSION.SDK_INT >= 33) {
                                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
                ) {
                    Text(stringResource(R.string.settings_reminder), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    // The row handles the click, so the switch itself must not.
                    Switch(
                        checked = on,
                        onCheckedChange = null,
                        // Default off-state colours (outline) vanish against the dark card, so use a clearer thumb and border.
                        colors = SwitchDefaults.colors(
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
                Text(
                    stringResource(R.string.settings_reminder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (reminder && !canNotify) {
                    Text(
                        stringResource(R.string.settings_reminder_blocked),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        AdFreeRow(context)

        SectionLabel(R.string.settings_section_more)
        LinkRow(R.string.settings_history, onOpenHistory)
        LinkRow(R.string.settings_legal, onOpenLegal)
        // Required by Google's consent rules; shown only where the consent form says so.
        val privacyRequired by AdsManager.privacyOptionsRequired.collectAsStateWithLifecycle()
        if (privacyRequired) {
            LinkRow(R.string.settings_ad_privacy) { (context as? Activity)?.let(AdsManager::showPrivacyOptions) }
        }
    }
}

/**
 * Opt-in rewarded ad: one short video switches ads off for 30 minutes. Cleaning never needs it.
 * Shown only while a rewarded ad is loaded, or to say how long ads are off.
 */
@Composable
private fun AdFreeRow(context: android.content.Context) {
    val ready by AdsManager.rewardedReady.collectAsStateWithLifecycle()
    val until by AdsManager.adFreeUntilMs.collectAsStateWithLifecycle()
    val active = System.currentTimeMillis() < until
    if (!active && !ready) return
    AppCard(Modifier.fillMaxWidth(), if (active) null else ({ (context as? Activity)?.let(AdsManager::showRewarded) })) {
        Column(Modifier.padding(Dimens.Lg), verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
            Text(stringResource(R.string.settings_ad_free_title), style = MaterialTheme.typography.titleMedium)
            Text(
                if (active) {
                    stringResource(R.string.settings_ad_free_active, java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(until)))
                } else {
                    stringResource(R.string.settings_ad_free_hint)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Per-app language (Android 13+). Changing it restarts the activity; older Android follows the system language. */
@SuppressLint("NewApi")
@Composable
private fun LanguagePicker() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(LocaleManager::class.java) }
    var current by remember { mutableStateOf(manager.applicationLocales.takeIf { !it.isEmpty }?.get(0)?.language) }
    // Language names are shown in their own language so they can always be found.
    val options = listOf<Pair<String?, String>>(
        null to stringResource(R.string.settings_language_system),
        "en" to "English",
        "hi" to "हिन्दी",
        "gu" to "ગુજરાતી",
    )
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = Dimens.Sm)) {
            options.forEach { (tag, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget)
                        .selectable(selected = current == tag, role = Role.RadioButton, onClick = {
                            current = tag
                            manager.applicationLocales =
                                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
                        })
                        .padding(horizontal = Dimens.Lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
                ) {
                    RadioButton(selected = current == tag, onClick = null)
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Dimens.Sm),
    )
}

@Composable
private fun ThemeOption(label: Int, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = Dimens.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        // The row handles the click, so the radio button itself must not.
        RadioButton(selected = selected, onClick = null)
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun LinkRow(label: Int, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick) {
        Row(
            Modifier
                .heightIn(min = 64.dp)
                .padding(horizontal = Dimens.Lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
