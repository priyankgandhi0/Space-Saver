package com.app.spacesaver.navigation

import android.net.Uri


/** One constant per screen in docs/DESIGN_SPEC.md section 6. */
object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PERMISSION = "permission"
    const val HOME = "home"
    const val STORAGE = "storage"
    const val BROWSER = "browser"
    const val BROWSER_PATH_ARG = "path"
    const val BROWSER_SEARCH_ARG = "search"
    const val BROWSER_CATEGORY_ARG = "category"
    const val BROWSER_PATTERN =
        "$BROWSER?$BROWSER_PATH_ARG={$BROWSER_PATH_ARG}&$BROWSER_SEARCH_ARG={$BROWSER_SEARCH_ARG}&$BROWSER_CATEGORY_ARG={$BROWSER_CATEGORY_ARG}"

    /** The file manager, opened in the folder at [path]; [search] starts with the search field open. */
    fun browser(path: String, search: Boolean = false) =
        "$BROWSER?$BROWSER_PATH_ARG=${Uri.encode(path)}&$BROWSER_SEARCH_ARG=$search"

    /** The file manager showing every file of one type on all storages. [type] is "photos", "videos", "audio" or "documents". */
    fun browserCategory(type: String) = "$BROWSER?$BROWSER_CATEGORY_ARG=$type"
    const val CATEGORY_DETAIL = "category_detail"
    const val CATEGORY_ARG = "type"
    const val CATEGORY_DETAIL_PATTERN = "$CATEGORY_DETAIL/{$CATEGORY_ARG}"

    /** [type] is one of "photos", "videos", "audio", "documents". */
    fun categoryDetail(type: String) = "$CATEGORY_DETAIL/$type"
    const val CLEAN = "clean"
    const val LARGE_FILES = "large_files"
    const val DUPLICATES = "duplicates"
    const val SCREENSHOTS = "screenshots"
    const val FOLDER_SCAN = "folder_scan"
    const val JUNK = "junk"
    const val FILES_ACCESS = "files_access"
    const val REVIEW = "review"
    const val RESULT = "result"
    const val APPS = "apps"
    const val APP_DETAIL = "app_detail"
    const val APP_DETAIL_ARG = "packageName"
    const val APP_DETAIL_PATTERN = "$APP_DETAIL/{$APP_DETAIL_ARG}"

    fun appDetail(packageName: String) = "$APP_DETAIL/${Uri.encode(packageName)}"
    const val WIDGETS = "widgets"
    const val REMINDERS = "reminders"
    const val CACHE_RESULT = "cache_result"
    const val CACHE_RESULT_ARG = "bytes"
    const val CACHE_RESULT_PATTERN = "$CACHE_RESULT/{$CACHE_RESULT_ARG}"

    fun cacheResult(bytes: Long) = "$CACHE_RESULT/$bytes"

    /** The routes a widget or notification may open. The launcher activity is exported, so anything else is ignored. */
    fun fromOutside(route: String?): String? = route?.takeIf {
        it in setOf(HOME, STORAGE, JUNK, LARGE_FILES, DUPLICATES, APPS) || Regex("$CACHE_RESULT/\\d{1,15}").matches(it)
    }

    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val LEGAL = "legal"
}
