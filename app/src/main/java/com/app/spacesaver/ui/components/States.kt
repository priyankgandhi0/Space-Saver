package com.app.spacesaver.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.R
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Loading, empty, error and permission-denied states. No ads are ever shown here. */
sealed interface ViewState {
    data object Loading : ViewState

    /** Loading that can say how far it is. [progress] is 0..1, or null if unknown. Same look as [Loading]. */
    data class Progress(val title: String, val detail: String, val progress: Float?) : ViewState
    data class Empty(val title: String, val message: String) : ViewState
    data class Error(val title: String, val message: String, val onRetry: () -> Unit) : ViewState
    data class PermissionDenied(
        val title: String,
        val message: String,
        val actionText: String,
        val onAction: () -> Unit,
    ) : ViewState
}

@Composable
fun StateView(state: ViewState, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (state) {
            ViewState.Loading -> {
                CircularProgressIndicator()
                Text(stringResource(R.string.state_loading), style = MaterialTheme.typography.bodyLarge)
            }
            is ViewState.Progress -> {
                val value = state.progress
                if (value != null) CircularProgressIndicator(progress = { value }) else CircularProgressIndicator()
                Message(state.title, state.detail)
            }
            is ViewState.Empty -> Message(state.title, state.message)
            is ViewState.Error -> {
                Message(state.title, state.message)
                SecondaryButton(stringResource(R.string.action_retry), state.onRetry)
            }
            is ViewState.PermissionDenied -> {
                Message(state.title, state.message)
                PrimaryButton(state.actionText, state.onAction)
            }
        }
    }
}

@Composable
private fun Message(title: String, message: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(
        message,
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** What, why, Allow, Not now. */
@Composable
fun PermissionCard(
    title: String,
    reason: String,
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
    allowText: String = stringResource(R.string.action_allow),
) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.Lg), verticalArrangement = Arrangement.spacedBy(Dimens.Md)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(reason, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PrimaryButton(allowText, onAllow)
            SecondaryButton(stringResource(R.string.action_not_now), onNotNow)
        }
    }
}

/**
 * Ad container. Takes no space until [loaded] is true, and carries an "Ad" label.
 * The real ad view is passed in [content] in Phase 9.
 */
@Composable
fun AdSlot(loaded: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (!loaded) return
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.Md)) {
            // Small filled "AD" badge, always visible so an ad is never mistaken for app content.
            Text(
                stringResource(R.string.ad_label).uppercase(),
                Modifier
                    .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.background,
            )
            Spacer(Modifier.height(Dimens.Xs))
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StatesPreview() {
    SpaceSaverTheme {
        PermissionCard("Photos and videos", "Needed to find large files. Nothing leaves your phone.", {}, {})
    }
}
