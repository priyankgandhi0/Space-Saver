package com.app.spacesaver.ads

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.ui.components.AppCard
import com.app.spacesaver.ui.theme.Dimens
import kotlinx.coroutines.delay

/**
 * Opt-in rewarded ad: one short video switches ads off for 30 minutes. Cleaning never needs it.
 * Shown only while a rewarded ad is loaded, or to count down the ad-free time that is left.
 *
 * The end time is saved on the phone as a clock time, so the countdown is right after the app is
 * closed and opened again.
 */
@Composable
fun AdFreeCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ready by AdsManager.rewardedReady.collectAsStateWithLifecycle()
    val until by AdsManager.adFreeUntilMs.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Tick once a second only while time is left.
    LaunchedEffect(until) {
        now = System.currentTimeMillis()
        while (now < until) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val left = until - now
    val active = left > 0
    if (!active && !ready) return
    AppCard(modifier.fillMaxWidth(), if (active) null else ({ (context as? Activity)?.let(AdsManager::showRewarded) })) {
        Column(Modifier.padding(Dimens.Lg), verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
            Text(stringResource(R.string.settings_ad_free_title), style = MaterialTheme.typography.titleMedium)
            Text(
                if (active) stringResource(R.string.ad_free_left, formatLeft(left)) else stringResource(R.string.settings_ad_free_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 27:42 style. Rounded up, so the last second reads 0:01 rather than 0:00. */
internal fun formatLeft(ms: Long): String {
    val totalSeconds = (ms + 999) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
