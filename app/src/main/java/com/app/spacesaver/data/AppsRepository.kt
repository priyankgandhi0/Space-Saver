package com.app.spacesaver.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import android.os.storage.StorageManager
import com.app.spacesaver.data.model.AppInfo
import com.app.spacesaver.data.permissions.AccessChecker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Launchable apps with sizes and last-used time.
 * Sizes and last-used need Usage access; without it those fields are null, never guessed.
 */
class AppsRepository(
    private val context: Context,
    private val access: AccessChecker = AccessChecker(context),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val pm: PackageManager = context.packageManager

    suspend fun apps(): List<AppInfo> = withContext(io) {
        val usageAccess = access.hasUsageAccess()
        val lastUsed = if (usageAccess) lastUsedByPackage() else emptyMap()
        val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val user = Process.myUserHandle()

        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { info ->
                val sizes = if (usageAccess) {
                    runCatching { stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, info.packageName, user) }
                        .getOrNull()
                } else null
                AppInfo(
                    packageName = info.packageName,
                    label = info.loadLabel(pm).toString(),
                    isSystem = info.isSystemApp(),
                    lastUsedMillis = lastUsed[info.packageName],
                    appBytes = sizes?.let { it.appBytes + it.dataBytes - it.cacheBytes },
                    cacheBytes = sizes?.cacheBytes,
                )
            }
    }

    /** Apps that are safe to suggest for uninstall: system apps are always hidden. */
    suspend fun uninstallCandidates(): List<AppInfo> = apps().filterNot { it.isSystem }

    /** Latest use per package over the past year. Missing or zero means no usage recorded. */
    private fun lastUsedByPackage(): Map<String, Long> {
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - TimeUnit.DAYS.toMillis(365)
        return manager.queryUsageStats(UsageStatsManager.INTERVAL_YEARLY, start, end)
            .orEmpty()
            .filter { it.lastTimeUsed > 0L }
            .groupBy { it.packageName }
            .mapValues { (_, list) -> list.maxOf { it.lastTimeUsed } }
    }

    private fun ApplicationInfo.isSystemApp(): Boolean {
        val system = flags and ApplicationInfo.FLAG_SYSTEM != 0
        val updatedSystem = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        return system || updatedSystem
    }
}
