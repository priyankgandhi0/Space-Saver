package com.app.spacesaver.ui.components

import android.os.Build
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** System thumbnail on Android 10+, otherwise (or if none exists) an icon for the media type. */
@Composable
fun MediaThumbnail(item: MediaItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, item.uri) {
        value = if (Build.VERSION.SDK_INT >= 29) {
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.loadThumbnail(item.uri, Size(320, 320), null).asImageBitmap()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        } else null
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(loaded, contentDescription = null, modifier = modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        val icon = when (item.type) {
            MediaType.Video -> Icons.Outlined.Videocam
            MediaType.Image -> Icons.Outlined.Image
            MediaType.Audio -> Icons.Outlined.MusicNote
            MediaType.Other -> Icons.Outlined.Description
        }
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
