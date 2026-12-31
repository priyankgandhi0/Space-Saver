package com.app.spacesaver.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.ThemeMode
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

private const val PERIODIC = "widgets_periodic"
private const val NOW = "widgets_now"
private const val JUNK_MAX_AGE_MS = 6 * 60 * 60 * 1000L

/** Redraws the widgets that are on the home screen. Does nothing when there are none. */
object WidgetUpdater {
    fun refresh(context: Context) {
        val manager = WorkManager.getInstance(context)
        if (WidgetKind.entries.all { it.ids(context).isEmpty() }) {
            manager.cancelUniqueWork(PERIODIC)
            return
        }
        // Periodic first: while it is pending, WorkManager does not toggle its own receivers, which would
        // otherwise send another widget update and loop.
        manager.enqueueUniquePeriodicWork(
            PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WidgetWorker>(30, TimeUnit.MINUTES).setInitialDelay(30, TimeUnit.MINUTES).build(),
        )
        manager.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<WidgetWorker>().build())
    }
}

class WidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val placed = WidgetKind.entries.associateWith { it.ids(context) }.filterValues { it.isNotEmpty() }
        if (placed.isEmpty()) return Result.success()

        val forcedDark = when (AppPreferences(context).themeMode.first()) {
            ThemeMode.System -> null
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
        val manager = AppWidgetManager.getInstance(context)
        fun draw(data: WidgetData) {
            val renderer = WidgetRenderer(context, data, forcedDark)
            placed.forEach { (kind, ids) ->
                // One by one: the same widget can be placed twice at different widths.
                ids.forEach { id ->
                    // The "min" width is the width in portrait.
                    val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                    manager.updateAppWidget(id, renderer.render(kind, width.takeIf { it > 0 } ?: kind.widthDp))
                }
            }
        }

        var data = loadWidgetData(context)
        draw(data)
        // A scan walks all of shared storage, so only when a widget shows it and the last one is old.
        val needsJunk = WidgetKind.Junk in placed || WidgetKind.Dashboard in placed
        val old = data.junk?.let { System.currentTimeMillis() - it.checkedAtMs > JUNK_MAX_AGE_MS } ?: true
        if (needsJunk && old) {
            JunkCache.scan(context)
            data = data.copy(junk = JunkCache.read(context))
            draw(data)
        }
        return Result.success()
    }
}
