package com.app.spacesaver.ui.settings

import com.app.spacesaver.ui.components.bleedIntoGutter
import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.ads.AdFreeCard
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.ThemeMode
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SelectCircle
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = AppPreferences(app)

    val theme: StateFlow<ThemeMode> = prefs.themeMode.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.System
    )

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }
}

/** Opened from the gear on Home. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLegal: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenReminders: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    // The ad-related pieces are passed in as slots so the content itself stays previewable.
    val privacyRequired by AdsManager.privacyOptionsRequired.collectAsStateWithLifecycle()
    SettingsContent(
        theme = theme,
        onBack = onBack,
        onOpenHistory = onOpenHistory,
        onOpenLegal = onOpenLegal,
        onOpenWidgets = onOpenWidgets,
        onOpenReminders = onOpenReminders,
        onThemeSelect = { viewModel.setTheme(it) },
        languageRow = if (Build.VERSION.SDK_INT >= 33) ({ LanguageRow() }) else null,
        adFreeCard = { AdFreeCard() },
        // Required by Google's consent rules; shown only where the consent form says so.
        showAdPrivacy = privacyRequired,
        onOpenAdPrivacy = { (context as? Activity)?.let(AdsManager::showPrivacyOptions) },
    )
}

@Composable
private fun SettingsContent(
    theme: ThemeMode,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLegal: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenReminders: () -> Unit,
    onThemeSelect: (ThemeMode) -> Unit,
    languageRow: (@Composable () -> Unit)?,
    adFreeCard: @Composable () -> Unit,
    showAdPrivacy: Boolean,
    onOpenAdPrivacy: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenHeader(
            stringResource(R.string.settings_title),
            onBack,
            Modifier.padding(horizontal = Dimens.Xs),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(Modifier.padding(horizontal = Dimens.ScreenGutter)) {
                SectionLabel(R.string.settings_section_appearance)
                val themes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark)
                SegmentedRow(
                    label = stringResource(R.string.settings_theme),
                    options = themes.map {
                        stringResource(
                            when (it) {
                                ThemeMode.System -> R.string.settings_theme_system_short
                                ThemeMode.Light -> R.string.settings_theme_light
                                ThemeMode.Dark -> R.string.settings_theme_dark
                            },
                        )
                    },
                    selectedIndex = themes.indexOf(theme).coerceAtLeast(0),
                    onSelect = { onThemeSelect(themes[it]) },
                )
                languageRow?.invoke()

                SectionLabel(R.string.widgets_section_tools)
                LinkRow(R.string.reminders_title, onOpenReminders)
                LinkRow(R.string.widgets_settings_row, onOpenWidgets)
                Spacer(Modifier.height(Dimens.Md))
                adFreeCard()

                SectionLabel(R.string.settings_section_more)
                LinkRow(R.string.settings_history, onOpenHistory)
                LinkRow(R.string.settings_legal, onOpenLegal)
                if (showAdPrivacy) LinkRow(R.string.settings_ad_privacy, onOpenAdPrivacy)
                Spacer(Modifier.height(Dimens.Xl))
            }
        }
    }
}

/** Per-app language (Android 13+). Changing it restarts the activity; older Android follows the system language. */
@SuppressLint("NewApi")
@Composable
private fun LanguageRow() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(LocaleManager::class.java) }
    var current by remember {
        mutableStateOf(manager.applicationLocales.takeIf { !it.isEmpty }?.get(0)?.language)
    }
    // Language names are shown in their own language so they can always be found.
    val tags = listOf<String?>(null, "en", "hi", "gu")
    val names =
        listOf(stringResource(R.string.settings_language_system), "English", "हिन्दी", "ગુજરાતી")
    val selectedIndex = tags.indexOf(current).coerceAtLeast(0)
    PickerRow(
        label = stringResource(R.string.settings_section_language),
        options = names,
        selectedIndex = selectedIndex,
        onSelect = { index ->
            val tag = tags[index]
            current = tag
            manager.applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        },
    )
}

@Composable
private fun SectionLabel(text: Int) {
    Kicker(stringResource(text), Modifier.padding(top = Dimens.Xl, bottom = Dimens.Sm))
}

/** Label with all options in one switch under it; the chosen one is filled. For a few short choices. */
@Composable
private fun SegmentedRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Text(label, Modifier.padding(top = Dimens.Md), style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = Dimens.Sm, bottom = Dimens.Md)
                .clip(RoundedCornerShape(14.dp))
                .background(scheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .then(if (selected) Modifier.background(scheme.primary) else Modifier)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) })
                        .padding(horizontal = Dimens.Xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Label, the current choice and an arrow; tapping opens a dialog with every option as a radio row.
 * The list can grow (more languages later) without changing the layout of the screen.
 */
@Composable
private fun PickerRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .bleedIntoGutter()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { open = true }
                .padding(horizontal = Dimens.ScreenGutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
        ) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(
                options.getOrElse(selectedIndex) { "" },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                painterResource(R.drawable.ic_back), null,
                Modifier
                    .size(20.dp)
                    .rotate(180f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    label, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEachIndexed { index, option ->
                        val selected = index == selectedIndex
                        if (index > 0) Hairline()
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .selectable(selected = selected, role = Role.RadioButton) {
                                    open = false
                                    onSelect(index)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                option,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                            SelectCircle(selected)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) {
                    Text(stringResource(R.string.action_cancel), color = AppTheme.extra.accent)
                }
            },
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SettingsScreenPreview() {
    SpaceSaverTheme { SettingsPreviewContent(ThemeMode.System) }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SettingsScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { SettingsPreviewContent(ThemeMode.Dark) }
}

@Composable
private fun SettingsPreviewContent(theme: ThemeMode) {
    SettingsContent(
        theme = theme,
        onBack = {},
        onOpenHistory = {},
        onOpenLegal = {},
        onOpenWidgets = {},
        onOpenReminders = {},
        onThemeSelect = {},
        languageRow = null,
        adFreeCard = {},
        showAdPrivacy = true,
        onOpenAdPrivacy = {},
    )
}

@Composable
private fun LinkRow(label: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .bleedIntoGutter()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Dimens.ScreenGutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(label),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            Icon(
                painterResource(R.drawable.ic_back), contentDescription = null,
                Modifier
                    .size(20.dp)
                    .rotate(degrees = 180F),
            )
        }
    }
}
