package com.app.spacesaver.ui.apps

import com.app.spacesaver.ads.BannerAd

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.data.model.AppInfo
import com.app.spacesaver.ui.components.AppRow
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun AppIcon(packageName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap() }
                .getOrNull()
        }
    }
    bitmap?.let { Image(it, contentDescription = null, modifier = modifier.size(40.dp)) }
}

@Composable
private fun lastUsedText(app: AppInfo): String {
    val used = app.lastUsedMillis ?: return stringResource(R.string.apps_no_usage)
    val ago = DateUtils.getRelativeTimeSpanString(used, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS)
    return stringResource(R.string.apps_last_used, ago.toString())
}

private fun openUsageAccess(context: android.content.Context) {
    context.startActivity(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/** Unused / Largest / Cache tabs. Every uninstall is confirmed by Android, never by this app alone. */
@Composable
fun AppsScreen(
    viewModel: AppsViewModel,
    onOpenApp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    // Reload on every return: usage access may have been granted, or an app uninstalled or cleaned.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text(
            stringResource(R.string.apps_title),
            Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Md).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        when (val s = state) {
            AppsState.Loading -> StateView(ViewState.Loading)
            AppsState.Error -> StateView(
                ViewState.Error(
                    stringResource(R.string.apps_error_title),
                    stringResource(R.string.apps_error_body),
                    onRetry = viewModel::load,
                ),
            )
            AppsState.NoUsageAccess -> StateView(
                ViewState.PermissionDenied(
                    stringResource(R.string.apps_no_access_title),
                    stringResource(R.string.apps_no_access_body),
                    stringResource(R.string.apps_open_settings),
                    onAction = { openUsageAccess(context) },
                ),
            )
            is AppsState.Ready -> {
                Row(
                    Modifier.padding(horizontal = Dimens.ScreenGutter),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                ) {
                    AppsTab.entries.forEach { t ->
                        FilterChip(
                            selected = tab == t,
                            onClick = { viewModel.setTab(t) },
                            label = {
                                Text(
                                    stringResource(
                                        when (t) {
                                            AppsTab.Unused -> R.string.apps_tab_unused
                                            AppsTab.Largest -> R.string.apps_tab_largest
                                            AppsTab.Cache -> R.string.apps_tab_cache
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
                Text(
                    stringResource(
                        when (tab) {
                            AppsTab.Unused -> R.string.apps_sub_unused
                            AppsTab.Largest -> R.string.apps_sub_largest
                            AppsTab.Cache -> R.string.apps_sub_cache
                        },
                    ),
                    Modifier.padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val list = s.apps.forTab(tab)
                if (list.isEmpty()) {
                    StateView(
                        ViewState.Empty(
                            stringResource(R.string.apps_empty_title),
                            stringResource(R.string.apps_empty_body),
                        ),
                    )
                } else {
                    BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter))
                    LazyColumn(Modifier.weight(1f).padding(horizontal = Dimens.ScreenGutter)) {
                        items(list, key = { it.packageName }) { app ->
                            AppRow(
                                name = app.label,
                                lastUsed = lastUsedText(app),
                                appSizeText = app.appBytes?.let { formatSize(context, it) } ?: "—",
                                cacheSizeText = stringResource(
                                    R.string.apps_cache_size,
                                    app.cacheBytes?.let { formatSize(context, it) } ?: "—",
                                ),
                                onClick = { onOpenApp(app.packageName) },
                                icon = { AppIcon(app.packageName) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Size, cache, last used, and the two actions Android allows: uninstall and open the app's settings. */
@Composable
fun AppDetailScreen(
    viewModel: AppsViewModel,
    packageName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Re-measure after returning from the uninstall dialog or the app's settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    val app = (state as? AppsState.Ready)?.apps?.firstOrNull { it.packageName == packageName }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(app?.label ?: stringResource(R.string.apps_detail_title), onBack)
        if (app == null) {
            if (state is AppsState.Loading) {
                StateView(ViewState.Loading)
            } else {
                // Uninstalled, or the list is not available any more.
                StateView(
                    ViewState.Empty(
                        stringResource(R.string.apps_gone_title),
                        stringResource(R.string.apps_gone_body),
                    ),
                )
            }
            return@Column
        }
        Column(
            Modifier.padding(horizontal = Dimens.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Md)) {
                AppIcon(app.packageName, Modifier.size(56.dp))
                Column {
                    Text(app.label, style = MaterialTheme.typography.titleLarge)
                    Text(
                        lastUsedText(app),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            DetailLine(stringResource(R.string.apps_detail_size), app.appBytes?.let { formatSize(context, it) } ?: "—")
            DetailLine(stringResource(R.string.apps_detail_cache), app.cacheBytes?.let { formatSize(context, it) } ?: "—")
            Text(
                stringResource(R.string.apps_cache_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.Sm))
            PrimaryButton(
                stringResource(R.string.apps_open_app_settings),
                {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)),
                    )
                },
                Modifier.fillMaxWidth(),
            )
            if (!app.isSystem) {
                // Android shows its own "Do you want to uninstall this app?" dialog.
                SecondaryButton(
                    stringResource(R.string.apps_uninstall),
                    {
                        context.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)))
                    },
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
