package com.app.spacesaver.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.app.spacesaver.R
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.MediaAccess
import com.app.spacesaver.ui.theme.Dimens

/** [isPartial] is true on Android 14+ when the user allowed only some photos or videos. */
class PartialAccess(val isPartial: Boolean, val selectMore: () -> Unit)

/**
 * Tracks partial photo access and gives a way to ask Android to show its photo picker again. Access is re-checked on
 * resume and after the picker closes; the screen's own resume handling reloads its list.
 */
@Composable
fun rememberPartialAccess(): PartialAccess {
    val context = LocalContext.current
    val access = remember { AccessChecker(context) }
    fun isPartial() = listOf(MediaType.Image, MediaType.Video).any { access.mediaAccess(it) == MediaAccess.Partial }
    var partial by remember { mutableStateOf(isPartial()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { partial = isPartial() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        partial = isPartial()
    }
    return PartialAccess(partial) { picker.launch(access.permissionsToRequest(MediaType.Image, MediaType.Video)) }
}

/** Note plus a "Select more photos" button. Shows nothing unless access is partial. Used on Home. */
@Composable
fun PartialAccessBanner(modifier: Modifier = Modifier) {
    val partial = rememberPartialAccess()
    if (!partial.isPartial) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
        Text(
            stringResource(R.string.home_partial_access_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // TextButton has 12 dp of side padding; shift it left so the text lines up with the note above.
        TextButton(onClick = partial.selectMore, modifier = Modifier.offset(x = -Dimens.Md)) {
            Text(stringResource(R.string.action_select_more_photos))
        }
    }
}

/** Icon button for a screen's top bar. Shows nothing unless access is partial. */
@Composable
fun SelectMorePhotosAction() {
    val partial = rememberPartialAccess()
    if (!partial.isPartial) return
    IconButton(onClick = partial.selectMore) {
        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = stringResource(R.string.action_select_more_photos))
    }
}
