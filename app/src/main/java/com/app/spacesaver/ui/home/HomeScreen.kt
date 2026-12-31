package com.app.spacesaver.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.ads.AdFreeCard
import com.app.spacesaver.ads.BannerAd
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.data.model.MediaTotals
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.data.permissions.MediaAccess
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.ActionRow
import com.app.spacesaver.ui.components.BoxTile
import com.app.spacesaver.ui.components.CategoryBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Widgets
import com.app.spacesaver.ui.components.CategorySegment
import com.app.spacesaver.ui.components.HeroNumber
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.PartialAccessBanner
import com.app.spacesaver.ui.components.PermissionCard
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.ViewState
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.AppTheme
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** [onNavigate] receives a route; the nav host decides whether a permission screen comes first. */
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Re-measure when returning from permission or settings screens.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    when (val s = state) {
        HomeUiState.Loading -> StateView(ViewState.Loading, modifier)
        HomeUiState.Error -> StateView(
            ViewState.Error(
                stringResource(R.string.home_error_title),
                stringResource(R.string.home_error_body),
                onRetry = viewModel::refresh,
            ),
            modifier,
        )

        is HomeUiState.Ready -> HomeContent(s.data, onNavigate, modifier)
    }
}

/**
 * Title and the Settings gear stay at the top with the banner under them; the rest scrolls. The native ad and the
 * Ad-free card are the last items of the scroll, below all real content.
 *
 * In landscape (wider than tall) the storage summary sits on the left and the six tools in two columns on the
 * right, so they fit the short screen without scrolling; the native ad and Ad-free card follow underneath.
 */
@Composable
fun HomeContent(data: HomeData, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier
                    .widthIn(max = if (landscape) LandscapeContentMaxWidth else Dimens.ContentMaxWidth)
                    .weight(1f),
            ) {
                HomeTopBar(onOpenSettings = { onNavigate(Routes.SETTINGS) })
        
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Dimens.ScreenGutter),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Md),
                ) {
                    BannerAd()
            Spacer(Modifier.height(Dimens.Xs))
                    if (landscape) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.Xl)) {
                            StorageSection(data, onNavigate, landscape = true, Modifier.weight(1f))
                            Column(Modifier.weight(1.4f)) {
                                ToolsSection(data, onNavigate, columns = 2)
                                WidgetsSection(onNavigate)
                            }
                        }
                    } else {
                        StorageSection(data, onNavigate, landscape = false)
                        ToolsSection(data, onNavigate, columns = 1, Modifier.padding(top = Dimens.Sm))
                        WidgetsSection(onNavigate)
                    }
                    NativeAdCard()
                    AdFreeCard()
                    Spacer(Modifier.height(Dimens.Xl))
                }
            }
        }
    }
}

private val LandscapeContentMaxWidth = 960.dp

/**
 * Storage hero: big used size, total and free, one thin bar with its legend, then the access notes. Only real
 * measurements. [landscape] uses a smaller number so the block stays short.
 */
@Composable
private fun StorageSection(
    data: HomeData,
    onNavigate: (String) -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    fun size(bytes: Long): String = formatSize(context, bytes)
    val extra = AppTheme.extra
    val noAccess = data.mediaAccess == MediaAccess.None

    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Md)) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
            Kicker(stringResource(R.string.home_storage_used))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                // The number takes all the room the chip leaves, so the chip sits at the right edge.
                HeroNumber(
                    size(data.summary.usedBytes),
                    Modifier.weight(1f),
                    numberStyle = if (landscape) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
                )
                BrowseChip(onClick = { onNavigate(Routes.STORAGE) }, Modifier.padding(bottom = Dimens.Sm))
            }
            Text(
                stringResource(
                    R.string.home_card_total_free,
                    size(data.summary.totalBytes),
                    size(data.summary.freeBytes),
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val segments = buildList {
            data.appsBytes?.let {
                add(CategorySegment(stringResource(R.string.category_apps), size(it), it, extra.chartApps))
            }
            data.media?.let { m ->
                add(
                    CategorySegment(
                        stringResource(R.string.category_videos),
                        size(m.videosBytes),
                        m.videosBytes,
                        extra.chartVideos,
                    ) { onNavigate(Routes.categoryDetail("videos")) },
                )
                add(
                    CategorySegment(
                        stringResource(R.string.category_photos),
                        size(m.photosBytes),
                        m.photosBytes,
                        extra.chartPhotos,
                    ) { onNavigate(Routes.categoryDetail("photos")) },
                )
                add(
                    CategorySegment(
                        stringResource(R.string.category_audio),
                        size(m.audioBytes),
                        m.audioBytes,
                        extra.chartAudio,
                    ) { onNavigate(Routes.categoryDetail("audio")) },
                )
            }
            data.documentsBytes?.let {
                add(
                    CategorySegment(
                        stringResource(R.string.category_documents),
                        size(it),
                        it,
                        extra.chartDocuments,
                    ) { onNavigate(Routes.categoryDetail("documents")) },
                )
            }
            // "Other" only means something once other categories are measured.
            val otherLabel = when {
                data.media == null && data.appsBytes == null -> R.string.category_used
                data.appsBytes == null -> R.string.category_other_unmeasured_apps
                else -> R.string.category_other
            }
            add(CategorySegment(stringResource(otherLabel), size(data.otherBytes), data.otherBytes, extra.chartOther))
        }.filter { it.bytes > 0L } // No empty "0 B" entries.
        CategoryBar(segments, freeBytes = data.summary.freeBytes)
        // Checks photos and videos itself. Not gated on the overall level, which reads Full
        // as soon as audio alone is fully allowed, even when photos are partial.
        PartialAccessBanner()

        var permissionCardDismissed by rememberSaveable { mutableStateOf(false) }
        if (noAccess && !permissionCardDismissed) {
            PermissionCard(
                title = stringResource(R.string.home_permission_title),
                reason = stringResource(R.string.home_permission_body),
                onAllow = { onNavigate(Routes.PERMISSION) },
                onNotNow = { permissionCardDismissed = true },
            )
        }
    }
}

private class Tool(@DrawableRes val icon: Int, val title: String, val subtitle: String, val route: String)

/** The six tools: one column of rows in portrait, [columns] = 2 fills row by row across two columns. */
@Composable
private fun ToolsSection(
    data: HomeData,
    onNavigate: (String) -> Unit,
    columns: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val needsAccess = stringResource(R.string.card_needs_access)
    val large = data.large
    val tools = listOf(
        Tool(R.drawable.ic_junk_cleaner, stringResource(R.string.card_junk), stringResource(R.string.card_junk_hint), Routes.JUNK),
        Tool(
            R.drawable.ic_large_files,
            stringResource(R.string.card_large_files),
            when {
                large == null -> needsAccess
                large.count == 0 -> stringResource(R.string.card_large_files_empty)
                else -> pluralStringResource(
                    R.plurals.card_large_files_value,
                    large.count,
                    large.count,
                    formatSize(context, large.bytes),
                )
            },
            Routes.LARGE_FILES,
        ),
        Tool(R.drawable.ic_duplicate_media, stringResource(R.string.card_duplicates), stringResource(R.string.card_duplicates_hint), Routes.DUPLICATES),
        Tool(R.drawable.ic_unused_apps, stringResource(R.string.card_unused_apps), stringResource(R.string.card_unused_apps_hint), Routes.APPS),
        Tool(R.drawable.ic_scan_a_folder, stringResource(R.string.card_folder_scan), stringResource(R.string.card_folder_scan_hint), Routes.FOLDER_SCAN),
        Tool(R.drawable.ic_clean, stringResource(R.string.tab_clean), stringResource(R.string.card_clean_hint), Routes.CLEAN),
    )
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.Lg)) {
        repeat(columns) { column ->
            Column(Modifier.weight(1f)) {
                tools.filterIndexed { index, _ -> index % columns == column }.forEach { tool ->
                    ActionRow(
                        painterResource(tool.icon),
                        tool.title,
                        onClick = { onNavigate(tool.route) },
                        subtitle = tool.subtitle,
                        // Side by side in landscape: every row the same height, subtitles capped at two lines.
                        minHeight = if (columns > 1) 76.dp else 64.dp,
                        subtitleMaxLines = if (columns > 1) 2 else Int.MAX_VALUE,
                        edgeToEdge = columns == 1,
                    )
                }
            }
        }
    }
}

/** "Tools" under the list: boxes like the categories on the Storage screen. */
@Composable
private fun WidgetsSection(onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = Dimens.Sm)) {
        Kicker(stringResource(R.string.widgets_section_tools), Modifier.padding(bottom = Dimens.Md))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.Md)) {
            BoxTile(Icons.Outlined.Notifications, stringResource(R.string.reminders_title), { onNavigate(Routes.REMINDERS) }, Modifier.weight(1f))
            BoxTile(Icons.Outlined.Widgets, stringResource(R.string.widgets_title), { onNavigate(Routes.WIDGETS) }, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Dark pill beside the storage number that opens the Storage page (the file manager). */
@Composable
private fun BrowseChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .heightIn(min = Dimens.MinTouchTarget)
            .clip(CircleShape)
            .background(scheme.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = Dimens.Lg, end = Dimens.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Xs),
    ) {
        Text(
            stringResource(R.string.storage_browse),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onPrimary,
            maxLines = 1,
        )
        Icon(painterResource(R.drawable.ic_back), null, Modifier.size(20.dp).rotate(180f), tint = scheme.onPrimary)
    }
}

/** App name on the left, Settings gear on the right. Settings is opened from here only. */
@Composable
private fun HomeTopBar(onOpenSettings: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = Dimens.ScreenGutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            stringResource(R.string.app_name),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Box(
            Modifier
                .size(Dimens.MinTouchTarget)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button, onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_settings),
                contentDescription = stringResource(R.string.tab_settings),
                Modifier.size(22.dp),

            )
        }
    }
}

private val previewData = HomeData(
    summary = StorageSummary(128_000_000_000, 49_000_000_000),
    mediaAccess = MediaAccess.Full,
    media = MediaTotals(15_000_000_000, 20_000_000_000, 4_000_000_000),
    appsBytes = 30_000_000_000,
    large = CountAndSize(14, 8_400_000_000),
    screenshots = CountAndSize(312, 640_000_000),
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun HomePreview() {
    SpaceSaverTheme { HomeContent(previewData, onNavigate = {}) }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun HomeDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { HomeContent(previewData, onNavigate = {}) }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun HomeNoAccessPreview() {
    SpaceSaverTheme(darkTheme = true) {
        HomeContent(
            HomeData(
                StorageSummary(128_000_000_000, 49_000_000_000),
                MediaAccess.None,
                null,
                null,
                null,
                null
            ),
            onNavigate = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 360)
@Composable
private fun HomeLandscapePreview() {
    SpaceSaverTheme(darkTheme = true) { HomeContent(previewData, onNavigate = {}) }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 360)
@Composable
private fun HomeLandscapeLightPreview() {
    SpaceSaverTheme { HomeContent(previewData, onNavigate = {}) }
}
