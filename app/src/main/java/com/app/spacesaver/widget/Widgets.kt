package com.app.spacesaver.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.annotation.StringRes
import com.app.spacesaver.R

/** Base of the six widget receivers. All drawing happens in one worker, so a broadcast stays short. */
abstract class SpaceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        WidgetUpdater.refresh(context)
    }
}

class StorageWidgetProvider : SpaceWidgetProvider()
class JunkWidgetProvider : SpaceWidgetProvider()
class CacheWidgetProvider : SpaceWidgetProvider()
class RamWidgetProvider : SpaceWidgetProvider()
class QuickWidgetProvider : SpaceWidgetProvider()
class DashboardWidgetProvider : SpaceWidgetProvider()

/** [widthDp] and [heightDp] are only used to draw the preview inside the app. */
enum class WidgetKind(
    val provider: Class<out SpaceWidgetProvider>,
    @StringRes val title: Int,
    val sizeLabel: String,
    val layout: Int,
    val widthDp: Int,
    val heightDp: Int,
) {
    Storage(StorageWidgetProvider::class.java, R.string.widget_storage_name, "2 × 2", R.layout.widget_stat, 156, 156),
    Junk(JunkWidgetProvider::class.java, R.string.widget_junk_name, "4 × 1", R.layout.widget_junk, 300, 88),
    Cache(CacheWidgetProvider::class.java, R.string.widget_cache_name, "2 × 1", R.layout.widget_cache, 180, 68),
    Ram(RamWidgetProvider::class.java, R.string.widget_ram_name, "2 × 2", R.layout.widget_stat, 156, 156),
    Quick(QuickWidgetProvider::class.java, R.string.widget_quick_name, "4 × 1", R.layout.widget_quick, 300, 76),
    Dashboard(DashboardWidgetProvider::class.java, R.string.widget_dashboard_name, "4 × 4", R.layout.widget_dashboard, 300, 310),
    ;

    fun component(context: Context) = ComponentName(context, provider)

    /** Ids of this widget on the home screen. */
    fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context).getAppWidgetIds(component(context))
}
