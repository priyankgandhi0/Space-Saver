package com.app.spacesaver.ui.home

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
import com.app.spacesaver.ui.components.CategoryBar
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
 */
@Composable
fun HomeContent(data: HomeData, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    fun size(bytes: Long): String = formatSize(context, bytes)
    val extra = AppTheme.extra
    val noAccess = data.mediaAccess == MediaAccess.None

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier
            .widthIn(max = Dimens.ContentMaxWidth)
            .weight(1f)) {
            HomeTopBar(onOpenSettings = { onNavigate(Routes.SETTINGS) })
            BannerAd(Modifier.padding(horizontal = Dimens.ScreenGutter))

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(Dimens.Md),
            ) {
                Spacer(Modifier.height(Dimens.Xs))
                // Storage hero: big used size, total and free, one thin bar. Only real measurements.
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
                    Kicker(stringResource(R.string.home_storage_used))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
                    ) {
                        HeroNumber(size(data.summary.usedBytes), Modifier.weight(1f, fill = false))
                        Spacer(Modifier.weight(1f))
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
                        add(
                            CategorySegment(
                                stringResource(R.string.category_apps),
                                size(it),
                                it,
                                extra.chartApps
                            )
                        )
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
                    add(
                        CategorySegment(
                            stringResource(otherLabel),
                            size(data.otherBytes),
                            data.otherBytes,
                            extra.chartOther
                        )
                    )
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

                Column(Modifier.padding(top = Dimens.Sm)) {
                    val needsAccess = stringResource(R.string.card_needs_access)
                    ActionRow(
                        painterResource(R.drawable.ic_junk_cleaner),
                        stringResource(R.string.card_junk),
                        onClick = { onNavigate(Routes.JUNK) },
                        subtitle = stringResource(R.string.card_junk_hint),
                    )
                    ActionRow(
                        painterResource(R.drawable.ic_large_files),
                        stringResource(R.string.card_large_files),
                        onClick = { onNavigate(Routes.LARGE_FILES) },
                        subtitle = when {
                            data.large == null -> needsAccess
                            data.large.count == 0 -> stringResource(R.string.card_large_files_empty)
                            else -> pluralStringResource(
                                R.plurals.card_large_files_value,
                                data.large.count,
                                data.large.count,
                                size(data.large.bytes)
                            )
                        },
                    )
                    ActionRow(
                        painterResource(R.drawable.ic_duplicate_media),
                        stringResource(R.string.card_duplicates),
                        onClick = { onNavigate(Routes.DUPLICATES) },
                        subtitle = stringResource(R.string.card_duplicates_hint),
                    )
                    ActionRow(
                        painterResource(R.drawable.ic_unused_apps),
                        stringResource(R.string.card_unused_apps),
                        onClick = { onNavigate(Routes.APPS) },
                        subtitle = stringResource(R.string.card_unused_apps_hint),
                    )
                    ActionRow(
                        painterResource(R.drawable.ic_scan_a_folder),
                        stringResource(R.string.card_folder_scan),
                        onClick = { onNavigate(Routes.FOLDER_SCAN) },
                        subtitle = stringResource(R.string.card_folder_scan_hint),
                    )
                    ActionRow(
                        painterResource(R.drawable.ic_clean), stringResource(R.string.tab_clean),
                        onClick = { onNavigate(Routes.CLEAN) },
                        subtitle = stringResource(R.string.card_clean_hint),
                    )
                }
                NativeAdCard()
                AdFreeCard()
                Spacer(Modifier.height(Dimens.Xl))
            }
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
