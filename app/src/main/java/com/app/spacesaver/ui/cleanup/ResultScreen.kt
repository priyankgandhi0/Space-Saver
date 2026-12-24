package com.app.spacesaver.ui.cleanup

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.spacesaver.R
import com.app.spacesaver.data.model.CleanupResult
import com.app.spacesaver.data.model.totalBytes
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.theme.Dimens

/**
 * Says only what MediaStore confirmed. On Android 11+ files go to Trash, so the text says
 * "Moved to Trash", never "Freed": space comes back when Trash is emptied.
 */
@Composable
fun ResultScreen(viewModel: CleanupViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    ResultContent(result, onDone, modifier)
}

@Composable
fun ResultContent(result: CleanupResult?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val title: String
    val body: String
    var extra: String? = null
    if (result == null) {
        title = stringResource(R.string.result_missing_title)
        body = stringResource(R.string.result_missing_body)
    } else if (result.removed.isEmpty()) {
        title = stringResource(R.string.result_title_none)
        body = stringResource(R.string.result_none_body)
    } else {
        title = stringResource(if (result.usedTrash) R.string.result_title_trashed else R.string.result_title_deleted)
        val n = result.removed.size
        body = stringResource(
            R.string.review_summary,
            pluralStringResource(R.plurals.files_count, n, n),
            Formatter.formatShortFileSize(context, result.removedBytes),
        )
        if (result.usedTrash) extra = stringResource(R.string.result_trash_note)
    }
    val failedText = result?.failed?.takeIf { it.isNotEmpty() }?.let {
        stringResource(
            R.string.result_failed,
            pluralStringResource(R.plurals.files_count, it.size, it.size),
        )
    }

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        extra?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        failedText?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        PrimaryButton(stringResource(R.string.action_done), onDone)
    }
}
