package com.zupp.gestures.ui.app

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zupp.gestures.MainActivity
import com.zupp.gestures.actions.ActionCallbacks
import com.zupp.gestures.actions.ActionExecutor
import com.zupp.gestures.actions.AppActions
import com.zupp.gestures.actions.PermissionChecker
import com.zupp.gestures.core.model.ActionRequirement
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AccentPreference
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppearanceResolver
import com.zupp.gestures.data.ConfigBackup
import com.zupp.gestures.data.DockLayout
import com.zupp.gestures.data.AppRepository
import com.zupp.gestures.data.AppSectionRepository
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.data.HomePage
import com.zupp.gestures.data.IconCacheIndex
import com.zupp.gestures.data.NotificationBadges
import com.zupp.gestures.data.QueryChoiceMemory
import com.zupp.gestures.data.AppUsageRepository
import com.zupp.gestures.data.RecentAppsRepository
import com.zupp.gestures.data.SettingsRepository
import com.zupp.gestures.data.StockLayouts
import com.zupp.gestures.data.SystemThemeMode
import com.zupp.gestures.data.ThemedIconsPreference
import com.zupp.gestures.data.ShortcutInfo
import com.zupp.gestures.data.ShortcutRepository
import com.zupp.gestures.data.WallpaperBackdrop
import com.zupp.gestures.data.WORKSPACE_CELLS
import com.zupp.gestures.data.WorkspaceRepository
import com.zupp.gestures.ui.common.displayTitle
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.drawer.AppDrawer
import com.zupp.gestures.ui.home.AppContextMenu
import com.zupp.gestures.ui.home.FolderSheet
import com.zupp.gestures.ui.home.HomeDropRegistry
import com.zupp.gestures.ui.home.HomeMenuSheet
import com.zupp.gestures.ui.home.PaneAppPickerSheet
import com.zupp.gestures.ui.home.WidgetPickerSheet
import com.zupp.gestures.ui.home.HomeScreen
import com.zupp.gestures.ui.home.HomeState
import com.zupp.gestures.ui.onboarding.OnboardingScreen
import com.zupp.gestures.ui.search.ZuppSearch
import com.zupp.gestures.ui.settings.GestureDetailScreen
import com.zupp.gestures.ui.settings.SettingsScreen
import com.zupp.gestures.ui.settings.WallpaperSheet
import com.zupp.gestures.ui.settings.pickers.DockEditorSheet
import com.zupp.gestures.ui.testpad.GesturePracticeScreen
import com.zupp.gestures.service.BankingApps
import com.zupp.gestures.ui.theme.ZuppColors
import com.zupp.gestures.widget.WidgetHostRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Restarts the launcher process after a configuration import so every repository (workspace,
 * sections, settings, usage, recents) reloads from the restored preferences.
 */
private fun restartLauncher(context: Context) {
    try {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        // Fall through to killing the process; Android restarts the home activity.
    }
    android.os.Process.killProcess(android.os.Process.myPid())
}

private enum class Screen { HOME, SETTINGS, ONBOARDING, PRACTICE }

private enum class Overlay { NONE, SEARCH }

private data class OpenFolder(val pageId: String, val folderId: String)

private data class FolderChoice(val folderId: String, val name: String, val pageIndex: Int)

private tailrec fun Context.findActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Compact home-screen hint derived from the gestures that are actually bound. */
private fun homeHint(bindings: Map<GestureId, ActionSpec>): String {
    val order = listOf(
        GestureId.SWIPE_UP,
        GestureId.PINCH_IN,
        GestureId.SWIPE_DOWN,
        GestureId.SWIPE_LEFT,
        GestureId.SWIPE_RIGHT,
        GestureId.DOUBLE_TAP,
        GestureId.TWO_FINGER_SWIPE_UP,
    )
    return order.mapNotNull { gesture ->
        bindings[gesture]?.let { "${gesture.title} → ${it.displayTitle()}" }
    }.take(2).joinToString("  ·  ")
}

private enum class WidgetStage { BIND, CONFIGURE }

private data class PendingWidget(
    val appWidgetId: Int,
    val info: AppWidgetProviderInfo,
    val pageIndex: Int,
    val stage: WidgetStage,
)

private data class DrawerDragState(val app: AppInfo)

/** Reload trigger queued through the single sequential app-list loader. */
private data class ReloadRequest(
    val full: Boolean = false,
    val packageName: String? = null,
    val removed: Boolean = false,
)

/**
 * Root of the Zupp launcher: owns navigation, overlays, permission status, the app list,
 * the home workspace, gesture feedback, routes every gesture to its bound action, and owns
 * the window wallpaper plumbing (FLAG_SHOW_WALLPAPER + transparent background on Home only)
 * for the opt-in Wallpaper backdrop.
 */
@Composable
fun AppRoot(settings: SettingsRepository) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val exportConfigLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val ok = ConfigBackup.exportTo(context, uri)
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (ok) "Configuration saved" else "Couldn't save configuration",
                )
            }
        }
    }
    val importConfigLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val ok = ConfigBackup.importFrom(context, uri)
            if (ok) {
                restartLauncher(context)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("Couldn't import: not a valid Zupp backup")
                }
            }
        }
    }

    val bindings by settings.bindings.collectAsStateWithLifecycle()
    val dockPackages by settings.dockPackages.collectAsStateWithLifecycle()
    val dockVisible by settings.dockVisible.collectAsStateWithLifecycle()
    val hapticsEnabled by settings.hapticsEnabled.collectAsStateWithLifecycle()
    val themedIconsMode by settings.themedIconsMode.collectAsStateWithLifecycle()
    var systemThemedIcons by remember { mutableStateOf(settings.systemThemedIconsEnabled()) }
    val themedIcons = AppearanceResolver.resolveThemedIconsEnabled(themedIconsMode, systemThemedIcons)
    val notificationDots by settings.notificationDots.collectAsStateWithLifecycle()
    val wallpaperEnabled by settings.wallpaperEnabled.collectAsStateWithLifecycle()
    val wallpaperDim by settings.wallpaperDim.collectAsStateWithLifecycle()
    val wallpaperWashTone by settings.wallpaperWashTone.collectAsStateWithLifecycle()
    val labelShadowStrength by settings.labelShadowStrength.collectAsStateWithLifecycle()
    val logoOnlyHome by settings.logoOnlyHome.collectAsStateWithLifecycle()
    val appThemeMode by settings.appThemeMode.collectAsStateWithLifecycle()
    val accentPreference by settings.accentPreference.collectAsStateWithLifecycle()
    val spotlightScrimPref by settings.spotlightScrim.collectAsStateWithLifecycle()
    val drawerScrimPref by settings.drawerScrim.collectAsStateWithLifecycle()
    val darkUi = ZuppColors.darkSurfaces

    val workspaceRepository = remember(context) { WorkspaceRepository.get(context.applicationContext) }
    val workspace by workspaceRepository.state.collectAsStateWithLifecycle()
    val widgetHost = remember(context) { WidgetHostRepository.get(context.applicationContext) }
    val recentRepository = remember(context) { RecentAppsRepository.get(context.applicationContext) }
    val recentKeys by recentRepository.recentKeys.collectAsStateWithLifecycle()
    val usageRepository = remember(context) { AppUsageRepository.get(context.applicationContext) }
    val appUsage by usageRepository.usage.collectAsStateWithLifecycle()
    val sectionRepository = remember(context) { AppSectionRepository.get(context.applicationContext) }
    val sectionOverrides by sectionRepository.overrides.collectAsStateWithLifecycle()
    val customSections by sectionRepository.customSections.collectAsStateWithLifecycle()
    val sectionOrder by sectionRepository.sectionOrder.collectAsStateWithLifecycle()
    val groupOrder by sectionRepository.groupOrder.collectAsStateWithLifecycle()
    val hiddenSections by sectionRepository.hiddenSections.collectAsStateWithLifecycle()
    val badgeCounts by NotificationBadges.counts.collectAsStateWithLifecycle()

    var screen by rememberSaveable {
        mutableStateOf(if (settings.onboardingComplete.value) Screen.HOME else Screen.ONBOARDING)
    }
    var onboardingFromSettings by rememberSaveable { mutableStateOf(false) }
    var onboardingPage by rememberSaveable { mutableStateOf(0) }
    var practiceFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
    var detailGestureName by rememberSaveable { mutableStateOf<String?>(null) }
    var overlay by rememberSaveable { mutableStateOf(Overlay.NONE) }
    // App Drawer is a bottom-up overlay (never a horizontal pane).
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var showDockEditor by rememberSaveable { mutableStateOf(false) }
    var showWallpaperSheet by rememberSaveable { mutableStateOf(false) }
    // Pane index, left to right: 0 = Groups, 1..pages.size = home panes (1 = Home).
    // A launcher always opens on the central Home pane.
    var pane by remember { mutableStateOf(1) }
    var showHomeMenu by remember { mutableStateOf(false) }
    var homeEditMode by remember { mutableStateOf(false) }
    var widgetPickerPage by remember { mutableStateOf<Int?>(null) }
    var appPickerPage by remember { mutableStateOf<Int?>(null) }
    var pendingWidget by remember { mutableStateOf<PendingWidget?>(null) }
    var contextMenuApp by remember { mutableStateOf<AppInfo?>(null) }
    var addToFolderApp by remember { mutableStateOf<AppInfo?>(null) }
    var openFolder by remember { mutableStateOf<OpenFolder?>(null) }
    var drawerDrag by remember { mutableStateOf<DrawerDragState?>(null) }
    val drawerDragPosition = remember { mutableStateOf(Offset.Zero) }
    var drawerFadeOut by remember { mutableStateOf(false) }
    val homeDropRegistry = remember { HomeDropRegistry() }
    val folderChoices = remember(workspace.pages) {
        workspace.pages.flatMapIndexed { index, page ->
            page.cells.filterIsInstance<HomeItem.Folder>().map { folder ->
                FolderChoice(folder.itemId, folder.name, index)
            }
        }
    }
    val settingsListState: LazyListState = rememberLazyListState()

    var isDefaultLauncher by remember { mutableStateOf(PermissionChecker.isDefaultLauncher(context)) }
    var isAccessibilityEnabled by remember { mutableStateOf(PermissionChecker.isAccessibilityEnabled(context)) }
    var isNotificationAccessGranted by remember {
        mutableStateOf(PermissionChecker.isNotificationAccessGranted(context))
    }

    // Immutable snapshot so every remember(apps) downstream sees list identity changes.
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var appsLoaded by remember { mutableStateOf(false) }
    var initialFullLoadDone by remember { mutableStateOf(false) }
    // All reload triggers go through one unbounded FIFO channel consumed sequentially below, so a
    // new trigger never cancels an in-flight load and no package event can ever be dropped
    // (unlike a dropping SharedFlow, which could lose an install/update broadcast on overflow).
    val reloadRequests = remember { Channel<ReloadRequest>(Channel.UNLIMITED) }
    val enqueueReload: (ReloadRequest) -> Unit = remember(reloadRequests) { { request ->
        reloadRequests.trySend(request)
    } }

    val appRepository = remember(context) { AppRepository(context.applicationContext) }
    val appActions = remember(context) { AppActions(context.applicationContext) }
    val shortcutRepository = remember(context) { ShortcutRepository(context.applicationContext) }
    val queryChoiceMemory = remember(context) { QueryChoiceMemory(context.applicationContext) }

    fun refreshPermissions() {
        isDefaultLauncher = PermissionChecker.isDefaultLauncher(context)
        if (!PermissionChecker.isAccessibilityEnabled(context)) {
            // Restores the service automatically when WRITE_SECURE_SETTINGS is granted (adb).
            PermissionChecker.tryAutoEnableAccessibility(context)
        }
        isAccessibilityEnabled = PermissionChecker.isAccessibilityEnabled(context)
        isNotificationAccessGranted = PermissionChecker.isNotificationAccessGranted(context)
    }

    LaunchedEffect(Unit) { refreshPermissions() }

    fun resetToHome() {
        screen = Screen.HOME
        overlay = Overlay.NONE
        drawerOpen = false
        detailGestureName = null
        showDockEditor = false
        showWallpaperSheet = false
        openFolder = null
        practiceFrom = Screen.HOME
        pane = 1
    }

    fun openDrawerOverlay() {
        detailGestureName = null
        showDockEditor = false
        openFolder = null
        screen = Screen.HOME
        overlay = Overlay.NONE
        drawerOpen = true
    }

    fun openSearchOverlay() {
        detailGestureName = null
        showDockEditor = false
        openFolder = null
        drawerOpen = false
        screen = Screen.HOME
        overlay = Overlay.SEARCH
    }

    fun openGestureBinding(gesture: GestureId) {
        overlay = Overlay.NONE
        showDockEditor = false
        openFolder = null
        screen = Screen.SETTINGS
        detailGestureName = gesture.name
    }

    // Home edit mode only applies to home panes (1..pages.size).
    LaunchedEffect(pane, workspace.pages.size) {
        if (pane == 0 || pane > workspace.pages.size) homeEditMode = false
    }

    fun changeHomeApp() {
        refreshPermissions()
        if (PermissionChecker.isDefaultLauncher(context)) {
            PermissionChecker.openHomeSettings(context)
        } else {
            PermissionChecker.requestDefaultLauncher(context)
        }
    }

    // UI-level action hooks used by ActionExecutor.
    val callbacks = remember {
        object : ActionCallbacks {
            override fun openAppDrawer() {
                openDrawerOverlay()
            }

            override fun openZuppSettings() {
                overlay = Overlay.NONE
                drawerOpen = false
                showDockEditor = false
                openFolder = null
                detailGestureName = null
                screen = Screen.SETTINGS
            }

            override fun openZuppSearch() {
                openSearchOverlay()
            }

            override fun toggleDock() {
                settings.setDockVisible(!settings.dockVisible.value)
            }
        }
    }
    val executor = remember(context) { ActionExecutor(context.applicationContext, callbacks) }

    fun notify(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = false,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    fun addBoundWidget(appWidgetId: Int, info: AppWidgetProviderInfo, pageIndex: Int) {
        val state = workspaceRepository.state.value
        val (spanX, spanY) = widgetHost.defaultSpans(info, state.cols, state.rows)
        widgetHost.updateSizeForSpans(appWidgetId, spanX, spanY, state.cols, state.rows)
        val placedPage = workspaceRepository.placeWidget(pageIndex, appWidgetId, spanX, spanY)
        if (placedPage >= 0) {
            pane = placedPage + 1
            val label = runCatching { info.loadLabel(context.packageManager).toString() }
                .getOrNull()?.takeIf { it.isNotBlank() }
            notify(if (label == null) "Widget added" else "$label added")
        } else {
            widgetHost.deleteId(appWidgetId)
            notify("Couldn't place widget: grid too small")
        }
    }

    val widgetConfigureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val pending = pendingWidget
        pendingWidget = null
        if (pending == null) return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            addBoundWidget(pending.appWidgetId, pending.info, pending.pageIndex)
        } else {
            widgetHost.deleteId(pending.appWidgetId)
        }
    }

    val widgetBindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val pending = pendingWidget
        pendingWidget = null
        if (pending == null) return@rememberLauncherForActivityResult
        if (result.resultCode != Activity.RESULT_OK) {
            widgetHost.deleteId(pending.appWidgetId)
            return@rememberLauncherForActivityResult
        }
        val configure = widgetHost.configureIntent(pending.appWidgetId, pending.info)
        if (configure != null) {
            pendingWidget = pending.copy(stage = WidgetStage.CONFIGURE)
            try {
                widgetConfigureLauncher.launch(configure)
            } catch (_: Exception) {
                pendingWidget = null
                addBoundWidget(pending.appWidgetId, pending.info, pending.pageIndex)
            }
        } else {
            addBoundWidget(pending.appWidgetId, pending.info, pending.pageIndex)
        }
    }

    fun startAddWidget(info: AppWidgetProviderInfo, pageIndex: Int) {
        val id = widgetHost.allocateId()
        if (widgetHost.tryBind(id, info)) {
            val configure = widgetHost.configureIntent(id, info)
            if (configure != null) {
                pendingWidget = PendingWidget(id, info, pageIndex, WidgetStage.CONFIGURE)
                try {
                    widgetConfigureLauncher.launch(configure)
                } catch (_: Exception) {
                    pendingWidget = null
                    addBoundWidget(id, info, pageIndex)
                }
            } else {
                addBoundWidget(id, info, pageIndex)
            }
        } else {
            pendingWidget = PendingWidget(id, info, pageIndex, WidgetStage.BIND)
            try {
                widgetBindLauncher.launch(widgetHost.bindIntent(id, info))
            } catch (_: Exception) {
                pendingWidget = null
                widgetHost.deleteId(id)
                notify("Couldn't open widget binding")
            }
        }
    }

    fun hapticTick() {
        if (hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    fun launchApp(app: AppInfo) {
        recentRepository.record(app)
        usageRepository.record(app)
        appActions.launchApp(app.packageName, app.activityName)
    }

    fun openAppDetails(app: AppInfo) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", app.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            notify("Couldn't open app info")
        }
    }

    fun uninstallApp(app: AppInfo) {
        try {
            val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            notify("Couldn't open the uninstall screen")
        }
    }

    fun launchShortcut(shortcut: ShortcutInfo) {
        hapticTick()
        // Same banking guard as launchApp: banking apps flag accessibility at startup.
        if (BankingApps.isProtectedPackage(shortcut.packageName)) {
            PermissionChecker.pauseAccessibility(context)
        }
        // A shortcut launch is a launch of the host app: feed it into usage ranking.
        apps.firstOrNull { it.packageName == shortcut.packageName }
            ?.let { usageRepository.record(it) }
        if (!appActions.launchShortcut(shortcut.packageName, shortcut.shortcutId)) {
            notify("Couldn't open ${shortcut.label}")
        }
    }

    fun webSearch(query: String) {
        try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH)
                .putExtra(android.app.SearchManager.QUERY, query)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                notify("No app available for web search")
            }
        }
    }

    fun addToHome(app: AppInfo) {
        workspaceRepository.addAppToFirstFree(app.ref)
    }

    /** Runs the action bound to [gesture] and always tells the user what happened. */
    fun executeGesture(gesture: GestureId): Boolean {
        val action = bindings[gesture]
        // Unbound gesture: skip silently (no snackbar/popover).
        if (action == null) return false
        val ok = executor.execute(action)
        // Success needs no snackbar: launching an app, opening an overlay or a system action is
        // its own visible confirmation (and a snackbar would cover the drawer/dock).
        when {
            ok -> Unit
            action.type.requirement == ActionRequirement.ACCESSIBILITY &&
                !PermissionChecker.isAccessibilityEnabled(context) ->
                notify("${action.type.title} needs Accessibility", actionLabel = "Enable") {
                    PermissionChecker.openAccessibilitySettings(context)
                }
            else -> notify("Couldn't run ${action.displayTitle()}")
        }
        return ok
    }

    // Sole owner of the window wallpaper plumbing: only the Home screen lets the real Android
    // wallpaper show through (transparent window background + FLAG_SHOW_WALLPAPER); every other
    // screen — and wallpaper OFF — keeps an opaque black window so text stays crisp.
    LaunchedEffect(wallpaperEnabled, screen, darkUi) {
        val win = activity?.window ?: return@LaunchedEffect
        if (wallpaperEnabled && screen == Screen.HOME) {
            win.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            win.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        } else {
            win.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            val base = if (screen == Screen.HOME && !darkUi) {
                android.graphics.Color.rgb(233, 230, 222)
            } else {
                android.graphics.Color.BLACK
            }
            win.setBackgroundDrawable(ColorDrawable(base))
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        }
    }

    // Refresh platform permission status whenever we come back to the foreground.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
                systemThemedIcons = settings.systemThemedIconsEnabled()
                // Re-scan when packages changed while we were in the background (e.g. after
                // uninstalling an app via the system dialog). Comparing launchable keys keeps
                // icon rendering off the common resume path.
                scope.launch {
                    val installed = withContext(Dispatchers.Default) { appRepository.installedKeys() }
                    val current = apps.map { it.key }.toSet()
                    // Never queue a competing reload while the initial load is still running.
                    if (initialFullLoadDone &&
                        (!appsLoaded || apps.isEmpty() ||
                            (installed.isNotEmpty() && installed != current))
                    ) {
                        enqueueReload(ReloadRequest(full = true))
                    }
                }
            }
            // Leaving the launcher (app launched, screen off, switched away) closes any open
            // folder or drawer so returning home never restores a stale overlay.
            if (event == Lifecycle.Event.ON_STOP) {
                openFolder = null
                drawerOpen = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Refresh immediately when packages are installed, updated, disabled or uninstalled
    // (covers changes that happen while the launcher stays in the foreground).
    DisposableEffect(context) {
        val appContext = context.applicationContext
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val packageName = intent.data?.schemeSpecificPart?.takeIf { it.isNotBlank() }
                when (action) {
                    Intent.ACTION_PACKAGE_ADDED,
                    Intent.ACTION_PACKAGE_CHANGED,
                    Intent.ACTION_PACKAGE_REPLACED -> {
                        enqueueReload(
                            if (packageName == null) ReloadRequest(full = true)
                            else ReloadRequest(packageName = packageName)
                        )
                    }
                    Intent.ACTION_PACKAGE_REMOVED -> {
                        // Upgrades emit REMOVED with EXTRA_REPLACING before ADDED/REPLACED; ignore
                        // the transient removal and let the follow-up broadcast reload the package.
                        val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                        if (!replacing) {
                            enqueueReload(
                                if (packageName == null) ReloadRequest(full = true)
                                else ReloadRequest(packageName = packageName, removed = true)
                            )
                        }
                    }
                }
            }
        }
        ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Exception) {
                // Receiver already gone (process teardown); nothing to clean up.
            }
        }
    }

    // Also re-check whenever we open the setup-sensitive screens.
    LaunchedEffect(screen) {
        if (screen == Screen.SETTINGS || screen == Screen.ONBOARDING) refreshPermissions()
    }

    // Load launchable apps through one non-cancelling queue: initial cold load, package
    // broadcasts and resume repairs all run one-at-a-time, never cancelling each other.
    val latestWorkspace by rememberUpdatedState(workspace)
    val latestDockPackages by rememberUpdatedState(dockPackages)
    val latestThemedIcons by rememberUpdatedState(themedIcons)

    fun homePriorityPackages(): Set<String> {
        val result = HashSet<String>()
        latestWorkspace.pages.forEach { page ->
            page.cells.forEach { cell ->
                when (cell) {
                    is HomeItem.App -> result.add(cell.ref.packageName)
                    is HomeItem.Folder -> cell.apps.forEach { result.add(it.packageName) }
                    else -> Unit
                }
            }
        }
        result.addAll(latestDockPackages)
        return result
    }

    LaunchedEffect(Unit) {
        var generation = 0

        suspend fun handleReload(request: ReloadRequest) {
            val pkg = request.packageName
            // Single-package incremental update (install / update / component change / removal).
            if (!request.full && pkg != null) {
                if (request.removed) {
                    withContext(Dispatchers.IO) { appRepository.invalidatePackage(pkg) }
                    apps = apps.filterNot { it.packageName == pkg }
                    return
                }
                val themed = latestThemedIcons
                val pkgApps = withContext(Dispatchers.IO) {
                    runCatching {
                        appRepository.loadAppsForPackage(pkg, includeMonochrome = themed)
                    }.getOrDefault(emptyList())
                }
                val others = apps.filterNot { it.packageName == pkg }
                val merged = IconCacheIndex.mergePartial(others, pkgApps)
                if (merged != apps) apps = merged
                return
            }

            // Full pass: cold start cached frame -> Home/dock priority batch -> full list.
            val currentGeneration = ++generation
            val themed = latestThemedIcons
            if (apps.isEmpty()) {
                val priority = homePriorityPackages()
                val cached = withContext(Dispatchers.IO) {
                    runCatching {
                        appRepository.loadCachedApps(includeMonochrome = themed, priorityPackages = priority)
                    }.getOrDefault(emptyList())
                }
                if (cached.isNotEmpty() && currentGeneration == generation) {
                    val merged = IconCacheIndex.mergePreserving(apps, cached)
                    if (merged != apps) apps = merged
                }
            }
            val priority = homePriorityPackages()
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    appRepository.loadApps(
                        priorityPackages = priority,
                        includeMonochrome = themed,
                        onPriorityBatch = { batch ->
                            scope.launch(Dispatchers.Main.immediate) {
                                if (currentGeneration == generation) {
                                    val merged = IconCacheIndex.mergePartial(apps, batch)
                                    if (merged != apps) apps = merged
                                }
                            }
                        },
                    )
                }.getOrDefault(emptyList())
            }
            if (loaded.isNotEmpty()) {
                val merged = IconCacheIndex.mergePreserving(apps, loaded)
                if (merged != apps) apps = merged
                appsLoaded = true
            } else if (!appsLoaded) {
                appsLoaded = true
            }
            initialFullLoadDone = true
        }

        enqueueReload(ReloadRequest(full = true))
        for (request in reloadRequests) handleReload(request)
    }

    // Turning themed icons on fills the monochrome layers, reusing the cached icon bitmaps.
    LaunchedEffect(themedIcons) {
        if (themedIcons && initialFullLoadDone) {
            enqueueReload(ReloadRequest(full = true))
        }
    }

    // First-run / upgrade layout: mirror the stock home (Spotify, Agents folder, WhatsApp, …)
    // and the stock quick-launch dock (Phone, Messages, Chrome, Camera). Each runs once.
    LaunchedEffect(appsLoaded) {
        if (!appsLoaded) return@LaunchedEffect
        if (!workspaceRepository.isHomeCleanApplied) {
            workspaceRepository.applyCleanHome()
        }
        if (!settings.isStockDockSeeded) {
            val dock = StockLayouts.stockDock(apps).map { it.packageName }
            settings.setDockPackages(dock)
            settings.markStockDockSeeded()
        }
    }

    // Physical Home button.
    val onHomePress by rememberUpdatedState(newValue = {
        when {
            screen == Screen.ONBOARDING -> Unit // never skip first-run setup from a Home press
            screen == Screen.PRACTICE && practiceFrom == Screen.ONBOARDING -> screen = Screen.ONBOARDING
            showWallpaperSheet -> showWallpaperSheet = false
            drawerOpen -> {
                // Clear menus too: a context menu/folder sheet can float above the drawer.
                drawerOpen = false
                contextMenuApp = null
                openFolder = null
                showHomeMenu = false
            }
            openFolder != null || showHomeMenu || contextMenuApp != null || addToFolderApp != null -> {
                openFolder = null
                showHomeMenu = false
                contextMenuApp = null
                addToFolderApp = null
            }
            screen == Screen.HOME && overlay == Overlay.NONE && detailGestureName == null && !showDockEditor -> {
                if (homeEditMode) {
                    homeEditMode = false
                } else if (pane != 1) {
                    pane = 1
                } else if (bindings[GestureId.HOME_PRESS] != null) {
                    hapticTick()
                    executeGesture(GestureId.HOME_PRESS)
                }
            }
            else -> resetToHome()
        }
    })
    DisposableEffect(activity) {
        activity?.onHomePress = { onHomePress() }
        onDispose { activity?.onHomePress = null }
    }

    val dockApps = remember(dockPackages, apps) {
        dockPackages.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
    }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val recents = remember(recentKeys, appsByKey) { recentKeys.mapNotNull { appsByKey[it] } }
    val showBadges = notificationDots && isNotificationAccessGranted
    val badges = if (showBadges) badgeCounts else emptyMap()

    val detailGesture = GestureId.fromNameOrNull(detailGestureName)

    BackHandler(
        enabled = overlay != Overlay.NONE || drawerOpen || showDockEditor || detailGesture != null ||
            openFolder != null || showHomeMenu || contextMenuApp != null ||
            homeEditMode ||
            screen != Screen.HOME || pane != 1,
    ) {
        when {
            contextMenuApp != null -> contextMenuApp = null
            showHomeMenu -> showHomeMenu = false
            openFolder != null -> openFolder = null
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            drawerOpen -> drawerOpen = false
            showDockEditor -> showDockEditor = false
            detailGesture != null -> detailGestureName = null
            homeEditMode -> homeEditMode = false
            screen == Screen.PRACTICE -> screen = practiceFrom
            screen == Screen.ONBOARDING -> {
                if (onboardingFromSettings) {
                    onboardingFromSettings = false
                    screen = Screen.SETTINGS
                }
                // First-run onboarding: swallow Back so the setup flow is not bypassed.
            }
            screen != Screen.HOME -> screen = Screen.HOME
            pane != 1 -> pane = 1
        }
    }

    // Keep the pane index valid when panes are added or removed.
    LaunchedEffect(workspace.pages.size) {
        pane = pane.coerceIn(0, workspace.pages.size)
    }

    val drawerTransition = updateTransition(drawerOpen && screen == Screen.HOME, label = "appDrawerSheet")
    val drawerDragging = drawerDrag != null
    // Keep Home out of the composition until the drawer has finished sliding away, except while
    // an app is being dragged out of the drawer: Home comes back so the drop cell is visible.
    val drawerTransitionBusy = drawerTransition.targetState || drawerTransition.currentState ||
        drawerTransition.isRunning
    val hideHomeContent = overlay == Overlay.SEARCH ||
        (drawerTransitionBusy && !drawerDragging && !drawerFadeOut)
    LaunchedEffect(drawerOpen, drawerTransition.currentState, drawerTransition.isRunning) {
        if (!drawerOpen && !drawerTransition.currentState && !drawerTransition.isRunning) {
            drawerFadeOut = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (screen == Screen.HOME) {
            // Transparency reveals only the backdrop, never the workspace or its controls.
            ZuppBackground(
                solidBlack = !wallpaperEnabled,
                wallpaperScrim = if (wallpaperEnabled) WallpaperBackdrop.coerceDim(wallpaperDim) else null,
                wallpaperTone = wallpaperWashTone,
            ) {}
        }
        when {
            screen == Screen.ONBOARDING -> {
                OnboardingScreen(
                    isDefaultLauncher = isDefaultLauncher,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    onRequestDefaultLauncher = { PermissionChecker.requestDefaultLauncher(context) },
                    onRequestAccessibility = { PermissionChecker.openAccessibilitySettings(context) },
                    onOpenHomeSettings = { PermissionChecker.openHomeSettings(context) },
                    onOpenPractice = {
                        practiceFrom = Screen.ONBOARDING
                        screen = Screen.PRACTICE
                    },
                    onDone = {
                        settings.setOnboardingComplete(true)
                        screen = if (onboardingFromSettings) Screen.SETTINGS else Screen.HOME
                        onboardingFromSettings = false
                    },
                    initialPage = onboardingPage,
                    onPageChanged = { onboardingPage = it },
                )
            }

            screen == Screen.PRACTICE -> {
                GesturePracticeScreen(
                    bindings = bindings,
                    hapticsEnabled = hapticsEnabled,
                    onTrigger = { gesture ->
                        hapticTick()
                        executeGesture(gesture)
                    },
                    onBack = { screen = practiceFrom },
                )
            }

            screen == Screen.SETTINGS && detailGesture != null -> {
                val gesture = detailGesture
                GestureDetailScreen(
                    gesture = gesture,
                    current = bindings[gesture],
                    apps = apps,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    onOpenAccessibilitySettings = {
                        PermissionChecker.openAccessibilitySettings(context)
                    },
                    onBind = { spec ->
                        val previous = bindings[gesture]
                        settings.setBinding(gesture, spec)
                        detailGestureName = null
                        val message = if (spec == null) {
                            "${gesture.title}: Not set"
                        } else {
                            "${gesture.title} → ${spec.displayTitle()}"
                        }
                        notify(message, actionLabel = "Undo") {
                            settings.setBinding(gesture, previous)
                        }
                    },
                    onBack = { detailGestureName = null },
                )
            }

            screen == Screen.SETTINGS -> {
                SettingsScreen(
                    bindings = bindings,
                    dockPackages = dockPackages,
                    dockVisible = dockVisible,
                    hapticsEnabled = hapticsEnabled,
                    isDefaultLauncher = isDefaultLauncher,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    onChangeHomeApp = { changeHomeApp() },
                    onOpenSystemSettings = { PermissionChecker.openSystemSettings(context) },
                    onOpenAppInfo = { PermissionChecker.openAppInfo(context) },
                    notificationDots = notificationDots,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    logoOnlyHome = logoOnlyHome,
                    onLogoOnlyHomeChange = { settings.setLogoOnlyHome(it) },
                    appThemeMode = appThemeMode,
                    onAppThemeModeChange = settings::setAppThemeMode,
                    accentPreference = accentPreference,
                    onAccentPreferenceChange = settings::setAccentPreference,
                    themedIconsMode = themedIconsMode,
                    onThemedIconsModeChange = settings::setThemedIconsMode,
                    spotlightScrim = spotlightScrimPref,
                    onSpotlightScrimChange = settings::setSpotlightScrim,
                    drawerScrim = drawerScrimPref,
                    onDrawerScrimChange = settings::setDrawerScrim,
                    onNotificationDotsChange = { settings.setNotificationDots(it) },
                    onOpenWallpaperPicker = { PermissionChecker.openWallpaperPicker(context) },
                    onOpenWallpaperBackdrop = { showWallpaperSheet = true },
                    onOpenNotificationAccess = {
                        PermissionChecker.openNotificationListenerSettings(context)
                    },
                    listState = settingsListState,
                    onGestureClick = { gesture -> detailGestureName = gesture.name },
                    onDockVisibleChange = { settings.setDockVisible(it) },
                    onEditDock = { showDockEditor = true },
                    gridCols = workspace.cols,
                    gridRows = workspace.rows,
                    onGridChange = { cols, rows -> workspaceRepository.setGrid(cols, rows) },
                    onHapticsChange = { settings.setHapticsEnabled(it) },
                    onOpenOnboarding = {
                        onboardingFromSettings = true
                        onboardingPage = 0
                        screen = Screen.ONBOARDING
                    },
                    onOpenAccessibilitySetup = {
                        onboardingFromSettings = true
                        onboardingPage = 2
                        screen = Screen.ONBOARDING
                    },
                    onOpenPractice = {
                        practiceFrom = Screen.SETTINGS
                        screen = Screen.PRACTICE
                    },
                    onExportConfig = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date())
                        exportConfigLauncher.launch("zupp-backup-$stamp.json")
                    },
                    onImportConfig = {
                        importConfigLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onReset = { settings.resetBindings() },
                    onBack = { screen = Screen.HOME },
                )
            }

            !hideHomeContent -> {
                HomeScreen(
                    state = HomeState(
                        dockApps = dockApps,
                        dockPackages = dockPackages,
                        dockVisible = dockVisible,
                        hapticsEnabled = hapticsEnabled,
                        needsSetup = !isDefaultLauncher,
                        needsAccessibility = !isAccessibilityEnabled,
                        boundGestures = bindings,
                        themedIcons = themedIcons,
                        showBadges = showBadges,
                        badges = badges,
                    ),
                    pages = workspace.pages,
                    apps = apps,
                    appsByKey = appsByKey,
                    sectionOverrides = sectionOverrides,
                    customSections = customSections,
                    sectionOrder = sectionOrder,
                    groupOrder = groupOrder,
                    hiddenSections = hiddenSections,
                    pane = pane,
                    homeEditMode = homeEditMode,
                    onExitHomeEdit = { homeEditMode = false },
                    gridCols = workspace.cols,
                    gridRows = workspace.rows,
                    onPaneChange = { target -> pane = target.coerceIn(0, workspace.pages.size) },
                    onAddPane = {
                        val newPages = workspace.pages + HomePage(
                            "page-${java.util.UUID.randomUUID().toString().take(8)}",
                            List(workspace.cols * workspace.rows) { null },
                        )
                        workspaceRepository.setPages(newPages)
                        pane = newPages.size // the new page's pane index (pageIndex + 1)
                    },
                    onRemovePane = { pageIdx ->
                        if (workspace.pages.size > 1 && pageIdx in workspace.pages.indices) {
                            val newPages = workspace.pages.filterIndexed { i, _ -> i != pageIdx }
                            workspaceRepository.setPages(newPages)
                            pane = pane.coerceIn(0, newPages.size)
                            if (pane >= 1 && pane - 1 > pageIdx) pane -= 1
                        }
                    },
                    pagingEnabled = bindings[GestureId.SWIPE_LEFT] == null &&
                        bindings[GestureId.SWIPE_RIGHT] == null,
                    onSetSection = { pkg, section -> sectionRepository.setSection(pkg, section) },
                    onAddSection = { name -> sectionRepository.addCustomSection(name) },
                    onRemoveSection = { name -> sectionRepository.removeCustomSection(name) },
                    onReorderSection = { section, packages -> sectionRepository.setSectionOrder(section, packages) },
                    onReorderGroups = { names -> sectionRepository.setGroupOrder(names) },
                    onHideSection = { name -> sectionRepository.hideSection(name) },
                    onResetGroups = { sectionRepository.resetGroups() },
                    onWorkspaceChange = { pages ->
                        workspaceRepository.setPages(pages)
                        pane = pane.coerceIn(0, pages.size)
                    },
                    onOpenFolder = { page, folder -> openFolder = OpenFolder(page.id, folder.itemId) },
                    onRemoveWidget = { widget ->
                        if (workspaceRepository.removeWidget(widget.appWidgetId)) {
                            widgetHost.deleteId(widget.appWidgetId)
                        }
                    },
                    onLongPressApp = { app -> contextMenuApp = app },
                    onLongPressEmpty = { homeEditMode = true },
                    onEnterHomeEdit = { homeEditMode = true },
                    onOpenHomeMenu = { showHomeMenu = true },
                    onOpenApp = { app -> launchApp(app) },
                    onOpenDrawer = { openDrawerOverlay() },
                    onEditDock = { showDockEditor = true },
                    onDockPackagesChange = { settings.setDockPackages(it) },
                    onFixSetup = {
                        refreshPermissions()
                        PermissionChecker.requestDefaultLauncher(context)
                    },
                    onFixAccessibility = {
                        refreshPermissions()
                        PermissionChecker.openAccessibilitySettings(context)
                    },
                    onIconSwipe = { gesture, _ -> executeGesture(gesture) },
                    onFolderSwipe = { executeGesture(GestureId.FOLDER_SWIPE) },
                    onHomeGesture = { gesture -> executeGesture(gesture) },
                    onOpenSettings = {
                        overlay = Overlay.NONE
                        drawerOpen = false
                        screen = Screen.SETTINGS
                    },
                    wallpaperEnabled = wallpaperEnabled,
                    labelShadowStrength = labelShadowStrength,
                    logoOnlyHome = logoOnlyHome,
                    onLogoOnlyHomeChange = { settings.setLogoOnlyHome(it) },
                    dropRegistry = homeDropRegistry,
                )
            }
        }

        // Open folder overlay (drawn above home, below sheets).
        val folderRef = openFolder
        val folderPage = folderRef?.let { ref -> workspace.pages.firstOrNull { it.id == ref.pageId } }
        val folderItem = folderRef?.let { ref ->
            folderPage?.cells?.firstOrNull { it is HomeItem.Folder && it.itemId == ref.folderId } as? HomeItem.Folder
        }
        LaunchedEffect(folderRef, folderItem) {
            if (folderRef != null && folderItem == null) openFolder = null
        }
        if (!hideHomeContent && folderRef != null && folderPage != null && folderItem != null) {
            FolderSheet(
                folder = folderItem,
                appsByKey = appsByKey,
                allApps = apps,
                badges = badges,
                showBadges = showBadges,
                themedIcons = themedIcons,
                onOpenApp = { app ->
                    openFolder = null
                    launchApp(app)
                },
                onLongPressApp = { app -> contextMenuApp = app },
                onIconSwipe = { gesture, _ -> executeGesture(gesture) },
                onChangeApps = { refs ->
                    workspaceRepository.setFolderApps(folderRef.folderId, refs)
                },
                dropCellBounds = { position -> homeDropRegistry.boundsAt(position) },
                onMoveAppToHome = { ref, dropPosition ->
                    val target = homeDropRegistry.targetAt(dropPosition)
                    val moved = workspaceRepository.moveFolderAppToHomeCell(
                        folderId = folderRef.folderId,
                        ref = ref,
                        pageId = target?.pageId ?: folderRef.pageId,
                        cellIndex = target?.cellIndex,
                    )
                    moved // visible result on Home; no snackbar needed
                },
                onRename = { name ->
                    val updated = workspace.pages.map { page ->
                        if (page.id != folderRef.pageId) page
                        else page.copy(
                            cells = page.cells.map { cell ->
                                if (cell is HomeItem.Folder && cell.itemId == folderRef.folderId) {
                                    cell.copy(name = name.ifBlank { cell.name }.take(24))
                                } else cell
                            }
                        )
                    }
                    workspaceRepository.setPages(updated)
                },
                onRemove = {
                    val updated = workspace.pages.map { page ->
                        if (page.id != folderRef.pageId) page
                        else page.copy(
                            cells = page.cells.map { cell ->
                                if (cell is HomeItem.Folder && cell.itemId == folderRef.folderId) null else cell
                            }
                        )
                    }
                    workspaceRepository.setPages(updated)
                    openFolder = null
                },
                onDismiss = { openFolder = null },
            )
        }

        // Bottom-up App Drawer sheet: slides up from the bottom edge (and down on dismiss).
        // Adaptive scrim follows the active palette + Auto/user opacity; painted once
        // edge-to-edge including system bars so AppDrawer stays transparent on top.
        val drAlpha = AppearanceResolver.resolveDrawerScrimAlpha(
            drawerScrimPref,
            wallpaperEnabled,
            wallpaperDim,
            darkUi,
        )
        val drawerSheetBg = (if (darkUi) Color(0xFF07080B) else Color(0xFFE9E6DE)).copy(alpha = drAlpha)
        drawerTransition.AnimatedVisibility(
            visible = { it },
            enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(120)),
            exit = slideOutVertically(
                targetOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(160)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Fade the sheet while an app is dragged out so Home is revealed underneath.
                    .graphicsLayer { alpha = if (drawerDrag != null || drawerFadeOut) 0f else 1f }
                    // Paint scrim once edge-to-edge (before safeDrawingPadding) so system bars
                    // match and AppDrawer stays transparent on top.
                    .background(drawerSheetBg)
                    .safeDrawingPadding()
                    // Lift the grid above the IME so drawer search results are never
                    // clipped by the keyboard.
                    .imePadding(),
            ) {
                AppDrawer(
                    apps = apps,
                    usage = appUsage,
                    isCurrentPane = true,
                    fallbackKeys = dockApps.map { it.key },
                    badges = badges,
                    showBadges = showBadges,
                    themedIcons = themedIcons,
                    onOpenApp = { app ->
                        drawerOpen = false
                        overlay = Overlay.NONE
                        pane = 1
                        launchApp(app)
                    },
                    onLongPressApp = { app -> contextMenuApp = app },
                    onOpenSettings = {
                        drawerOpen = false
                        overlay = Overlay.NONE
                        screen = Screen.SETTINGS
                    },
                    onUninstallApp = { app -> uninstallApp(app) },
                    onClose = { drawerOpen = false },
                    onDragOutStart = { app, position ->
                        drawerDragPosition.value = position
                        drawerDrag = DrawerDragState(app)
                    },
                    onDragOutMove = { position ->
                        drawerDragPosition.value = position
                    },
                    onDragOutCancel = { drawerDrag = null },
                    onDragOutEnd = { app, position ->
                        drawerDrag = null
                        drawerFadeOut = true
                        drawerOpen = false
                        val dockSlot = homeDropRegistry.dockSlotAt(position)
                        if (dockSlot != null) {
                            val currentDock = latestDockPackages
                                .filter { pkg -> apps.any { it.packageName == pkg } }
                            val nextDock = DockLayout.dropNew(
                                currentDock,
                                app.packageName,
                                dockSlot,
                            )
                            if (nextDock != currentDock) settings.setDockPackages(nextDock)
                        } else if (!workspaceRepository.isAppOnHome(app.ref)) {
                            val target = homeDropRegistry.targetAt(position)
                            val placedPage = workspaceRepository.addAppToHomeCell(
                                ref = app.ref,
                                pageId = target?.pageId,
                                cellIndex = target?.cellIndex,
                            )
                            if (placedPage >= 0) pane = placedPage + 1
                        }
                    },
                    backgroundColor = Color.Transparent,
                )
            }
        }

        if (overlay == Overlay.SEARCH) {
            val spotAlpha = AppearanceResolver.resolveSpotlightScrimAlpha(
                spotlightScrimPref,
                wallpaperEnabled,
                wallpaperDim,
                darkUi,
            )
            val spotScrimColor = (if (darkUi) Color(0xFF07080B) else Color(0xFFE9E6DE)).copy(alpha = spotAlpha)
            ZuppSearch(
                apps = apps,
                recents = recents,
                usage = appUsage,
                badges = badges,
                showBadges = showBadges,
                themedIcons = themedIcons,
                loadShortcuts = { pkg -> shortcutRepository.loadShortcuts(pkg) },
                onOpenApp = { app ->
                    overlay = Overlay.NONE
                    pane = 1
                    launchApp(app)
                },
                onOpenShortcut = { shortcut ->
                    overlay = Overlay.NONE
                    pane = 1
                    launchShortcut(shortcut)
                },
                onDismiss = { overlay = Overlay.NONE },
                onWebSearch = { query ->
                    overlay = Overlay.NONE
                    webSearch(query)
                },
                lookupChoiceApp = { q -> queryChoiceMemory.bestAppKey(q) },
                onRecordAppChoice = { q, key -> queryChoiceMemory.record(q, key) },
                onOpenSettingsAction = { action ->
                    overlay = Overlay.NONE
                    runCatching {
                        context.startActivity(
                            Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { notify("Settings page unavailable") }
                },
                scrimColor = spotScrimColor,
            )
        }

        if (showDockEditor) {
            DockEditorSheet(
                current = dockPackages,
                apps = apps,
                onSave = { packages ->
                    settings.setDockPackages(packages)
                    showDockEditor = false
                },
                onDismiss = { showDockEditor = false },
            )
        }

        if (showWallpaperSheet) {
            WallpaperSheet(
                wallpaperEnabled = wallpaperEnabled,
                wallpaperDim = wallpaperDim,
                wallpaperTone = wallpaperWashTone,
                labelShadowStrength = labelShadowStrength,
                onWallpaperEnabledChange = settings::setWallpaperEnabled,
                onWallpaperDimChange = settings::setWallpaperDim,
                onWallpaperToneChange = settings::setWallpaperWashTone,
                onLabelShadowStrengthChange = settings::setLabelShadowStrength,
                onDismiss = { showWallpaperSheet = false },
            )
        }

        if (showHomeMenu) {
            val menuPage = (pane - 1).coerceIn(0, (workspace.pages.size - 1).coerceAtLeast(0))
            HomeMenuSheet(
                onDismiss = { showHomeMenu = false },
                onWallpaper = { PermissionChecker.openWallpaperPicker(context) },
                onOpenSettings = { screen = Screen.SETTINGS },
                onChangeHomeApp = { changeHomeApp() },
                onAddPane = {
                    val newPages = workspace.pages + HomePage(
                        "page-${java.util.UUID.randomUUID().toString().take(8)}",
                        List(workspace.cols * workspace.rows) { null },
                    )
                    workspaceRepository.setPages(newPages)
                    pane = newPages.size
                },
                onAddWidget = { widgetPickerPage = menuPage },
                onAddApps = { appPickerPage = menuPage },
                onEditHome = { homeEditMode = true },
                onWallpaperBackdrop = { showWallpaperSheet = true },
            )
        }

        val pickerPage = widgetPickerPage
        if (pickerPage != null) {
            val providers = remember(pickerPage) { widgetHost.installedProviders() }
            WidgetPickerSheet(
                providers = providers,
                gridCols = workspace.cols,
                gridRows = workspace.rows,
                onPick = { info ->
                    val target = pickerPage
                    widgetPickerPage = null
                    startAddWidget(info, target)
                },
                onDismiss = { widgetPickerPage = null },
            )
        }

        val appPicker = appPickerPage
        if (appPicker != null) {
            val page = workspace.pages.getOrNull(appPicker)
            val existing = remember(page) {
                page?.cells?.filterIsInstance<HomeItem.App>()?.map { it.ref.key }?.toSet().orEmpty()
            }
            PaneAppPickerSheet(
                apps = apps,
                existingKeys = existing,
                themedIcons = themedIcons,
                onToggle = { app ->
                    val ref = app.ref
                    if (!workspaceRepository.removeAppFromPage(appPicker, ref)) {
                        if (!workspaceRepository.addAppToPage(appPicker, ref)) {
                            notify("No free space on this pane")
                        }
                    }
                },
                onDismiss = { appPickerPage = null },
            )
        }

        // App long-press menu (from home, dock, folder, drawer or search).
        val menuApp = contextMenuApp
        if (menuApp != null) {
            // A visible workspace folder is modal, so underlying tiles can't open this menu.
            val menuFolder = folderItem?.takeIf { folder ->
                !hideHomeContent && folder.apps.any { it.key == menuApp.key }
            }
            AppContextMenu(
                app = menuApp,
                onDismiss = { contextMenuApp = null },
                onOpenApp = { app ->
                    contextMenuApp = null
                    overlay = Overlay.NONE
                    launchApp(app)
                },
                onAppInfo = { app ->
                    contextMenuApp = null
                    openAppDetails(app)
                },
                onUninstall = { app ->
                    contextMenuApp = null
                    uninstallApp(app)
                },
                onLaunchShortcut = { shortcut ->
                    contextMenuApp = null
                    launchShortcut(shortcut)
                },
                onAddToHome = if (workspaceRepository.isAppOnHome(menuApp.ref)) {
                    null
                } else {
                    { app ->
                        contextMenuApp = null
                        addToHome(app)
                    }
                },
                onAddToFolder = if (folderChoices.isNotEmpty()) {
                    { app -> addToFolderApp = app }
                } else {
                    null
                },
                onRemoveFromFolder = menuFolder?.let { folder ->
                    { app ->
                        workspaceRepository.setFolderApps(
                            folder.itemId,
                            folder.apps.filterNot { it.key == app.key },
                        )
                    }
                },
                onRemoveFromHome = if (menuFolder == null && workspaceRepository.isAppOnHome(menuApp.ref)) {
                    { app ->
                        contextMenuApp = null
                        workspaceRepository.removeAppFromHome(app.ref)
                    }
                } else {
                    null
                },
            )
        }

        // "Add to folder" picker from any app long-press menu (drawer, search, home).
        val folderTarget = addToFolderApp
        if (folderTarget != null) {
            AlertDialog(
                onDismissRequest = { addToFolderApp = null },
                containerColor = ZuppColors.Panel,
                titleContentColor = ZuppColors.Text,
                textContentColor = ZuppColors.Muted,
                title = { Text("Add to folder") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        folderChoices.forEach { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val label = folderTarget.label.ifBlank { folderTarget.packageName }
                                        val target = folder.name.ifBlank { "folder" }
                                        val added = workspaceRepository.addAppToFolder(
                                            folder.folderId,
                                            folderTarget.ref,
                                        )
                                        addToFolderApp = null
                                        if (!added) {
                                            notify("$label is already in $target")
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = ZuppColors.Accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name.ifBlank { "Folder" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ZuppColors.Text,
                                    )
                                    Text(
                                        text = if (folder.pageIndex == 0) "Home pane" else "Pane ${folder.pageIndex + 1}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuppColors.Muted,
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { addToFolderApp = null }) {
                        Text("Cancel", color = ZuppColors.Muted)
                    }
                },
            )
        }

        // Floating preview + Home drop-cell highlight while dragging an app out of the drawer.
        val draggingApp = drawerDrag?.app
        if (draggingApp != null) {
            DrawerDragOverlay(
                app = draggingApp,
                position = drawerDragPosition,
                registry = homeDropRegistry,
            )
        }

        // Gesture / bind feedback: announced to accessibility services via liveRegion.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(20.dp),
                containerColor = ZuppColors.PanelHi,
                contentColor = ZuppColors.Text,
                actionColor = ZuppColors.Accent,
                dismissActionContentColor = ZuppColors.Muted,
            )
        }
    }
}


/**
 * Drawn above Home while an app is dragged out of the app drawer: highlights the Home grid cell
 * under the finger and floats the dragged icon under the touch point.
 */
@Composable
private fun DrawerDragOverlay(
    app: AppInfo,
    position: androidx.compose.runtime.State<Offset>,
    registry: HomeDropRegistry,
) {
    val pos = position.value
    val density = LocalDensity.current
    val dockSlot = registry.dockSlotAt(pos)
    val highlight = if (dockSlot != null) registry.dockSlotBounds(dockSlot) else registry.boundsAt(pos)
    val highlightCorner = if (dockSlot != null) 20.dp else 22.dp
    Box(Modifier.fillMaxSize()) {
        if (highlight != null) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(highlight.left.roundToInt(), highlight.top.roundToInt()) }
                    .size(
                        width = with(density) { highlight.width.toDp() },
                        height = with(density) { highlight.height.toDp() },
                    )
                    .clip(RoundedCornerShape(highlightCorner))
                    .background(ZuppColors.Accent.copy(alpha = 0.16f))
                    .border(1.5.dp, ZuppColors.Accent.copy(alpha = 0.75f), RoundedCornerShape(highlightCorner)),
            )
        }
        Box(
            modifier = Modifier
                .offset {
                    val iconPx = with(density) { 58.dp.toPx() }
                    IntOffset(
                        (pos.x - iconPx / 2f).roundToInt(),
                        (pos.y - iconPx / 2f).roundToInt(),
                    )
                }
                .size(58.dp)
                .graphicsLayer {
                    scaleX = 1.08f
                    scaleY = 1.08f
                    shadowElevation = 16f
                    alpha = 0.96f
                }
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val icon = app.icon
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(ZuppColors.PanelHi),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = app.label.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = ZuppColors.Text,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(50))
                .background(if (ZuppColors.darkSurfaces) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.82f))
                .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = if (dockSlot != null) "Drop on dock to pin" else "Drop on Home to add",
                style = MaterialTheme.typography.labelMedium,
                color = ZuppColors.Text,
            )
        }
    }
}
