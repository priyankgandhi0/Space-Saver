package com.app.spacesaver.ui.cleanup

import com.app.spacesaver.ads.NativeAdCard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoSizeSelectActual
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.R
import com.app.spacesaver.navigation.Routes
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.app.spacesaver.ui.components.CleanupCard
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** The Clean screen (opened from Home's More tools): one card per way to find things to remove. Sizes are shown on the screens themselves. */
@Composable
fun CleanScreen(onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    ScreenHeader(stringResource(R.string.clean_title), onBack, Modifier.padding(horizontal = Dimens.Xs))
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Lg),
    ) {
        Text(
            stringResource(R.string.clean_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CleanupCard(
            Icons.Rounded.CleaningServices, stringResource(R.string.card_junk),
            stringResource(R.string.card_junk_hint), { onNavigate(Routes.JUNK) },
        )
        CleanupCard(
            Icons.Rounded.Storage, stringResource(R.string.card_large_files),
            stringResource(R.string.card_large_files_hint), { onNavigate(Routes.LARGE_FILES) },
        )
        CleanupCard(
            Icons.Rounded.ContentCopy, stringResource(R.string.card_duplicates),
            stringResource(R.string.card_duplicates_hint), { onNavigate(Routes.DUPLICATES) },
        )
        CleanupCard(
            Icons.Rounded.PhotoSizeSelectActual, stringResource(R.string.card_screenshots),
            stringResource(R.string.card_screenshots_hint), { onNavigate(Routes.SCREENSHOTS) },
        )
        CleanupCard(
            Icons.Rounded.FolderOpen, stringResource(R.string.card_folder_scan),
            stringResource(R.string.card_folder_scan_hint), { onNavigate(Routes.FOLDER_SCAN) },
        )
        NativeAdCard()
        Spacer(Modifier.height(Dimens.Lg))
    }
    }
}

@Preview(showBackground = true)
@Composable
private fun CleanScreenPreview() {
    SpaceSaverTheme { CleanScreen(onNavigate = {}, onBack = {}) }
}
