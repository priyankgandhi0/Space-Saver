package com.app.spacesaver.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.spacesaver.MainActivity
import com.app.spacesaver.R
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.widget.ClearCacheActivity
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

private const val CHANNEL_ID = "storage_alerts"
private const val WORK_NAME = "storage_alerts_daily"

/** A daily look at storage and cache. Says something only when [AlertRules] finds a real reason. */
object StorageAlerts {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AlertWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}

class AlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = AppPreferences(context)
        if (!prefs.alertsEnabled.first() || !StorageReminder.canNotify(context)) return Result.success()

        val stats = context.getSystemService(StorageStatsManager::class.java)
        val total = stats.getTotalBytes(StorageManager.UUID_DEFAULT)
        val free = stats.getFreeBytes(StorageManager.UUID_DEFAULT)
        // Every app's cache together. Android only tells us with Usage access.
        val cache = if (!AccessChecker(context).hasUsageAccess()) {
            null
        } else {
            runCatching { stats.queryStatsForUser(StorageManager.UUID_DEFAULT, Process.myUserHandle()).cacheBytes }
                .getOrNull()
        }
        val now = System.currentTimeMillis()
        val alert = AlertRules.pick(
            free, prefs.alertFreeGb.first() ?: AlertRules.defaultFreeGb(total), cache,
            prefs.lastAlertMs(StorageAlert.AlmostFull), prefs.lastAlertMs(StorageAlert.CacheHigh), now,
        ) ?: return Result.success()

        // Android's own clear cache prompt needs Android 11 and All files access; otherwise show the app list.
        val canClear = Build.VERSION.SDK_INT >= 30 && JunkAccess.granted(context)
        val title: String
        val text: String
        val intent: Intent
        when (alert) {
            StorageAlert.AlmostFull -> {
                title = context.getString(R.string.alert_full_title)
                text = context.getString(R.string.alert_full_text, formatSize(context, free), formatSize(context, total))
                intent = open(context, Routes.HOME)
            }
            StorageAlert.CacheHigh -> {
                title = context.getString(R.string.alert_cache_title, formatSize(context, cache ?: 0L))
                text = context.getString(if (canClear) R.string.alert_cache_clear else R.string.alert_cache_review)
                intent = if (canClear) {
                    Intent(context, ClearCacheActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                } else {
                    open(context, Routes.APPS)
                }
            }
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val id = 1002 + alert.ordinal
        val tap = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(
            id,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build(),
        )
        prefs.setLastAlertMs(alert, now)
        return Result.success()
    }

    private fun open(context: Context, route: String) = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_ROUTE, route)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}
