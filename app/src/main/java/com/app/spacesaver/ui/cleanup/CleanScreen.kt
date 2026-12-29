package com.app.spacesaver.ui.cleanup

import com.app.spacesaver.ads.NativeAdCard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.R
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.ActionRow
import com.app.spacesaver.ui.components.Hairline
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.ScreenSubtitle
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** The Clean screen (opened from Home's Clean row): one row per way to find things to remove. Sizes are shown on the screens themselves. */
@Composable
fun CleanScreen(onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(stringResource(R.string.clean_title), onBack, Modifier.padding(horizontal = Dimens.Xs))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            ScreenSubtitle(stringResource(R.string.clean_subtitle))
            Column(Modifier.padding(horizontal = Dimens.ScreenGutter)) {
                ActionRow(
                    painterResource(R.drawable.ic_junk_cleaner), stringResource(R.string.card_junk),
                    onClick = { onNavigate(Routes.JUNK) }, subtitle = stringResource(R.string.card_junk_hint),
                )
                ActionRow(
                    painterResource(R.drawable.ic_large_files), stringResource(R.string.card_large_files),
                    onClick = { onNavigate(Routes.LARGE_FILES) }, subtitle = stringResource(R.string.card_large_files_hint),
                )
                ActionRow(
                    painterResource(R.drawable.ic_duplicate_media), stringResource(R.string.card_duplicates),
                    onClick = { onNavigate(Routes.DUPLICATES) }, subtitle = stringResource(R.string.card_duplicates_hint),
                )
                ActionRow(
                    painterResource(R.drawable.ic_screenshot), stringResource(R.string.card_screenshots),
                    onClick = { onNavigate(Routes.SCREENSHOTS) }, subtitle = stringResource(R.string.card_screenshots_hint),
                )
                ActionRow(
                    painterResource(R.drawable.ic_scan_a_folder), stringResource(R.string.card_folder_scan),
                    onClick = { onNavigate(Routes.FOLDER_SCAN) }, subtitle = stringResource(R.string.card_folder_scan_hint),
                )
                ActionRow(
                    painterResource(R.drawable.ic_unused_apps), stringResource(R.string.card_unused_apps),
                    onClick = { onNavigate(Routes.APPS) }, subtitle = stringResource(R.string.card_unused_apps_hint),
                )
                Hairline()
            }
            Column(Modifier.padding(horizontal = Dimens.ScreenGutter)) { NativeAdCard() }
            Spacer(Modifier.height(Dimens.Lg))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CleanScreenPreview() {
    SpaceSaverTheme { CleanScreen(onNavigate = {}, onBack = {}) }
}

@Preview(showBackground = true)
@Composable
private fun CleanScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { CleanScreen(onNavigate = {}, onBack = {}) }
}
