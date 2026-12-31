package com.app.spacesaver.ui.reminders

import com.app.spacesaver.ui.components.bleedIntoGutter
import android.Manifest
import android.app.Application
import android.app.usage.StorageStatsManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.reminder.AlertRules
import com.app.spacesaver.reminder.StorageAlerts
import com.app.spacesaver.reminder.StorageReminder
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class RemindersViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val stats = application.getSystemService(StorageStatsManager::class.java)
    val totalBytes: Long = stats.getTotalBytes(StorageManager.UUID_DEFAULT)

    fun freeBytes(): Long = stats.getFreeBytes(StorageManager.UUID_DEFAULT)

    val alerts: StateFlow<Boolean> =
        prefs.alertsEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val weekly: StateFlow<Boolean> =
        prefs.reminderEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Null until the user moves the slider; the default for this phone is used then. */
    val freeLimitGb: StateFlow<Int?> =
        prefs.alertFreeGb.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setAlerts(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAlertsEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled) StorageAlerts.schedule(app) else StorageAlerts.cancel(app)
        }
    }

    fun setWeekly(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setReminderEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled) StorageReminder.schedule(app) else StorageReminder.cancel(app)
        }
    }

    fun setFreeLimitGb(gb: Int) {
        viewModelScope.launch { prefs.setAlertFreeGb(gb) }
    }
}

@Composable
fun RemindersScreen(onBack: () -> Unit, viewModel: RemindersViewModel = viewModel()) {
    val context = LocalContext.current
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val weekly by viewModel.weekly.collectAsStateWithLifecycle()
    val saved by viewModel.freeLimitGb.collectAsStateWithLifecycle()
    var canNotify by remember { mutableStateOf(StorageReminder.canNotify(context)) }
    var usageAccess by remember { mutableStateOf(AccessChecker(context).hasUsageAccess()) }
    var freeBytes by remember { mutableStateOf(viewModel.freeBytes()) }
    // The user may change the permission or Usage access in Android settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canNotify = StorageReminder.canNotify(context)
        usageAccess = AccessChecker(context).hasUsageAccess()
        freeBytes = viewModel.freeBytes()
    }

    // Which switch asked for the notification permission.
    var askedForAlerts by remember { mutableStateOf(false) }
    val askNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            canNotify = granted
            // Turn it on only if notifications are allowed; otherwise nothing could ever be shown.
            if (granted) {
                if (askedForAlerts) viewModel.setAlerts(true) else viewModel.setWeekly(true)
            }
        }
    fun change(forAlerts: Boolean, want: Boolean) {
        val set = if (forAlerts) viewModel::setAlerts else viewModel::setWeekly
        if (!want || canNotify) {
            set(want)
        } else if (Build.VERSION.SDK_INT >= 33) {
            askedForAlerts = forAlerts
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val maxGb = AlertRules.maxFreeGb(viewModel.totalBytes)
    RemindersContent(
        alertsOn = alerts && canNotify,
        weeklyOn = weekly && canNotify,
        blocked = (alerts || weekly) && !canNotify,
        needsUsageAccess = alerts && canNotify && !usageAccess,
        limitGb = (saved ?: AlertRules.defaultFreeGb(viewModel.totalBytes)).coerceIn(1, maxGb),
        maxGb = maxGb,
        freeText = formatSize(context, freeBytes),
        onBack = onBack,
        onAlertsChange = { change(true, it) },
        onWeeklyChange = { change(false, it) },
        onLimitChange = viewModel::setFreeLimitGb,
        // Passed in as a slot so the content itself stays previewable.
        adCard = { NativeAdCard() },
        onAllowUsageAccess = {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )
}

@Composable
private fun RemindersContent(
    alertsOn: Boolean,
    weeklyOn: Boolean,
    blocked: Boolean,
    needsUsageAccess: Boolean,
    limitGb: Int,
    maxGb: Int,
    freeText: String,
    onBack: () -> Unit,
    onAlertsChange: (Boolean) -> Unit,
    onWeeklyChange: (Boolean) -> Unit,
    onLimitChange: (Int) -> Unit,
    onAllowUsageAccess: () -> Unit,
    adCard: @Composable () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader(stringResource(R.string.reminders_title), onBack, Modifier.padding(horizontal = Dimens.Xs))
        Column(
            Modifier
                .widthIn(max = Dimens.ContentMaxWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenGutter),
        ) {
            SwitchRow(R.string.settings_alerts, R.string.settings_alerts_hint, alertsOn, onAlertsChange)
            FreeLimitSlider(limitGb, maxGb, alertsOn, onLimitChange)
            Text(
                stringResource(R.string.widget_free, freeText) ,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (needsUsageAccess) {
                TextButton(onClick = onAllowUsageAccess) {
                    Text(stringResource(R.string.settings_alerts_usage), color = AppTheme.extra.accent)
                }
            }
            Hairline(Modifier.padding(top = Dimens.Md))
            SwitchRow(R.string.settings_reminder, R.string.settings_reminder_hint, weeklyOn, onWeeklyChange)
            if (blocked) {
                Text(
                    stringResource(R.string.settings_reminder_blocked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            // Well below the switches, so it is not tapped by accident.
            Spacer(Modifier.height(Dimens.Xl))
            adCard()
            Spacer(Modifier.height(Dimens.Xl))
        }
    }
}

/** Label and switch; the whole row is the switch, so the tap area is large. */
@Composable
private fun SwitchRow(title: Int, hint: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .bleedIntoGutter()
            .heightIn(min = Dimens.MinTouchTarget)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The row handles the click, so the switch itself must not.
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AppTheme.extra.accent,
                checkedBorderColor = AppTheme.extra.accent,
                // Default off-state colours vanish against the dark background.
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
    }
}

/** Whole GB steps. Saved when the finger lifts, not on every step of a drag. */
@Composable
private fun FreeLimitSlider(limitGb: Int, maxGb: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    var value by remember(limitGb) { mutableFloatStateOf(limitGb.toFloat()) }
    val label = stringResource(R.string.reminders_free_below)
    val shown = stringResource(R.string.reminders_gb, value.roundToInt())
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            shown,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) AppTheme.extra.accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Slider(
        value = value,
        onValueChange = { value = it.roundToInt().toFloat() },
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = shown
        },
        enabled = enabled,
        onValueChangeFinished = { onChange(value.roundToInt()) },
        valueRange = 1f..maxGb.toFloat(),
        // No tick marks on a large phone, where there would be hundreds.
        steps = if (maxGb <= 16) (maxGb - 2).coerceAtLeast(0) else 0,
        colors = SliderDefaults.colors(thumbColor = AppTheme.extra.accent, activeTrackColor = AppTheme.extra.accent),
    )
    Row(Modifier.fillMaxWidth().padding(bottom = Dimens.Xs), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(1, maxGb).forEach {
            Text(
                stringResource(R.string.reminders_gb, it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RemindersPreview() {
    SpaceSaverTheme { RemindersContent(true, false, false, true, 2, 8, "4.1 GB", {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun RemindersDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { RemindersContent(false, false, false, false, 2, 8, "4.1 GB", {}, {}, {}, {}, {}) }
}
