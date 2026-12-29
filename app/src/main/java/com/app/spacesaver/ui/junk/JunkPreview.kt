package com.app.spacesaver.ui.junk

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.app.spacesaver.data.JunkEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import android.provider.MediaStore

private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
private val VIDEO_EXT = setOf("mp4", "mkv", "3gp", "webm", "mov")

/**
 * A small picture for one junk entry: the real preview for photos and videos, the app's own logo for
 * installers, this app's cache and chat app folders, and a plain icon for everything else.
 */
@Composable
fun JunkPreview(entry: JunkEntry, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, entry.path) {
        value = withContext(Dispatchers.IO) {
            try {
                loadPreview(context, entry)?.asImageBitmap()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }
    Box(
        modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(loaded, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val ext = entry.path.substringAfterLast('.', "").lowercase()
            val icon = when {
                entry.isDirectory -> Icons.Rounded.Folder
                ext == "apk" -> Icons.Rounded.Android
                else -> Icons.Rounded.Description
            }
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun loadPreview(context: Context, entry: JunkEntry): Bitmap? {
    val file = File(entry.path)
    val ext = entry.path.substringAfterLast('.', "").lowercase()
    return when {
        entry.isDirectory -> appIconFor(context, entry.path)
        ext == "apk" -> apkIcon(context, entry.path)
        ext in IMAGE_EXT -> decodeImage(file, 160)
        ext in VIDEO_EXT -> videoFrame(file)
        else -> null
    }
}

/** The logo of the app the folder belongs to, when that app is installed. */
private fun appIconFor(context: Context, path: String): Bitmap? {
    val own = listOfNotNull(context.cacheDir, context.externalCacheDir).any { path.startsWith(it.path) }
    val pkg = when {
        own -> context.packageName
        path.contains("com.whatsapp.w4b") || path.contains("WhatsApp Business") -> "com.whatsapp.w4b"
        path.contains("WhatsApp") || path.contains("com.whatsapp") -> "com.whatsapp"
        else -> return null
    }
    return try {
        context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
    } catch (_: Exception) {
        null
    }
}

/** The icon of the app an installer file would install. */
private fun apkIcon(context: Context, path: String): Bitmap? {
    val pm = context.packageManager
    val info = pm.getPackageArchiveInfo(path, 0)?.applicationInfo ?: return null
    info.sourceDir = path
    info.publicSourceDir = path
    return info.loadIcon(pm).toBitmap(96, 96)
}

private fun decodeImage(file: File, target: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= target && bounds.outHeight / (sample * 2) >= target) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Suppress("DEPRECATION")
private fun videoFrame(file: File): Bitmap? =
    if (Build.VERSION.SDK_INT >= 29) ThumbnailUtils.createVideoThumbnail(file, Size(160, 160), null)
    else ThumbnailUtils.createVideoThumbnail(file.path, MediaStore.Images.Thumbnails.MINI_KIND)
