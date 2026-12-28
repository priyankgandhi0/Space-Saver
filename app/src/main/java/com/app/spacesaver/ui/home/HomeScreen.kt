package com.app.spacesaver.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import com.app.spacesaver.ui.components.CategorySegment
import com.app.spacesaver.ui.components.CleanupCard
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
            Text(
                stringResource(R.string.home_title),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium
            )
            BannerAd()

            // Storage card: big used size, one stacked bar and a row per category. Only real measurements.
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
                            extra.chartVideos
                        ) { onNavigate(Routes.categoryDetail("videos")) })
                    add(
                        CategorySegment(
                            stringResource(R.string.category_photos),
                            size(m.photosBytes),
                            m.photosBytes,
                            extra.chartPhotos
                        ) { onNavigate(Routes.categoryDetail("photos")) })
                    add(
                        CategorySegment(
                            stringResource(R.string.category_audio),
                            size(m.audioBytes),
                            m.audioBytes,
                            extra.chartAudio
                        ) { onNavigate(Routes.categoryDetail("audio")) })
                }
                data.documentsBytes?.let {
                    add(
                        CategorySegment(
                            stringResource(R.string.category_documents),
                            size(it),
                            it,
                            extra.chartDocuments
                        ) { onNavigate(Routes.categoryDetail("documents")) })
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
            StorageCard(
                usedText = size(data.summary.usedBytes),
                totalText = size(data.summary.totalBytes),
                freeText = size(data.summary.freeBytes),
                segments = segments,
            )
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

            Text(
                stringResource(R.string.home_section_free_up),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = Dimens.Sm),
            )

            val needsAccess = stringResource(R.string.card_needs_access)
            CleanupCard(
                icon = Icons.Rounded.CleaningServices,
                title = stringResource(R.string.card_junk),
                sizeText = stringResource(R.string.card_junk_hint),
                onClick = { onNavigate(Routes.JUNK) },
            )
            CleanupCard(
                icon = Icons.Rounded.Storage,
                title = stringResource(R.string.card_large_files),
                sizeText = when {
                    data.large == null -> needsAccess
                    data.large.count == 0 -> stringResource(R.string.card_large_files_empty)
                    else -> stringResource(
                        R.string.card_large_files_value,
                        data.large.count,
                        size(data.large.bytes)
                    )
                },
                onClick = { onNavigate(Routes.LARGE_FILES) },
            )
            CleanupCard(
                icon = Icons.Rounded.ContentCopy,
                title = stringResource(R.string.card_duplicates),
                sizeText = stringResource(R.string.card_duplicates_hint),
                onClick = { onNavigate(Routes.DUPLICATES) },
            )

            Text(
                stringResource(R.string.home_section_tools),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = Dimens.Sm),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.Xl)) {
                ToolButton(
                    Icons.Rounded.AutoAwesome,
                    stringResource(R.string.tab_clean)
                ) { onNavigate(Routes.CLEAN) }
                ToolButton(
                    Icons.Rounded.FolderOpen,
                    stringResource(R.string.card_folder_scan)
                ) { onNavigate(Routes.FOLDER_SCAN) }
                ToolButton(
                    Icons.Rounded.Apps,
                    stringResource(R.string.card_unused_apps)
                ) { onNavigate(Routes.APPS) }
            }
            NativeAdCard()
            AdFreeCard()
            Spacer(Modifier.height(Dimens.Xxl))
        }
    }
}

private val CardStart = Color(0xFF1E1B4B)
private val CardEnd = Color(0xFF3730A3)
private val CardMuted = Color(0xFFC7D2FE)

/** Dark card with the used size, a stacked bar and one row per category (tap a row that has a detail screen). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageCard(
    usedText: String,
    totalText: String,
    freeText: String,
    segments: List<CategorySegment>
) {
    val total = segments.sumOf { it.bytes }.coerceAtLeast(1L)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(CardStart, CardEnd)))
            .padding(Dimens.Xl),
        verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
    ) {
        Text(
            stringResource(R.string.home_storage_used),
            style = MaterialTheme.typography.labelLarge,
            color = CardMuted
        )
        Text(usedText, style = MaterialTheme.typography.displayMedium, color = Color.White)
        Text(
            stringResource(R.string.home_card_total_free, totalText, freeText),
            style = MaterialTheme.typography.bodyMedium,
            color = CardMuted,
        )
        Row(
            Modifier
                .padding(top = Dimens.Md)
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.15f)),
        ) {
            segments.filter { it.bytes > 0 }.forEach { s ->
                Box(Modifier
                    .weight(s.bytes.toFloat() / total)
                    .fillMaxHeight()
                    .background(s.color))
            }
        }
        // Items flow and wrap by their own width: dot, then "Name · size". Tappable ones show an arrow.
        FlowRow(
            Modifier
                .padding(top = Dimens.Md)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Lg),
            verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
        ) {
            segments.forEach { s ->
                Row(
                    Modifier
                        .clip(MaterialTheme.shapes.small)
                        .then(if (s.onClick != null) Modifier.clickable(onClick = s.onClick) else Modifier)
                        .padding(vertical = Dimens.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Sm),
                ) {
                    Box(Modifier
                        .size(10.dp)
                        .background(s.color, CircleShape))
                    Text(
                        "${s.label} · ${s.sizeText}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    // The arrow marks items that open a detail screen.
                    if (s.onClick != null) Icon(
                        Icons.Rounded.ChevronRight,
                        null,
                        Modifier.size(16.dp),
                        tint = CardMuted
                    )
                }
            }
        }
    }
}

/** Small round icon with a label, for the secondary tools. */
@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .widthIn(min = 72.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(Dimens.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Xs),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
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
