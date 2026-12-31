package com.app.spacesaver.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.R
import com.app.spacesaver.ads.NativeAdCard
import com.app.spacesaver.ui.components.HeroNumber
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.ScreenHeader
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Opened by "View details" in the Clear cache dialog. */
@Composable
fun CacheResultScreen(freedBytes: Long, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(stringResource(R.string.cache_result_title), onDone, Modifier.padding(horizontal = Dimens.Xs))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(Dimens.Md),
        ) {
            if (freedBytes > 0) {
                HeroNumber(formatSize(LocalContext.current, freedBytes))
                Text(stringResource(R.string.cache_cleared_label), style = MaterialTheme.typography.titleMedium)
            } else {
                Text(stringResource(R.string.cache_done_nothing), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(R.string.cache_regrow_note),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NativeAdCard()
        }
        PrimaryButton(stringResource(R.string.cache_done), onDone, Modifier.padding(Dimens.ScreenGutter))
    }
}

@Preview(showBackground = true)
@Composable
private fun CacheResultPreview() {
    SpaceSaverTheme { CacheResultScreen(1_600_000_000, {}) }
}
