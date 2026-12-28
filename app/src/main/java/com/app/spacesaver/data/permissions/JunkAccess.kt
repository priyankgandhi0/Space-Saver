package com.app.spacesaver.data.permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Whether the junk cleaner may walk shared storage. Without this only the app's own cache can be cleaned.
 *
 * - Android 11+ (API 30+): "All files access" (`MANAGE_EXTERNAL_STORAGE`), granted by the user in Settings.
 * - Android 8 to 9 (API 26-28): the old storage permission.
 * - Android 10 (API 29): not available. The app targets a newer SDK, so Android 10 keeps it in scoped storage
 *   and a full scan is impossible; only the own cache is cleaned there.
 */
object JunkAccess {
    /** True when this Android version can give the app a full scan at all. */
    fun fullScanPossible(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk <= 28 || sdk >= 30

    fun granted(context: Context): Boolean = when {
        !fullScanPossible() -> false
        Build.VERSION.SDK_INT >= 30 -> Environment.isExternalStorageManager()
        else -> ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** True when access is given on a Settings screen (API 30+) rather than in a permission dialog. */
    fun usesSettingsScreen(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk >= 30

    /**
     * Opens the All files access screen for this app (API 30+). Some phones lack the per-app screen, so the
     * general list is the fallback. Returns false when neither could be opened.
     */
    fun openSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val pkg = Uri.fromParts("package", context.packageName, null)
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        )
        for (intent in intents) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // try the next one
            }
        }
        return false
    }
}
