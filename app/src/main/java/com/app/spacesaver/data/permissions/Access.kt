package com.app.spacesaver.data.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat
import com.app.spacesaver.data.model.MediaType

enum class MediaAccess {
    Full,

    /** Android 14+: user picked "Select photos". Only selected items can be scanned. */
    Partial,
    None,
}

/**
 * Pure permission rules, separated from Android calls so they can be unit tested.
 * [sdk] is Build.VERSION.SDK_INT.
 */
object MediaPermissionRules {
    /** Permissions to request when the user opens a feature for [types]. */
    fun permissionsToRequest(sdk: Int, types: Set<MediaType>): List<String> = buildList {
        if (sdk >= 33) {
            if (MediaType.Image in types) add(Manifest.permission.READ_MEDIA_IMAGES)
            if (MediaType.Video in types) add(Manifest.permission.READ_MEDIA_VIDEO)
            if (MediaType.Audio in types) add(Manifest.permission.READ_MEDIA_AUDIO)
            // Requested together with images/video so Android 14 can offer partial access.
            if (sdk >= 34 && (MediaType.Image in types || MediaType.Video in types)) {
                add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun accessFor(sdk: Int, type: MediaType, isGranted: (String) -> Boolean): MediaAccess = when {
        sdk < 33 ->
            if (isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)) MediaAccess.Full else MediaAccess.None
        type == MediaType.Audio ->
            if (isGranted(Manifest.permission.READ_MEDIA_AUDIO)) MediaAccess.Full else MediaAccess.None
        else -> {
            val full = if (type == MediaType.Image) Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_MEDIA_VIDEO
            when {
                isGranted(full) -> MediaAccess.Full
                sdk >= 34 && isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> MediaAccess.Partial
                else -> MediaAccess.None
            }
        }
    }
}

class AccessChecker(private val context: Context) {

    fun mediaAccess(type: MediaType): MediaAccess =
        MediaPermissionRules.accessFor(Build.VERSION.SDK_INT, type) { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun permissionsToRequest(vararg types: MediaType): Array<String> =
        MediaPermissionRules.permissionsToRequest(Build.VERSION.SDK_INT, types.toSet()).toTypedArray()

    /** Usage access is a special setting, not a runtime permission. */
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
