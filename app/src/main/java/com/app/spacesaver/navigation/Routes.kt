package com.app.spacesaver.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.app.spacesaver.R

/** One constant per screen in docs/DESIGN_SPEC.md section 6. */
object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PERMISSION = "permission"
    const val HOME = "home"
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
    const val REVIEW = "review"
    const val RESULT = "result"
    const val APPS = "apps"
    const val APP_DETAIL = "app_detail"
    const val APP_DETAIL_ARG = "packageName"
    const val APP_DETAIL_PATTERN = "$APP_DETAIL/{$APP_DETAIL_ARG}"

    fun appDetail(packageName: String) = "$APP_DETAIL/${android.net.Uri.encode(packageName)}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val LEGAL = "legal"
}

enum class BottomTab(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    Home(Routes.HOME, R.string.tab_home, Icons.Rounded.Home),
    Clean(Routes.CLEAN, R.string.tab_clean, Icons.Rounded.CleaningServices),
    Apps(Routes.APPS, R.string.tab_apps, Icons.Rounded.Apps),
    Settings(Routes.SETTINGS, R.string.tab_settings, Icons.Rounded.Settings),
}
