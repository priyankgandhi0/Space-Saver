package com.app.spacesaver.ui.home

import com.app.spacesaver.ui.components.formatSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoSizeSelectActual
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.spacesaver.R
import com.app.spacesaver.data.model.MediaTotals
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.data.permissions.MediaAccess
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.AppCard
import com.app.spacesaver.ui.components.CategoryBar
import com.app.spacesaver.ui.components.CategorySegment
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.ui.components.CleanupCard
import com.app.spacesaver.ui.components.PartialAccessBanner
import com.app.spacesaver.ui.components.PermissionCard
import com.app.spacesaver.ui.components.StateView
import com.app.spacesaver.ui.components.StorageRing
import com.app.spacesaver.ui.components.ViewState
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

@Composable
fun HomeContent(data: HomeData, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    fun size(bytes: Long): String = formatSize(context, bytes)
    val extra = AppTheme.extra
    val noAccess = data.mediaAccess == MediaAccess.None

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = Dimens.ContentMaxWidth),
            verticalArrangement = Arrangement.spacedBy(Dimens.Lg),
        ) {
            Spacer(Modifier.height(Dimens.Lg))
            Text(stringResource(R.string.home_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

            // Hero card: ring and plain-language status.
            AppCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(extra.heroStart, extra.heroEnd)))
                        .padding(Dimens.Xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.Lg),
                ) {
                    StorageRing(
                        fraction = data.summary.usedFraction,
                        usedText = size(data.summary.usedBytes),
                        totalText = size(data.summary.totalBytes),
                        trackColor = extra.onHero.copy(alpha = 0.22f),
                        progressColor = extra.onHero,
                        textColor = extra.onHero,
                    )
                    val percent = (data.summary.usedFraction * 100).toInt()
                    Text(
                        stringResource(R.string.home_storage_percent, percent),
                        style = MaterialTheme.typography.titleLarge,
                        color = extra.onHero,
                    )
                    Text(
                        stringResource(R.string.home_free_space, size(data.summary.freeBytes)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = extra.onHero.copy(alpha = 0.85f),
                    )
                }
            }

            // Biggest real opportunity, like Files by Google's suggestion cards. Only when it exists.
            data.large?.takeIf { it.count > 0 }?.let { large ->
                AppCard(Modifier.fillMaxWidth(), onClick = { onNavigate(Routes.LARGE_FILES) }) {
                    Row(
                        Modifier.padding(Dimens.Lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Md),
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .background(extra.accent.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.AutoAwesome, null, tint = extra.accent) }
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.suggestion_title, size(large.bytes)),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.suggestion_body, large.count),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Category breakdown, only from real measurements.
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Dimens.Lg)) {
                    val segments = buildList {
                        data.appsBytes?.let {
                            add(CategorySegment(stringResource(R.string.category_apps), size(it), it, extra.chartApps))
                        }
                        data.media?.let { m ->
                            add(CategorySegment(stringResource(R.string.category_videos), size(m.videosBytes), m.videosBytes, extra.chartVideos) { onNavigate(Routes.categoryDetail("videos")) })
                            add(CategorySegment(stringResource(R.string.category_photos), size(m.photosBytes), m.photosBytes, extra.chartPhotos) { onNavigate(Routes.categoryDetail("photos")) })
                            add(CategorySegment(stringResource(R.string.category_audio), size(m.audioBytes), m.audioBytes, extra.chartAudio) { onNavigate(Routes.categoryDetail("audio")) })
                        }
                        data.documentsBytes?.let {
                            add(CategorySegment(stringResource(R.string.category_documents), size(it), it, extra.chartDocuments) { onNavigate(Routes.categoryDetail("documents")) })
                        }
                        // "Other" only means something once other categories are measured.
                        val otherLabel = when {
                            data.media == null && data.appsBytes == null -> R.string.category_used
                            data.appsBytes == null -> R.string.category_other_unmeasured_apps
                            else -> R.string.category_other
                        }
                        add(CategorySegment(stringResource(otherLabel), size(data.otherBytes), data.otherBytes, extra.chartOther))
                    }.filter { it.bytes > 0L } // No empty "0 B" entries.
                    CategoryBar(segments)
                    // Checks photos and videos itself. Not gated on the overall level above, which reads Full
                    // as soon as audio alone is fully allowed, even when photos are partial.
                    PartialAccessBanner(Modifier.padding(top = Dimens.Md))
                }
            }

            var permissionCardDismissed by rememberSaveable { mutableStateOf(false) }
            if (noAccess && !permissionCardDismissed) {
                PermissionCard(
                    title = stringResource(R.string.home_permission_title),
                    reason = stringResource(R.string.home_permission_body),
                    onAllow = { onNavigate(Routes.PERMISSION) },
                    onNotNow = { permissionCardDismissed = true },
                )
            }

            Text(
                stringResource(R.string.home_section_free_up),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = Dimens.Sm),
            )

            val needsAccess = stringResource(R.string.card_needs_access)
            CleanupCard(
                icon = Icons.Rounded.Storage,
                title = stringResource(R.string.card_large_files),
                sizeText = when {
                    data.large == null -> needsAccess
                    data.large.count == 0 -> stringResource(R.string.card_large_files_empty)
                    else -> stringResource(R.string.card_large_files_value, data.large.count, size(data.large.bytes))
                },
                onClick = { onNavigate(Routes.LARGE_FILES) },
            )
            CleanupCard(
                icon = Icons.Rounded.ContentCopy,
                title = stringResource(R.string.card_duplicates),
                sizeText = stringResource(R.string.card_duplicates_hint),
                onClick = { onNavigate(Routes.DUPLICATES) },
            )
            CleanupCard(
                icon = Icons.Rounded.PhotoSizeSelectActual,
                title = stringResource(R.string.card_screenshots),
                sizeText = when {
                    data.screenshots == null -> needsAccess
                    data.screenshots.count == 0 -> stringResource(R.string.card_screenshots_empty)
                    else -> stringResource(R.string.card_screenshots_value, data.screenshots.count, size(data.screenshots.bytes))
                },
                onClick = { onNavigate(Routes.SCREENSHOTS) },
            )
            CleanupCard(
                icon = Icons.Rounded.FolderOpen,
                title = stringResource(R.string.card_folder_scan),
                sizeText = stringResource(R.string.card_folder_scan_hint),
                onClick = { onNavigate(Routes.FOLDER_SCAN) },
            )
            CleanupCard(
                icon = Icons.Rounded.Apps,
                title = stringResource(R.string.card_unused_apps),
                sizeText = stringResource(R.string.card_unused_apps_hint),
                onClick = { onNavigate(Routes.APPS) },
            )
            NativeAdCard()
            Spacer(Modifier.height(Dimens.Xxl))
        }
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun HomePreview() {
    SpaceSaverTheme {
        HomeContent(
            HomeData(
                summary = StorageSummary(128_000_000_000, 49_000_000_000),
                mediaAccess = MediaAccess.Full,
                media = MediaTotals(15_000_000_000, 20_000_000_000, 4_000_000_000),
                appsBytes = 30_000_000_000,
                large = CountAndSize(14, 8_400_000_000),
                screenshots = CountAndSize(312, 640_000_000),
            ),
            onNavigate = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun HomeNoAccessPreview() {
    SpaceSaverTheme(darkTheme = true) {
        HomeContent(
            HomeData(StorageSummary(128_000_000_000, 49_000_000_000), MediaAccess.None, null, null, null, null),
            onNavigate = {},
        )
    }
}
