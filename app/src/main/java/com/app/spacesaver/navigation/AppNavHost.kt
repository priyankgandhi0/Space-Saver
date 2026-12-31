package com.app.spacesaver.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.app.spacesaver.R
import com.app.spacesaver.data.model.MediaItem
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.app.spacesaver.ui.reminders.RemindersScreen
import com.app.spacesaver.ui.widgets.CacheResultScreen
import com.app.spacesaver.ui.widgets.WidgetsScreen
import androidx.navigation.compose.rememberNavController
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.MediaAccess
import com.app.spacesaver.ui.apps.AppDetailScreen
import com.app.spacesaver.ui.apps.AppsScreen
import com.app.spacesaver.ui.apps.AppsTab
import com.app.spacesaver.ui.apps.AppsViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.app.spacesaver.ui.cleanup.CleanScreen
import com.app.spacesaver.ui.cleanup.CleanupSource
import com.app.spacesaver.ui.cleanup.CleanupViewModel
import com.app.spacesaver.ui.cleanup.DuplicatesScreen
import com.app.spacesaver.ui.cleanup.FileListScreen
import com.app.spacesaver.ui.cleanup.ResultScreen
import com.app.spacesaver.ui.cleanup.ReviewScreen
import com.app.spacesaver.ui.home.HomeScreen
import com.app.spacesaver.ui.junk.JunkScreen
import com.app.spacesaver.ui.junk.JunkViewModel
import com.app.spacesaver.ui.onboarding.OnboardingScreen
import com.app.spacesaver.ui.onboarding.PermissionScreen
import com.app.spacesaver.ui.onboarding.SplashScreen
import com.app.spacesaver.ui.history.HistoryScreen
import com.app.spacesaver.ui.settings.LegalScreen
import com.app.spacesaver.ui.settings.SettingsScreen
import com.app.spacesaver.ui.storage.BrowserScreen
import com.app.spacesaver.ui.storage.StorageScreen
import kotlinx.coroutines.launch
import com.app.spacesaver.data.permissions.JunkAccess
import android.Manifest

/** Features that read media and so need access first. */
private val mediaRoutes = setOf(Routes.LARGE_FILES, Routes.DUPLICATES, Routes.SCREENSHOTS)

/** Screens that share the cleanup list's type filter. Leaving all of them resets it to the first tab. */
private val cleanupRoutes = setOf(
    Routes.LARGE_FILES, Routes.DUPLICATES, Routes.SCREENSHOTS, Routes.FOLDER_SCAN,
    Routes.CATEGORY_DETAIL_PATTERN, Routes.REVIEW, Routes.RESULT, Routes.PERMISSION, Routes.FILES_ACCESS,
)

@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    /** A screen asked for by a widget, opened once the app is past its start screens. */
    widgetRoute: String? = null,
    onWidgetRouteHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val access = remember { AccessChecker(context) }
    // Shared by Large files, Review and Result so the selection carries across them.
    val cleanup: CleanupViewModel = viewModel()
    // Shared by the Apps list and App detail.
    val appsViewModel: AppsViewModel = viewModel()

    // Tabs start on the first one every time a feature is opened from outside. They are only kept while moving
    // between a feature's own screens (Apps to App detail, a list to Review and back).
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val route = destination.route
            if (route != Routes.APPS && route != Routes.APP_DETAIL_PATTERN) appsViewModel.setTab(AppsTab.Unused)
            if (route !in cleanupRoutes) cleanup.setFilter(null)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    val snackbarHost = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    // Kept here so the snackbar outlives the Result screen; only what was captured at Done is restored.
    var undoItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val items = undoItems
        if (res.resultCode == Activity.RESULT_OK && items.isNotEmpty()) {
            scope.launch {
                // Count only what MediaStore lists again; never claim an unverified restore.
                val back = cleanup.countPutBack(items)
                val text = when {
                    back == null || back <= 0 -> null
                    back == items.size -> resources.getString(
                        R.string.snackbar_restored, resources.getQuantityString(R.plurals.files_count, back, back),
                    )
                    else -> resources.getQuantityString(R.plurals.snackbar_restored_partial, items.size, back, items.size)
                }
                if (text != null) snackbarHost.showSnackbar(text)
            }
        }
    }

    fun offerUndo(items: List<MediaItem>) {
        if (items.isEmpty()) return
        scope.launch {
            snackbarHost.currentSnackbarData?.dismiss()
            val label = resources.getQuantityString(R.plurals.files_count, items.size, items.size)
            val outcome = snackbarHost.showSnackbar(
                message = resources.getString(R.string.snackbar_trashed, label),
                actionLabel = resources.getString(R.string.snackbar_undo),
                duration = SnackbarDuration.Long,
            )
            if (outcome == SnackbarResult.ActionPerformed) {
                val sender = cleanup.undoRequest(items) ?: return@launch
                undoItems = items
                restoreLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
        }
    }

    fun navigate(route: String) {
        // Photos, videos and audio need media access; documents need All files access, asked on their own lists.
        val isMediaCategory = route.startsWith("${Routes.CATEGORY_DETAIL}/") && route != Routes.categoryDetail("documents")
        val needsAccess = (route in mediaRoutes || isMediaCategory) &&
            listOf(MediaType.Image, MediaType.Video, MediaType.Audio).all { access.mediaAccess(it) == MediaAccess.None }
        navController.navigateTo(if (needsAccess) Routes.PERMISSION else route)
    }

    val current = navController.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(widgetRoute, current) {
        val waiting = current == null || current == Routes.SPLASH || current == Routes.ONBOARDING || current == Routes.FILES_ACCESS
        if (widgetRoute != null && !waiting) {
            // Start from Home, so Back leads there and not to whatever was open before.
            navController.popBackStack(Routes.HOME, inclusive = false)
            if (widgetRoute != Routes.HOME) navigate(widgetRoute)
            onWidgetRouteHandled()
        }
    }

    // No bottom bar: Home opens everything. Settings opens from the gear on Home, Apps from its Unused apps row.
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.SPLASH) {
                val prefs = remember { AppPreferences(context) }
                SplashScreen()
                LaunchedEffect(Unit) {
                    val next = if (prefs.isOnboardingDone()) Routes.HOME else Routes.ONBOARDING
                    navController.navigate(next) { popUpTo(Routes.SPLASH) { inclusive = true } }
                }
            }
            composable(Routes.ONBOARDING) {
                val prefs = remember { AppPreferences(context) }
                val scope = rememberCoroutineScope()
                OnboardingScreen(onFinished = {
                    scope.launch {
                        prefs.setOnboardingDone()
                        val askFiles = JunkAccess.let { it.fullScanPossible() && !it.granted(context) }
                        navController.navigate(if (askFiles) Routes.FILES_ACCESS else Routes.HOME) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                })
            }
            composable(Routes.FILES_ACCESS) {
                val filesAccess = JunkAccess
                var closed by remember { mutableStateOf(false) }
                fun goHome() {
                    if (!closed) {
                        closed = true
                        navController.navigate(Routes.HOME) { popUpTo(Routes.FILES_ACCESS) { inclusive = true } }
                    }
                }
                // The user may have turned access on in Settings and come back.
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (filesAccess.granted(context)) goHome() }
                val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) goHome()
                }
                PermissionScreen(
                    onAllow = {
                        if (filesAccess.usesSettingsScreen()) filesAccess.openSettings(context)
                        else launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    },
                    onNotNow = { goHome() },
                    deniedBefore = false,
                    onOpenSettings = {},
                    titleRes = R.string.files_access_title,
                    bodyRes = R.string.files_access_body,
                )
            }
            composable(Routes.PERMISSION) {
                var askedOnce by rememberSaveable { mutableStateOf(false) }
                var closed by remember { mutableStateOf(false) }
                fun hasAnyAccess() = listOf(MediaType.Image, MediaType.Video, MediaType.Audio)
                    .any { access.mediaAccess(it) != MediaAccess.None }
                fun close() {
                    // Guard: the result callback and ON_RESUME can both fire; pop only once.
                    if (!closed) {
                        closed = true
                        navController.popBackStack()
                    }
                }
                // The user may have turned access on in Android settings and come back.
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (hasAnyAccess()) close() }
                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions(),
                ) {
                    // Granted (fully or partly): go back. Denied: show the settings explanation.
                    if (hasAnyAccess()) close() else askedOnce = true
                }
                PermissionScreen(
                    onAllow = {
                        launcher.launch(access.permissionsToRequest(MediaType.Image, MediaType.Video, MediaType.Audio))
                    },
                    onNotNow = { close() },
                    deniedBefore = askedOnce,
                    onOpenSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                        )
                    },
                )
            }
            composable(Routes.HOME) {
                HomeScreen(onNavigate = ::navigate)
            }
            composable(Routes.STORAGE) { StorageScreen(onNavigate = ::navigate, onBack = { navController.popBackStack() }) }
            composable(
                Routes.BROWSER_PATTERN,
                arguments = listOf(
                    navArgument(Routes.BROWSER_PATH_ARG) { type = NavType.StringType; defaultValue = "" },
                    navArgument(Routes.BROWSER_SEARCH_ARG) { type = NavType.BoolType; defaultValue = false },
                    navArgument(Routes.BROWSER_CATEGORY_ARG) { type = NavType.StringType; defaultValue = "" },
                ),
            ) { BrowserScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.CLEAN) { CleanScreen(onNavigate = ::navigate, onBack = { navController.popBackStack() }) }
            composable(Routes.JUNK) {
                // A fresh view model per visit, so the cleaner always starts from its intro.
                val junk: JunkViewModel = viewModel()
                JunkScreen(viewModel = junk, onBack = { navController.popBackStack() })
            }
            composable(Routes.LARGE_FILES) {
                FileListScreen(
                    viewModel = cleanup,
                    onBack = { navController.popBackStack() },
                    onReview = { navController.navigate(Routes.REVIEW) },
                    onAllowAccess = { navController.navigate(Routes.PERMISSION) },
                )
            }
            composable(Routes.SCREENSHOTS) {
                FileListScreen(
                    viewModel = cleanup,
                    onBack = { navController.popBackStack() },
                    onReview = { navController.navigate(Routes.REVIEW) },
                    onAllowAccess = { navController.navigate(Routes.PERMISSION) },
                    source = CleanupSource.Screenshots,
                )
            }
            composable(Routes.FOLDER_SCAN) {
                FileListScreen(
                    viewModel = cleanup,
                    onBack = { navController.popBackStack() },
                    onReview = { navController.navigate(Routes.REVIEW) },
                    onAllowAccess = { navController.navigate(Routes.PERMISSION) },
                    source = CleanupSource.FolderScan,
                )
            }
            composable(
                Routes.CATEGORY_DETAIL_PATTERN,
                arguments = listOf(navArgument(Routes.CATEGORY_ARG) { type = NavType.StringType }),
            ) { entry ->
                val category = when (entry.arguments?.getString(Routes.CATEGORY_ARG)) {
                    "videos" -> MediaType.Video
                    "audio" -> MediaType.Audio
                    "documents" -> MediaType.Other
                    else -> MediaType.Image
                }
                FileListScreen(
                    viewModel = cleanup,
                    onBack = { navController.popBackStack() },
                    onReview = { navController.navigate(Routes.REVIEW) },
                    onAllowAccess = { navController.navigate(Routes.PERMISSION) },
                    source = CleanupSource.Category,
                    category = category,
                )
            }
            composable(Routes.DUPLICATES) {
                DuplicatesScreen(
                    viewModel = cleanup,
                    onBack = { navController.popBackStack() },
                    onReview = { navController.navigate(Routes.REVIEW) },
                    onAllowAccess = { navController.navigate(Routes.PERMISSION) },
                )
            }
            composable(Routes.APPS) {
                AppsScreen(
                    viewModel = appsViewModel,
                    onOpenApp = { pkg -> navController.navigate(Routes.appDetail(pkg)) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                Routes.APP_DETAIL_PATTERN,
                arguments = listOf(navArgument(Routes.APP_DETAIL_ARG) { type = NavType.StringType }),
            ) { entry ->
                AppDetailScreen(
                    viewModel = appsViewModel,
                    packageName = entry.arguments?.getString(Routes.APP_DETAIL_ARG).orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.REVIEW) {
                ReviewScreen(
                    viewModel = cleanup,
                    onBack = { navController.popBackStack() },
                    // Back from Result should not return to a Review of files that are gone.
                    onFinished = {
                        navController.navigate(Routes.RESULT) { popUpTo(Routes.REVIEW) { inclusive = true } }
                    },
                )
            }
            composable(Routes.RESULT) {
                ResultScreen(
                    viewModel = cleanup,
                    onDone = {
                        val items = cleanup.undoItems()
                        val leave = {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                            offerUndo(items)
                        }
                        // An interstitial may play after Done, only for a completed cleanup; then we leave.
                        val activity = context as? Activity
                        val cleaned = cleanup.result.value?.removed?.isNotEmpty() == true
                        if (activity != null && cleaned) AdsManager.showInterstitialThen(activity, leave) else leave()
                    },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenLegal = { navController.navigate(Routes.LEGAL) },
                    onOpenWidgets = { navController.navigate(Routes.WIDGETS) },
                    onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                )
            }
            composable(Routes.REMINDERS) { RemindersScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.WIDGETS) { WidgetsScreen(onBack = { navController.popBackStack() }) }
            composable(
                Routes.CACHE_RESULT_PATTERN,
                arguments = listOf(navArgument(Routes.CACHE_RESULT_ARG) { type = NavType.LongType }),
            ) { entry ->
                CacheResultScreen(
                    freedBytes = entry.arguments?.getLong(Routes.CACHE_RESULT_ARG) ?: 0L,
                    onDone = { navController.popBackStack() },
                )
            }
            composable(Routes.HISTORY) { HistoryScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.LEGAL) { LegalScreen(onBack = { navController.popBackStack() }) }
        }
    }
}

private fun NavHostController.navigateTo(route: String) {
    // Single top, so a double tap on a row or the gear cannot stack the same screen twice.
    navigate(route) { launchSingleTop = true }
}
