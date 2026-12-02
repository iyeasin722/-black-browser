package com.example.blackbrowser.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blackbrowser.data.preferences.AddressBarPosition
import com.example.blackbrowser.engine.api.SecurityStatus
import com.example.blackbrowser.engine.api.SitePermissionType
import com.example.blackbrowser.ui.components.AddressBar
import com.example.blackbrowser.ui.components.AppUpdateDialog
import com.example.blackbrowser.ui.components.BrowserBottomBar
import com.example.blackbrowser.ui.components.BrowserMenuSheet
import com.example.blackbrowser.ui.components.BrowserPromptDialogs
import com.example.blackbrowser.ui.components.ChromeSiteInfoSheet
import com.example.blackbrowser.ui.components.ChromeTabGridOverview
import com.example.blackbrowser.ui.components.ChromeTabletTabStrip
import com.example.blackbrowser.ui.components.FindInPageBar
import com.example.blackbrowser.ui.components.HomeDashboard
import com.example.blackbrowser.ui.components.PageErrorOverlayCard
import com.example.blackbrowser.ui.viewmodel.BrowserDestination
import com.example.blackbrowser.ui.viewmodel.BrowserViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserWorkspaceScreen(
    viewModel: BrowserViewModel,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isIncognitoMode by viewModel.isIncognitoMode.collectAsStateWithLifecycle()
    val normalTabs by viewModel.normalTabs.collectAsStateWithLifecycle()
    val incognitoTabs by viewModel.incognitoTabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val bookmarkFolders by viewModel.bookmarkFolders.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val recentlyClosedTabs by viewModel.recentlyClosedTabs.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val quickShortcuts by viewModel.quickShortcuts.collectAsStateWithLifecycle()
    val savedSitePermissions by viewModel.savedSitePermissions.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val findInPageState by viewModel.findInPageState.collectAsStateWithLifecycle()
    val errorOverlays by viewModel.tabErrorOverlays.collectAsStateWithLifecycle()
    val activePrompt by viewModel.activePrompt.collectAsStateWithLifecycle()
    val pendingFileChooser by viewModel.pendingFileChooser.collectAsStateWithLifecycle()
    val isFullscreenBrowsing by viewModel.isFullscreenBrowsing.collectAsStateWithLifecycle()
    val isVideoFullscreen by viewModel.isVideoFullscreen.collectAsStateWithLifecycle()
    val adBlockStats by viewModel.adBlockStats.collectAsStateWithLifecycle()
    val autofillStatus by viewModel.autofillStatus.collectAsStateWithLifecycle()
    val migrationPreview by viewModel.migrationPreview.collectAsStateWithLifecycle()
    val activeEngineInfo by viewModel.activeEngineInfo.collectAsStateWithLifecycle()
    val networkUiState by viewModel.networkUiState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showSiteInfoSheet by remember { mutableStateOf(false) }
    var focusAddressBarSignal by remember { mutableIntStateOf(0) }
    var isHomeSearchActive by remember { mutableStateOf(false) }
    var exitVideoFullscreenCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    var pendingPermissionResultCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val allGranted = results.values.all { it }
        pendingPermissionResultCallback?.invoke(allGranted)
        pendingPermissionResultCallback = null
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.completeFileChooser(uris)
    }

    LaunchedEffect(pendingFileChooser) {
        val request = pendingFileChooser ?: return@LaunchedEffect
        fileChooserLauncher.launch(request.acceptTypes.toTypedArray())
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.navigateToInput(spoken)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search Black Browser")
        }
        runCatching {
            voiceSearchLauncher.launch(speechIntent)
        }.onFailure {
            focusAddressBarSignal++
            scope.launch {
                snackbarHostState.showSnackbar("Voice search unavailable on this device; type in address bar")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* DownloadManager proceeds regardless */ }

    LaunchedEffect(Unit) {
        viewModel.notificationPermissionRequests.collect {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(isVideoFullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (isVideoFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller?.apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.onAppPaused()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
    }

    if (destination != BrowserDestination.BROWSER) {
        BrowserSubDestinationHost(
            destination = destination,
            viewModel = viewModel,
            preferences = preferences,
            bookmarks = bookmarks,
            bookmarkFolders = bookmarkFolders,
            history = history,
            downloads = downloads,
            quickShortcuts = quickShortcuts,
            savedSitePermissions = savedSitePermissions,
            adBlockStats = adBlockStats,
            autofillStatus = autofillStatus,
            migrationPreview = migrationPreview,
            activeEngineInfo = activeEngineInfo,
            networkUiState = networkUiState,
            appUpdateState = appUpdateState,
        )
        return
    }

    val currentTab = activeTab
    val currentUrl = currentTab?.url.orEmpty()
    val hasActivePage = currentUrl.isNotBlank() && !currentUrl.startsWith("blackbrowser://")
    LaunchedEffect(hasActivePage) {
        if (hasActivePage) {
            isHomeSearchActive = false
        }
    }
    val isBookmarked = remember(bookmarks, currentUrl) {
        currentUrl.isNotBlank() && bookmarks.any { it.url == currentUrl }
    }
    val displayedModeTabs = if (isIncognitoMode) incognitoTabs else normalTabs
    val activeTabsCount = displayedModeTabs.size
    val currentError = currentTab?.let { errorOverlays[it.id] }

    BackHandler(
        enabled = !showTabSwitcher && (
            isVideoFullscreen ||
                isFullscreenBrowsing ||
                findInPageState.isVisible ||
                isHomeSearchActive ||
                (currentTab?.canGoBack == true) ||
                hasActivePage
            ),
    ) {
        when {
            isVideoFullscreen -> exitVideoFullscreenCallback?.invoke()
            isFullscreenBrowsing -> viewModel.exitFullscreenBrowsing()
            findInPageState.isVisible -> viewModel.closeFindInPage()
            isHomeSearchActive -> isHomeSearchActive = false
            currentTab?.canGoBack == true -> viewModel.goBack()
            hasActivePage -> viewModel.goHome()
        }
    }

    val addressBarContent: @Composable () -> Unit = {
        AddressBar(
            currentUrl = currentUrl,
            pageTitle = currentTab?.title.orEmpty(),
            isLoading = currentTab?.isLoading == true,
            progress = currentTab?.progress ?: 0,
            securityStatus = currentTab?.securityStatus ?: SecurityStatus.INTERNAL_HOME,
            isIncognito = isIncognitoMode,
            isBookmarked = isBookmarked,
            showHomeButton = preferences.showHomeButton,
            searchEngine = preferences.searchEngine,
            adBlockerEnabled = preferences.adBlockerEnabled,
            blockedCount = currentTab?.blockedTrackersCount ?: 0,
            tabCount = activeTabsCount,
            suggestions = suggestions,
            focusSignal = focusAddressBarSignal,
            onQueryChanged = viewModel::updateAutocompleteSuggestions,
            onSubmitInput = viewModel::navigateToInput,
            onHome = viewModel::goHome,
            onOpenSiteInfo = { showSiteInfoSheet = true },
            onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
            onVoiceSearch = launchVoiceSearch,
            onReloadOrStop = {
                if (currentTab?.isLoading == true) viewModel.stopLoading() else viewModel.reload()
            },
            onOpenTabs = { showTabSwitcher = true },
            onOpenMenu = { showMenuSheet = true },
            onClearSuggestions = viewModel::clearSuggestions,
            onDismissFocus = {
                if (!hasActivePage) {
                    isHomeSearchActive = false
                }
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!isFullscreenBrowsing && !isVideoFullscreen) {
                    val showTopAddressBar = preferences.addressBarPosition == AddressBarPosition.TOP &&
                        (hasActivePage || isHomeSearchActive || isWideScreen)
                    if (isWideScreen || showTopAddressBar || findInPageState.isVisible) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .windowInsetsPadding(WindowInsets.statusBars),
                        ) {
                            if (isWideScreen) {
                                ChromeTabletTabStrip(
                                    tabs = displayedModeTabs,
                                    activeTabId = currentTab?.id.orEmpty(),
                                    isIncognito = isIncognitoMode,
                                    onSelectTab = { id -> viewModel.switchToTab(id, isIncognitoMode) },
                                    onCloseTab = { id -> viewModel.closeTab(id, isIncognitoMode) },
                                    onNewTab = { viewModel.createNewTab(isIncognitoMode) },
                                    onToggleIncognito = { viewModel.switchMode(!isIncognitoMode) },
                                )
                            }
                            if (showTopAddressBar) {
                                addressBarContent()
                            }
                            if (findInPageState.isVisible) {
                                FindInPageBar(
                                    state = findInPageState,
                                    onQueryChanged = viewModel::updateFindQuery,
                                    onPrev = { viewModel.findNextMatch(false) },
                                    onNext = { viewModel.findNextMatch(true) },
                                    onClose = viewModel::closeFindInPage,
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                val showBottomArea = !isFullscreenBrowsing && !isVideoFullscreen &&
                    (hasActivePage || preferences.addressBarPosition == AddressBarPosition.BOTTOM)
                if (showBottomArea) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (preferences.addressBarPosition == AddressBarPosition.BOTTOM) {
                            addressBarContent()
                        }
                        BrowserBottomBar(
                            canGoBack = currentTab?.canGoBack == true,
                            canGoForward = currentTab?.canGoForward == true,
                            isBookmarked = isBookmarked,
                            isIncognito = isIncognitoMode,
                            showHomeButton = preferences.showHomeButton,
                            showBookmarkButton = preferences.showBookmarkButton,
                            tabCount = activeTabsCount,
                            onBack = { viewModel.goBack() },
                            onForward = viewModel::goForward,
                            onHome = viewModel::goHome,
                            onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                            onOpenTabs = { showTabSwitcher = true },
                            onOpenMenu = { showMenuSheet = true },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                if (!hasActivePage || (currentTab?.session == null && currentError == null)) {
                    HomeDashboard(
                        isIncognito = isIncognitoMode,
                        searchEngine = preferences.searchEngine,
                        adBlockerEnabled = preferences.adBlockerEnabled,
                        adBlockStats = adBlockStats,
                        safeBrowsingEnabled = preferences.safeBrowsingEnabled,
                        networkUiState = networkUiState,
                        shortcuts = quickShortcuts,
                        recentHistory = recentHistory,
                        recentlyClosedTabs = recentlyClosedTabs,
                        tabCount = activeTabsCount,
                        onFocusSearchBar = {
                            isHomeSearchActive = true
                            focusAddressBarSignal++
                        },
                        onVoiceSearch = launchVoiceSearch,
                        onGoogleShortcutClick = { viewModel.openUrlInCurrentTab("https://www.google.com") },
                        onOpenUrl = viewModel::openUrlInCurrentTab,
                        onReopenLastClosed = viewModel::restoreLastClosedTab,
                        onAddShortcut = viewModel::addQuickShortcut,
                        onRemoveShortcut = viewModel::removeQuickShortcut,
                        onToggleIncognito = { viewModel.switchMode(!isIncognitoMode) },
                        onToggleFastMode = viewModel::toggleFastMode,
                        onOpenTabs = { showTabSwitcher = true },
                        onOpenMenu = { showMenuSheet = true },
                        onOpenCloudSync = { viewModel.navigateDestination(BrowserDestination.CLOUD_SYNC) },
                        onOpenNetworkDashboard = { viewModel.navigateDestination(BrowserDestination.NETWORK) },
                        onOpenBookmarks = { viewModel.navigateDestination(BrowserDestination.BOOKMARKS) },
                        onOpenHistory = { viewModel.navigateDestination(BrowserDestination.HISTORY) },
                        onOpenDownloads = { viewModel.navigateDestination(BrowserDestination.DOWNLOADS) },
                        onOpenSettings = { viewModel.navigateDestination(BrowserDestination.SETTINGS) },
                    )
                } else {
                    PullToRefreshBox(
                        isRefreshing = currentTab.isLoading && currentTab.progress < 85,
                        onRefresh = { viewModel.reload() },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        currentTab.session?.RenderViewport(
                            modifier = Modifier.fillMaxSize(),
                            onExitFullscreenRequested = { exitCallback ->
                                exitVideoFullscreenCallback = exitCallback
                            },
                        )
                    }
                }

                if (currentError != null && currentTab != null) {
                    PageErrorOverlayCard(
                        error = currentError,
                        onRetry = { viewModel.reload() },
                        onGoBackToSafety = { viewModel.dismissTabErrorGoBack(currentTab.id) },
                        onRecoverCrash = { viewModel.recoverCrashedTab(currentTab.id) },
                    )
                }

                if (isFullscreenBrowsing && !isVideoFullscreen) {
                    FloatingActionButton(
                        onClick = viewModel::exitFullscreenBrowsing,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(20.dp),
                    ) {
                        Icon(Icons.Default.FullscreenExit, contentDescription = "Exit fullscreen")
                    }
                }
            }
        }

        if (isVideoFullscreen) {
            currentTab?.session?.RenderFullscreenOverlay(modifier = Modifier.fillMaxSize())
        }

        AnimatedVisibility(
            visible = showTabSwitcher,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ChromeTabGridOverview(
                normalTabs = normalTabs,
                incognitoTabs = incognitoTabs,
                isIncognitoSelected = isIncognitoMode,
                activeTabId = currentTab?.id.orEmpty(),
                recentlyClosedTabs = recentlyClosedTabs,
                onSelectMode = viewModel::switchMode,
                onSelectTab = viewModel::switchToTab,
                onNewTab = viewModel::createNewTab,
                onDuplicateTab = viewModel::duplicateTab,
                onCloseTab = viewModel::closeTab,
                onCloseAllTabs = viewModel::closeAllTabs,
                onRestoreLastClosed = viewModel::restoreLastClosedTab,
                onDismiss = { showTabSwitcher = false },
            )
        }
    }

    if (showSiteInfoSheet) {
        ChromeSiteInfoSheet(
            url = currentUrl,
            pageTitle = currentTab?.title.orEmpty(),
            securityStatus = currentTab?.securityStatus ?: SecurityStatus.INTERNAL_HOME,
            isDesktopMode = currentTab?.isDesktopMode == true,
            adBlockerEnabled = preferences.adBlockerEnabled,
            blockedCount = currentTab?.blockedTrackersCount ?: 0,
            sitePermissions = savedSitePermissions,
            onToggleDesktopMode = viewModel::toggleDesktopMode,
            onToggleAdBlocker = viewModel::setAdBlockerEnabled,
            onRevokePermission = viewModel::revokeSitePermission,
            onClearCookiesAndCache = {
                viewModel.clearBrowsingData(
                    clearHistory = false,
                    clearCache = true,
                    clearCookies = true,
                    clearSiteStorage = false,
                    clearClosedTabs = false,
                )
            },
            onCopyUrl = viewModel::copyCurrentUrl,
            onShare = viewModel::shareCurrentPage,
            onOpenSettings = { viewModel.navigateDestination(BrowserDestination.SETTINGS) },
            onDismiss = { showSiteInfoSheet = false },
        )
    }

    if (showMenuSheet) {
        BrowserMenuSheet(
            hasActivePage = hasActivePage,
            canGoForward = currentTab?.canGoForward == true,
            isLoading = currentTab?.isLoading == true,
            isIncognito = isIncognitoMode,
            isBookmarked = isBookmarked,
            isDesktopMode = currentTab?.isDesktopMode == true,
            adBlockerEnabled = preferences.adBlockerEnabled,
            blockedCount = currentTab?.blockedTrackersCount ?: 0,
            fastModeEnabled = networkUiState.fastModeEnabled,
            networkStatusLabel = "${networkUiState.networkSnapshot.connectionType.label} • ${networkUiState.autoBdixStatus.label}",
            textZoomPercent = preferences.textZoomPercent,
            recentlyClosedTabs = recentlyClosedTabs,
            onForward = viewModel::goForward,
            onReloadOrStop = {
                if (currentTab?.isLoading == true) viewModel.stopLoading() else viewModel.reload()
            },
            onOpenSiteInfo = { showSiteInfoSheet = true },
            onNewTab = { viewModel.createNewTab(isIncognito = false) },
            onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
            onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
            onToggleDesktopMode = viewModel::toggleDesktopMode,
            onToggleAdBlocker = viewModel::setAdBlockerEnabled,
            onToggleFastMode = viewModel::toggleFastMode,
            onFindInPage = viewModel::openFindInPage,
            onZoomChange = viewModel::setActiveTabTextZoom,
            onAddToHomeShortcuts = {
                if (currentUrl.isNotBlank()) {
                    viewModel.addQuickShortcut(currentTab?.title.orEmpty(), currentUrl)
                }
            },
            onSaveOffline = viewModel::saveCurrentPageOffline,
            onDownloadPage = { viewModel.downloadPageOrLink(currentUrl) },
            onShare = viewModel::shareCurrentPage,
            onCopyUrl = viewModel::copyCurrentUrl,
            onOpenExternally = viewModel::openCurrentPageExternally,
            onToggleFullscreen = viewModel::toggleFullscreenBrowsing,
            onReopenClosedUrl = { url -> viewModel.openUrlInNewTab(url, isIncognito = false) },
            onOpenNetworkDashboard = { viewModel.navigateDestination(BrowserDestination.NETWORK) },
            onOpenBookmarks = { viewModel.navigateDestination(BrowserDestination.BOOKMARKS) },
            onOpenHistory = { viewModel.navigateDestination(BrowserDestination.HISTORY) },
            onOpenDownloads = { viewModel.navigateDestination(BrowserDestination.DOWNLOADS) },
            onOpenCloudSync = { viewModel.navigateDestination(BrowserDestination.CLOUD_SYNC) },
            onOpenSettings = { viewModel.navigateDestination(BrowserDestination.SETTINGS) },
            onDismiss = { showMenuSheet = false },
        )
    }

    BrowserPromptDialogs(
        prompt = activePrompt,
        migrationPreview = migrationPreview,
        onRequestAndroidPermissionsAndGrant = { types, onResult ->
            val neededAndroidPerms = buildList {
                if (SitePermissionType.CAMERA in types) add(Manifest.permission.CAMERA)
                if (SitePermissionType.MICROPHONE in types) add(Manifest.permission.RECORD_AUDIO)
                if (SitePermissionType.LOCATION in types) add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }.filter { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }

            if (neededAndroidPerms.isEmpty()) {
                onResult(true)
            } else {
                pendingPermissionResultCallback = onResult
                runtimePermissionLauncher.launch(neededAndroidPerms.toTypedArray())
            }
        },
        onConfirmExternalApp = viewModel::confirmExternalAppOpen,
        onDismissPrompt = viewModel::dismissPrompt,
        onConfirmMigration = { preview -> viewModel.confirmEngineMigration(preview.destinationEngine) },
        onDismissMigration = viewModel::dismissMigrationPreview,
    )

    AppUpdateDialog(
        updateState = appUpdateState,
        onDownloadUpdate = viewModel::downloadAppUpdate,
        onOpenDownloadsFolder = viewModel::openDownloadedAppUpdate,
        onOpenGitHubRelease = viewModel::openAppUpdateReleasePage,
        onDismiss = viewModel::dismissAppUpdatePrompt,
    )
}
