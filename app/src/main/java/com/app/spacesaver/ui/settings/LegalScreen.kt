package com.app.spacesaver.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.R
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Privacy, Terms and About on one scrolling page. Text is placeholder-level until reviewed (see PROGRESS.md). */
@Composable
fun LegalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
    LegalContent(version = version, onBack = onBack)
}

@Composable
private fun LegalContent(version: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.legal_title),
            onBack = onBack,
            modifier = Modifier.padding(horizontal = Dimens.Xs),
        )
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenGutter, vertical = Dimens.Sm),
            verticalArrangement = Arrangement.spacedBy(Dimens.Sm),
        ) {
            Section(R.string.legal_privacy_heading, stringResource(R.string.legal_privacy_body))
            Section(R.string.legal_terms_heading, stringResource(R.string.legal_terms_body))
            Section(R.string.legal_about_heading, stringResource(R.string.legal_about_version, version))
            Text(
                stringResource(R.string.legal_contact),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Section(heading: Int, body: String) {
    Text(stringResource(heading), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Dimens.Sm))
    Text(body, style = MaterialTheme.typography.bodyMedium)
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LegalScreenPreview() {
    SpaceSaverTheme { LegalContent(version = "1.0.0", onBack = {}) }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LegalScreenDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { LegalContent(version = "1.0.0", onBack = {}) }
}
