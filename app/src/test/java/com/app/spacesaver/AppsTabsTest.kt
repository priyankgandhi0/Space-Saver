package com.app.spacesaver

import com.app.spacesaver.data.model.AppInfo
import com.app.spacesaver.ui.apps.AppsTab
import com.app.spacesaver.ui.apps.forTab
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class AppsTabsTest {
    private val now = 1_000_000_000_000L
    private fun days(n: Long) = TimeUnit.DAYS.toMillis(n)

    private fun app(
        pkg: String,
        system: Boolean = false,
        usedDaysAgo: Long? = null,
        size: Long? = 100,
        cache: Long? = 0,
    ) = AppInfo(pkg, pkg, system, usedDaysAgo?.let { now - days(it) }, size, cache)

    @Test
    fun unused_hidesSystemAppsAndRecentlyUsedApps() {
        val list = listOf(
            app("system", system = true, usedDaysAgo = 400),
            app("recent", usedDaysAgo = 2),
            app("old", usedDaysAgo = 90),
        )
        assertEquals(listOf("old"), list.forTab(AppsTab.Unused, now).map { it.packageName })
    }

    @Test
    fun unused_oldestFirst_andNoUsageRecordedLast() {
        val list = listOf(
            app("none"),
            app("a", usedDaysAgo = 40),
            app("b", usedDaysAgo = 200),
        )
        assertEquals(listOf("b", "a", "none"), list.forTab(AppsTab.Unused, now).map { it.packageName })
    }

    @Test
    fun largest_sortedBySize_skipsUnknownSize() {
        val list = listOf(app("small", size = 10), app("big", size = 900), app("unknown", size = null))
        assertEquals(listOf("big", "small"), list.forTab(AppsTab.Largest, now).map { it.packageName })
    }

    @Test
    fun cache_skipsEmptyCache_andSortsBiggestFirst() {
        val list = listOf(app("none", cache = 0), app("a", cache = 5), app("b", cache = 50), app("unknown", cache = null))
        assertEquals(listOf("b", "a"), list.forTab(AppsTab.Cache, now).map { it.packageName })
    }
}
