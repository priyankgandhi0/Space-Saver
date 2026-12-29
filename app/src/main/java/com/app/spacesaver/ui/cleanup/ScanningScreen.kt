package com.app.spacesaver.ui.cleanup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.app.spacesaver.R
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/**
 * Shown while a long scan runs. [progress] is files checked and the total, or null while the total is not known yet.
 * The percentage and the counts are the real numbers from the scan; Cancel stops it without touching any file.
 */
@Composable
fun ScanningScreen(
    title: String,
    body: String,
    progress: Pair<Int, Int>?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val done = progress?.first ?: 0
    val total = progress?.second ?: 0
    val fraction = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null
    Column(
        modifier
            .fillMaxSize()
            .padding(Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            if (fraction != null) {
                CircularProgressIndicator(progress = { fraction }, modifier = Modifier.size(120.dp), strokeWidth = 8.dp)
                Text(
                    stringResource(R.string.scanning_percent, (fraction * 100).toInt()),
                    style = MaterialTheme.typography.headlineSmall,
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.size(120.dp), strokeWidth = 8.dp)
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (total > 0) {
            Text(
                pluralStringResource(R.plurals.dup_scanning_progress, total, done, total),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            body,
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        SecondaryButton(stringResource(R.string.action_cancel), onCancel)
    }
}

@Preview(showBackground = true)
@Composable
private fun ScanningPreview() {
    SpaceSaverTheme {
        ScanningScreen("Looking for duplicates", "Only files with exactly the same content count.", 120 to 480, {})
    }
}
