package com.example.blackbrowser.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.blackbrowser.core.EngineMigrationService
import com.example.blackbrowser.core.MigrationPreview
import com.example.blackbrowser.core.TabManager
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.data.cache.FaviconCache
import com.example.blackbrowser.data.local.BlackBrowserDatabase
import com.example.blackbrowser.data.local.entity.BookmarkEntity
import com.example.blackbrowser.data.local.entity.BookmarkFolderEntity
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import com.example.blackbrowser.data.local.entity.DownloadStatus
import com.example.blackbrowser.data.local.entity.HistoryEntity
import com.example.blackbrowser.data.local.entity.QuickShortcutEntity
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import com.example.blackbrowser.data.local.entity.SavedTabEntity
import com.example.blackbrowser.data.preferences.AddressBarPosition
import com.example.blackbrowser.data.preferences.AppThemeMode
import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.example.blackbrowser.data.preferences.BrowserPreferencesRepository
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.data.preferences.StartupBehavior
import com.example.blackbrowser.data.repository.BookmarkRepository
import com.example.blackbrowser.data.repository.DownloadRepository
import com.example.blackbrowser.data.repository.HistoryRepository
import com.example.blackbrowser.data.repository.QuickShortcutRepository
import com.example.blackbrowser.data.repository.TabPersistenceRepository
import com.example.blackbrowser.engine.api.BrowserEngine
import com.example.blackbrowser.engine.api.BrowserEngineFactory
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineEvents
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.engine.api.JsDialogType
import com.example.blackbrowser.engine.api.NetworkErrorCategory
import com.example.blackbrowser.engine.api.SecurityStatus
import com.example.blackbrowser.engine.api.SitePermissionType
import com.example.blackbrowser.engine.api.SslCertificateSummary
import com.example.blackbrowser.engine.chromium.ChromiumEngine
import com.example.blackbrowser.engine.webview.WebViewEngine
import com.example.blackbrowser.network.AndroidNetworkMonitor
import com.example.blackbrowser.network.AutoBdixController
import com.example.blackbrowser.network.BdixRouteAnalyzer
import com.example.blackbrowser.network.BlackNetworkUiState
import com.example.blackbrowser.network.DataStoreBdixPreferencesGateway
import com.example.blackbrowser.network.IspCompatibilityHint
import com.example.blackbrowser.network.NetworkMode
import com.example.blackbrowser.security.ResolvedInput
import com.example.blackbrowser.security.SecurityPolicy
import com.example.blackbrowser.security.SitePermissionEntry
import com.example.blackbrowser.security.SitePermissionManager
import com.example.blackbrowser.security.SystemAutofillStatus
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.example.blackbrowser.security.adblock.AdBlockFilterEngine
import com.example.blackbrowser.security.adblock.AdBlockStats
import com.example.blackbrowser.cloud.CloudAutoSyncManager
import com.example.blackbrowser.cloud.CloudTab
import com.example.blackbrowser.system.BrowserDownloadManager
import com.example.blackbrowser.system.DownloadStartResult
import com.example.blackbrowser.system.ShareAndExternalNavigator
import com.example.blackbrowser.update.AppUpdateUiState
import com.example.blackbrowser.update.GitHubUpdateController
import com.example.blackbrowser.update.GitHubUpdateParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class BrowserDestination {
    BROWSER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    NETWORK,
    CLOUD_SYNC,
    SETTINGS,
}

enum class SuggestionSource {
    BOOKMARK,
    HISTORY,
}

data class AutocompleteSuggestion(
    val title: String,
    val url: String,
    val source: SuggestionSource,
)

sealed interface PageErrorOverlay {
    data class NetworkError(
        val url: String,
        val category: NetworkErrorCategory,
        val errorCode: Int,
        val description: String,
    ) : PageErrorOverlay

    data class SslError(
        val summary: SslCertificateSummary,
    ) : PageErrorOverlay

    data class SafeBrowsingWarning(
        val url: String,
        val threatLabel: String,
    ) : PageErrorOverlay

    data class RendererCrashed(
        val url: String?,
    ) : PageErrorOverlay

    data class UnsupportedScheme(
        val url: String,
        val scheme: String,
    ) : PageErrorOverlay

    data class InvalidUrl(
        val url: String,
        val reason: String,
    ) : PageErrorOverlay
}

sealed interface BrowserPromptDialog {
    data class SitePermissionPrompt(
        val origin: String,
        val types: Set<SitePermissionType>,
        val onDecision: (granted: Boolean) -> Unit,
    ) : BrowserPromptDialog

    data class GeolocationPrompt(
        val origin: String,
        val onDecision: (granted: Boolean, retain: Boolean) -> Unit,
    ) : BrowserPromptDialog

    data class JsDialogPrompt(
        val type: JsDialogType,
        val originUrl: String,
        val message: String,
        val defaultValue: String?,
        val onConfirm: (String?) -> Unit,
        val onCancel: () -> Unit,
    ) : BrowserPromptDialog

    data class ExternalAppPrompt(
        val url: String,
        val scheme: String,
    ) : BrowserPromptDialog
}

data class PendingFileChooserRequest(
    val acceptTypes: List<String>,
    val allowMultiple: Boolean,
    val onFilesSelected: (List<Uri>) -> Unit,
)

data class FindInPageUiState(
    val isVisible: Boolean = false,
    val query: String = "",
    val activeMatchIndex: Int = 0,
    val totalMatches: Int = 0,
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = BlackBrowserDatabase.getInstance(appContext)
    val preferencesRepo = BrowserPreferencesRepository(appContext)
    val bookmarkRepo = BookmarkRepository(database.bookmarkDao())
    val historyRepo = HistoryRepository(database.historyDao())
    private val tabPersistenceRepo = TabPersistenceRepository(
        dao = database.recentlyClosedTabDao(),
        savedTabDao = database.savedTabDao(),
    )
    private val downloadRepo = DownloadRepository(database.downloadMetadataDao())
    val shortcutRepo = QuickShortcutRepository(database.quickShortcutDao())
    private val faviconCache = FaviconCache(appContext)
    val sitePermissionManager = SitePermissionManager(appContext)

    private val adBlockEngine = AdBlockFilterEngine()
    private val engineFactory = BrowserEngineFactory(
        webViewEngineProvider = { WebViewEngine(appContext, adBlockEngine) },
        chromiumEngineProvider = { ChromiumEngine() },
    )
    private val migrationService = EngineMigrationService(engineFactory)
    private val tabManager = TabManager()
    private val downloadManager = BrowserDownloadManager(appContext, downloadRepo, viewModelScope)
    private val networkMonitor = AndroidNetworkMonitor(appContext)
    private val routeAnalyzer = BdixRouteAnalyzer()
    private val bdixController = AutoBdixController(
        networkProvider = networkMonitor,
        routeAnalyzer = routeAnalyzer,
        prefsGateway = DataStoreBdixPreferencesGateway(preferencesRepo),
        scope = viewModelScope,
    )

    private var activeEngine: BrowserEngine
    private val sessionJobs = ConcurrentHashMap<String, Job>()
    private val cloudAutoSync by lazy { CloudAutoSyncManager(appContext, viewModelScope) }
    private var lastRecordedHistoryUrl: String = ""
    private var lastRecordedHistoryVisitedAtMs: Long = 0L

    private val _currentDestination = MutableStateFlow(BrowserDestination.BROWSER)
    val currentDestination: StateFlow<BrowserDestination> = _currentDestination.asStateFlow()

    private val _normalTabs = MutableStateFlow<List<TabRecord>>(emptyList())
    val normalTabs: StateFlow<List<TabRecord>> = _normalTabs.asStateFlow()

    private val _incognitoTabs = MutableStateFlow<List<TabRecord>>(emptyList())
    val incognitoTabs: StateFlow<List<TabRecord>> = _incognitoTabs.asStateFlow()

    private val _isIncognitoMode = MutableStateFlow(false)
    val isIncognitoMode: StateFlow<Boolean> = _isIncognitoMode.asStateFlow()

    private val _activeNormalTabId = MutableStateFlow("")
    private val _activeIncognitoTabId = MutableStateFlow("")

    val activeTab: StateFlow<TabRecord?> = kotlinx.coroutines.flow.combine(
        _isIncognitoMode,
        _normalTabs,
        _incognitoTabs,
        _activeNormalTabId,
        _activeIncognitoTabId,
    ) { incognito, normal, priv, normalId, privId ->
        val id = if (incognito) privId else normalId
        val list = if (incognito) priv else normal
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isFullscreenBrowsing = MutableStateFlow(false)
    val isFullscreenBrowsing: StateFlow<Boolean> = _isFullscreenBrowsing.asStateFlow()

    private val _isVideoFullscreen = MutableStateFlow(false)
    val isVideoFullscreen: StateFlow<Boolean> = _isVideoFullscreen.asStateFlow()

    private val _findInPageState = MutableStateFlow(FindInPageUiState())
    val findInPageState: StateFlow<FindInPageUiState> = _findInPageState.asStateFlow()

    private val _tabErrorOverlays = MutableStateFlow<Map<String, PageErrorOverlay>>(emptyMap())
    val tabErrorOverlays: StateFlow<Map<String, PageErrorOverlay>> = _tabErrorOverlays.asStateFlow()

    private val _activePrompt = MutableStateFlow<BrowserPromptDialog?>(null)
    val activePrompt: StateFlow<BrowserPromptDialog?> = _activePrompt.asStateFlow()

    private val _pendingFileChooser = MutableStateFlow<PendingFileChooserRequest?>(null)
    val pendingFileChooser: StateFlow<PendingFileChooserRequest?> = _pendingFileChooser.asStateFlow()

    private val _suggestions = MutableStateFlow<List<AutocompleteSuggestion>>(emptyList())
    val suggestions: StateFlow<List<AutocompleteSuggestion>> = _suggestions.asStateFlow()

    private val _adBlockStats = MutableStateFlow(AdBlockStats())
    val adBlockStats: StateFlow<AdBlockStats> = _adBlockStats.asStateFlow()

    private val _autofillStatus = MutableStateFlow(SecurityPolicy.getSystemAutofillStatus(appContext))
    val autofillStatus: StateFlow<SystemAutofillStatus> = _autofillStatus.asStateFlow()

    private val _migrationPreview = MutableStateFlow<MigrationPreview?>(null)
    val migrationPreview: StateFlow<MigrationPreview?> = _migrationPreview.asStateFlow()

    private val _activeEngineInfo = MutableStateFlow<Pair<String, String>>("" to "")
    val activeEngineInfo: StateFlow<Pair<String, String>> = _activeEngineInfo.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _notificationPermissionRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val notificationPermissionRequests = _notificationPermissionRequests.asSharedFlow()

    val preferences: StateFlow<BrowserPreferences> = preferencesRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserPreferences())

    val bookmarks: StateFlow<List<BookmarkEntity>> = bookmarkRepo.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarkFolders: StateFlow<List<BookmarkFolderEntity>> = bookmarkRepo.allFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = historyRepo.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentHistory: StateFlow<List<HistoryEntity>> = historyRepo.observeRecent(8)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyClosedTabs: StateFlow<List<RecentlyClosedTabEntity>> = tabPersistenceRepo.recentlyClosedTabs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadMetadataEntity>> = downloadRepo.allDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickShortcuts: StateFlow<List<QuickShortcutEntity>> = shortcutRepo.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedSitePermissions: StateFlow<List<SitePermissionEntry>> = sitePermissionManager.savedPermissions
    val networkUiState: StateFlow<BlackNetworkUiState> = bdixController.uiState

    private val githubUpdateController = GitHubUpdateController(
        appContext = appContext,
        scope = viewModelScope,
        preferencesFlow = preferences,
        downloadsFlow = downloads,
        downloadManager = downloadManager,
        onSaveDismissedTag = { tag -> preferencesRepo.setDismissedUpdateTag(tag) },
        onRequestNotificationPermission = { _notificationPermissionRequests.tryEmit(Unit) },
        onEmitToast = ::emitToast,
        onNavigateDownloadsFallback = { _currentDestination.value = BrowserDestination.DOWNLOADS },
    )
    val appUpdateState: StateFlow<AppUpdateUiState> = githubUpdateController.uiState

    init {
        val selection = engineFactory.selectAndInitialize(EngineType.WEBVIEW)
        activeEngine = selection.activeEngine
        _activeEngineInfo.value = activeEngine.displayName to activeEngine.engineVersion
        _adBlockStats.value = adBlockEngine.getStats()

        downloadManager.startWatchingActiveDownloads()
        bdixController.start()
        githubUpdateController.start()

        viewModelScope.launch {
            val prefs = preferencesRepo.preferencesFlow.first()
            val savedTabs = if (prefs.startupBehavior == StartupBehavior.RESTORE_TABS) {
                withContext(Dispatchers.IO) { tabPersistenceRepo.getSavedNormalTabs() }
            } else {
                emptyList()
            }

            if (savedTabs.isNotEmpty()) {
                val restoredTabs = savedTabs.map { saved ->
                    TabRecord(
                        id = saved.id,
                        title = saved.title.ifBlank { "New Tab" },
                        url = saved.url,
                        isIncognito = false,
                        isDesktopMode = saved.isDesktopMode,
                        securityStatus = when {
                            saved.url.isBlank() || saved.url.startsWith("blackbrowser://") -> SecurityStatus.INTERNAL_HOME
                            UrlValidatorAndResolver.isHttpsUrl(saved.url) -> SecurityStatus.SECURE_HTTPS
                            else -> SecurityStatus.INSECURE_HTTP
                        },
                        isSuspended = true,
                    )
                }
                val activeSaved = savedTabs.firstOrNull { it.isActive } ?: savedTabs.first()
                _normalTabs.value = restoredTabs
                _activeNormalTabId.value = activeSaved.id
                if (activeSaved.url.isNotBlank() && !activeSaved.url.startsWith("blackbrowser://")) {
                    activateAndLoadTab(activeSaved.id, isIncognito = false, urlToLoad = activeSaved.url)
                }
            } else {
                val initialTab = TabRecord(
                    title = "Black Browser",
                    url = if (prefs.startupBehavior == StartupBehavior.HOMEPAGE &&
                        prefs.homepageUrl != BrowserPreferences.INTERNAL_HOMEPAGE_URI
                    ) {
                        prefs.homepageUrl
                    } else {
                        ""
                    },
                    isIncognito = false,
                    isDesktopMode = prefs.desktopSiteDefault,
                )
                _normalTabs.value = listOf(initialTab)
                _activeNormalTabId.value = initialTab.id
                if (initialTab.url.isNotBlank()) {
                    activateAndLoadTab(initialTab.id, isIncognito = false, urlToLoad = initialTab.url)
                }
            }
        }
    }

    fun getCurrentTab(): TabRecord? {
        val incognito = _isIncognitoMode.value
        val id = if (incognito) _activeIncognitoTabId.value else _activeNormalTabId.value
        val list = if (incognito) _incognitoTabs.value else _normalTabs.value
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    fun getActiveTabId(incognito: Boolean = _isIncognitoMode.value): String {
        return if (incognito) _activeIncognitoTabId.value else _activeNormalTabId.value
    }

    fun navigateDestination(destination: BrowserDestination) {
        _currentDestination.value = destination
        if (destination == BrowserDestination.SETTINGS) {
            refreshAutofillStatus()
        }
    }

    fun refreshAutofillStatus() {
        _autofillStatus.value = SecurityPolicy.getSystemAutofillStatus(appContext)
    }

    fun navigateToInput(rawInput: String) {
        val prefs = preferences.value
        when (val resolved = UrlValidatorAndResolver.resolveUserInput(rawInput, prefs.searchEngine)) {
            is ResolvedInput.WebUrl -> openUrlInCurrentTab(resolved.url)
            is ResolvedInput.SearchQuery -> {
                if (resolved.query.isNotBlank()) {
                    openUrlInCurrentTab(resolved.searchUrl)
                }
            }
            is ResolvedInput.BlockedScheme -> {
                val tab = getCurrentTab() ?: return
                _currentDestination.value = BrowserDestination.BROWSER
                setTabError(
                    tab.id,
                    PageErrorOverlay.UnsupportedScheme(resolved.rawInput, resolved.scheme),
                )
            }
            is ResolvedInput.InvalidUrl -> {
                val tab = getCurrentTab() ?: return
                _currentDestination.value = BrowserDestination.BROWSER
                updateTab(tab.id, tab.isIncognito) { it.copy(url = resolved.rawInput, isLoading = false) }
                setTabError(
                    tab.id,
                    PageErrorOverlay.InvalidUrl(resolved.rawInput, resolved.reason),
                )
            }
        }
        _suggestions.value = emptyList()
    }

    fun openUrlInCurrentTab(url: String) {
        val current = getCurrentTab()
        if (current == null) {
            openUrlInNewTab(url, _isIncognitoMode.value)
            return
        }
        if (_findInPageState.value.isVisible) closeFindInPage()
        _currentDestination.value = BrowserDestination.BROWSER
        clearTabError(current.id)
        activateAndLoadTab(current.id, current.isIncognito, url)
        if (!current.isIncognito) persistNormalTabsAsync()
    }

    fun openUrlInNewTab(url: String, isIncognito: Boolean = _isIncognitoMode.value) {
        val prefs = preferences.value
        val newTab = TabRecord(
            title = UrlValidatorAndResolver.extractHost(url).ifBlank { "New Tab" },
            url = url,
            isIncognito = isIncognito,
            isDesktopMode = prefs.desktopSiteDefault,
        )
        if (_findInPageState.value.isVisible) closeFindInPage()
        addTab(newTab)
        _currentDestination.value = BrowserDestination.BROWSER
        if (url.isNotBlank() && !url.startsWith("blackbrowser://")) {
            activateAndLoadTab(newTab.id, isIncognito, url)
        }
        if (!isIncognito) persistNormalTabsAsync()
    }

    fun createNewTab(isIncognito: Boolean = _isIncognitoMode.value) {
        val prefs = preferences.value
        val tab = TabRecord(
            title = if (isIncognito) "Private Tab" else "New Tab",
            url = "",
            isIncognito = isIncognito,
            isDesktopMode = prefs.desktopSiteDefault,
        )
        if (_findInPageState.value.isVisible) closeFindInPage()
        addTab(tab)
        _currentDestination.value = BrowserDestination.BROWSER
        if (!isIncognito) persistNormalTabsAsync()
    }

    fun switchMode(incognito: Boolean) {
        if (_findInPageState.value.isVisible) closeFindInPage()
        pauseAllLiveSessions()
        _isIncognitoMode.value = incognito
        if (incognito && _incognitoTabs.value.isEmpty()) {
            createNewTab(isIncognito = true)
        } else {
            val active = getCurrentTab()
            if (active != null && active.url.isNotBlank()) {
                ensureSessionActivated(active)
            }
        }
    }

    fun switchToTab(tabId: String, isIncognito: Boolean) {
        if (_findInPageState.value.isVisible) closeFindInPage()
        pauseAllLiveSessions(exceptTabId = tabId)
        _isIncognitoMode.value = isIncognito
        if (isIncognito) {
            _activeIncognitoTabId.value = tabId
        } else {
            _activeNormalTabId.value = tabId
            persistNormalTabsAsync()
        }
        val tab = getCurrentTab() ?: return
        if (tab.url.isNotBlank() && !tab.url.startsWith("blackbrowser://")) {
            ensureSessionActivated(tab)
        }
        _currentDestination.value = BrowserDestination.BROWSER
    }

    fun duplicateTab(tabId: String, isIncognito: Boolean) {
        val sourceList = if (isIncognito) _incognitoTabs.value else _normalTabs.value
        val source = sourceList.firstOrNull { it.id == tabId } ?: return
        val copy = TabRecord(
            title = source.title,
            url = source.url,
            isIncognito = isIncognito,
            isDesktopMode = source.isDesktopMode,
        )
        addTab(copy)
        if (copy.url.isNotBlank()) {
            activateAndLoadTab(copy.id, isIncognito, copy.url)
        }
        if (!isIncognito) persistNormalTabsAsync()
    }

    fun closeTab(tabId: String, isIncognito: Boolean) {
        val listFlow = if (isIncognito) _incognitoTabs else _normalTabs
        val currentList = listFlow.value
        val target = currentList.firstOrNull { it.id == tabId } ?: return

        sessionJobs.remove(tabId)?.cancel()
        target.session?.destroy()
        clearTabError(tabId)

        if (!isIncognito && target.url.isNotBlank()) {
            viewModelScope.launch {
                tabPersistenceRepo.saveRecentlyClosed(
                    url = target.url,
                    title = target.title,
                    isDesktopMode = target.isDesktopMode,
                    isIncognito = false,
                )
            }
        }

        val remaining = currentList.filterNot { it.id == tabId }
        listFlow.value = remaining

        if (isIncognito && remaining.isEmpty()) {
            cleanupIncognitoSessionData()
            _isIncognitoMode.value = false
            _activeIncognitoTabId.value = ""
            return
        }

        if (!isIncognito && remaining.isEmpty()) {
            val fresh = TabRecord(
                title = "New Tab",
                url = "",
                isIncognito = false,
                isDesktopMode = preferences.value.desktopSiteDefault,
            )
            _normalTabs.value = listOf(fresh)
            _activeNormalTabId.value = fresh.id
            persistNormalTabsAsync()
            return
        }

        val activeIdFlow = if (isIncognito) _activeIncognitoTabId else _activeNormalTabId
        if (activeIdFlow.value == tabId) {
            val next = remaining.last()
            activeIdFlow.value = next.id
            if (next.url.isNotBlank()) {
                ensureSessionActivated(next)
            }
        }
        if (!isIncognito) persistNormalTabsAsync()
    }

    fun closeAllTabs(isIncognito: Boolean) {
        val listFlow = if (isIncognito) _incognitoTabs else _normalTabs
        val tabs = listFlow.value
        tabs.forEach { tab ->
            sessionJobs.remove(tab.id)?.cancel()
            tab.session?.destroy()
            clearTabError(tab.id)
        }
        listFlow.value = emptyList()

        if (isIncognito) {
            cleanupIncognitoSessionData()
            _activeIncognitoTabId.value = ""
            _isIncognitoMode.value = false
            emitToast("Private session cleared")
        } else {
            val fresh = TabRecord(
                title = "New Tab",
                url = "",
                isIncognito = false,
                isDesktopMode = preferences.value.desktopSiteDefault,
            )
            _normalTabs.value = listOf(fresh)
            _activeNormalTabId.value = fresh.id
            persistNormalTabsAsync()
        }
    }

    fun restoreLastClosedTab() {
        viewModelScope.launch {
            val closed = tabPersistenceRepo.popMostRecent()
            if (closed == null) {
                emitToast("No recently closed tabs available")
                return@launch
            }
            _isIncognitoMode.value = false
            val restored = TabRecord(
                title = closed.title,
                url = closed.url,
                isIncognito = false,
                isDesktopMode = closed.isDesktopMode,
            )
            addTab(restored)
            activateAndLoadTab(restored.id, isIncognito = false, urlToLoad = restored.url)
            persistNormalTabsAsync()
        }
    }

    fun goBack(): Boolean {
        val tab = getCurrentTab() ?: return false
        clearTabError(tab.id)
        if (tab.session != null && tab.canGoBack) {
            tab.session.goBack()
            return true
        }
        return false
    }

    fun goForward() {
        val tab = getCurrentTab() ?: return
        clearTabError(tab.id)
        tab.session?.goForward()
    }

    fun reload() {
        val tab = getCurrentTab() ?: return
        if (tab.url.isBlank()) return
        when (val check = UrlValidatorAndResolver.resolveUserInput(tab.url, preferences.value.searchEngine)) {
            is ResolvedInput.InvalidUrl -> {
                setTabError(tab.id, PageErrorOverlay.InvalidUrl(check.rawInput, check.reason))
                return
            }
            is ResolvedInput.BlockedScheme -> {
                setTabError(tab.id, PageErrorOverlay.UnsupportedScheme(check.rawInput, check.scheme))
                return
            }
            else -> Unit
        }
        clearTabError(tab.id)
        if (tab.session == null) {
            activateAndLoadTab(tab.id, tab.isIncognito, tab.url)
        } else {
            tab.session.reload()
        }
    }

    fun stopLoading() {
        getCurrentTab()?.session?.stopLoading()
    }

    fun goHome() {
        val tab = getCurrentTab() ?: return
        clearTabError(tab.id)
        tab.session?.stopLoading()
        updateTab(tab.id, tab.isIncognito) {
            it.copy(
                url = "",
                title = if (tab.isIncognito) "Private Tab" else "New Tab",
                isLoading = false,
                progress = 0,
                securityStatus = SecurityStatus.INTERNAL_HOME,
            )
        }
        if (!tab.isIncognito) persistNormalTabsAsync()
        _currentDestination.value = BrowserDestination.BROWSER
    }

    fun toggleDesktopMode() {
        val tab = getCurrentTab() ?: return
        val newDesktop = !tab.isDesktopMode
        updateTab(tab.id, tab.isIncognito) { it.copy(isDesktopMode = newDesktop) }
        tab.session?.setDesktopMode(newDesktop)
        emitToast(if (newDesktop) "Desktop site enabled" else "Mobile site enabled")
    }

    fun setActiveTabTextZoom(percent: Int) {
        val clamped = percent.coerceIn(50, 200)
        viewModelScope.launch {
            preferencesRepo.setTextZoomPercent(clamped)
            cloudAutoSync.syncPreferences(preferencesRepo.preferencesFlow.first())
        }
        val tab = getCurrentTab() ?: return
        tab.session?.setTextZoom(clamped)
    }

    fun toggleFullscreenBrowsing() {
        _isFullscreenBrowsing.update { !it }
    }

    fun exitFullscreenBrowsing() {
        _isFullscreenBrowsing.value = false
    }

    fun toggleBookmarkCurrentPage() {
        val tab = getCurrentTab() ?: return
        if (tab.isIncognito) {
            emitToast("Bookmarks cannot be created from Incognito tabs")
            return
        }
        if (tab.url.isBlank()) {
            emitToast("Open a website first to bookmark it")
            return
        }
        viewModelScope.launch {
            val already = bookmarkRepo.isBookmarked(tab.url)
            if (already) {
                bookmarkRepo.removeByUrl(tab.url)
                cloudAutoSync.deleteBookmarkByUrl(tab.url)
                emitToast("Bookmark removed")
            } else {
                bookmarkRepo.addOrUpdateBookmark(title = tab.title, url = tab.url)
                cloudAutoSync.syncBookmark(title = tab.title, url = tab.url)
                emitToast("Saved to Bookmarks")
            }
        }
    }

    fun addBookmarkManual(title: String, url: String, folderId: Long?) {
        val normalizedUrl = when (val res = UrlValidatorAndResolver.resolveUserInput(url, preferences.value.searchEngine)) {
            is ResolvedInput.WebUrl -> res.url
            is ResolvedInput.BlockedScheme -> {
                emitToast("Cannot bookmark blocked URL scheme (${res.scheme})")
                return
            }
            is ResolvedInput.InvalidUrl -> {
                emitToast(res.reason)
                return
            }
            is ResolvedInput.SearchQuery -> {
                emitToast("Please enter a valid website URL")
                return
            }
        }
        viewModelScope.launch {
            bookmarkRepo.addOrUpdateBookmark(title, normalizedUrl, folderId)
            val folderName = folderId?.let { id -> bookmarkFolders.value.firstOrNull { it.id == id }?.name }
            cloudAutoSync.syncBookmark(title = title, url = normalizedUrl, folderName = folderName)
            emitToast("Bookmark saved")
        }
    }

    fun updateBookmark(bookmark: BookmarkEntity) {
        val normalizedUrl = when (val res = UrlValidatorAndResolver.resolveUserInput(bookmark.url, preferences.value.searchEngine)) {
            is ResolvedInput.WebUrl -> res.url
            is ResolvedInput.BlockedScheme -> {
                emitToast("Cannot save blocked URL scheme (${res.scheme})")
                return
            }
            is ResolvedInput.InvalidUrl -> {
                emitToast(res.reason)
                return
            }
            is ResolvedInput.SearchQuery -> {
                emitToast("Please enter a valid website URL")
                return
            }
        }
        val oldUrl = bookmarks.value.firstOrNull { it.id == bookmark.id }?.url
        viewModelScope.launch {
            val updated = bookmarkRepo.updateBookmark(bookmark.copy(url = normalizedUrl))
            if (updated) {
                if (oldUrl != null && !oldUrl.equals(normalizedUrl, ignoreCase = true)) {
                    cloudAutoSync.deleteBookmarkByUrl(oldUrl)
                }
                val folderName = bookmark.folderId?.let { id -> bookmarkFolders.value.firstOrNull { it.id == id }?.name }
                cloudAutoSync.syncBookmark(title = bookmark.title, url = normalizedUrl, folderName = folderName)
                emitToast("Bookmark updated")
            } else {
                emitToast("A bookmark for this URL already exists")
            }
        }
    }

    fun deleteBookmark(id: Long) {
        val urlToDelete = bookmarks.value.firstOrNull { it.id == id }?.url
        viewModelScope.launch {
            bookmarkRepo.removeById(id)
            if (urlToDelete != null) {
                cloudAutoSync.deleteBookmarkByUrl(urlToDelete)
            }
        }
    }

    fun createBookmarkFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { bookmarkRepo.createFolder(name) }
    }

    fun deleteBookmarkFolder(folderId: Long) {
        viewModelScope.launch { bookmarkRepo.deleteFolder(folderId) }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch { historyRepo.deleteEntry(id) }
    }

    fun clearAllHistory() {
        lastRecordedHistoryUrl = ""
        lastRecordedHistoryVisitedAtMs = 0L
        viewModelScope.launch {
            historyRepo.clearAll()
            emitToast("Browsing history cleared")
        }
    }

    fun addQuickShortcut(title: String, rawUrl: String) {
        val resolved = UrlValidatorAndResolver.resolveUserInput(rawUrl, preferences.value.searchEngine)
        val url = when (resolved) {
            is ResolvedInput.WebUrl -> resolved.url
            is ResolvedInput.InvalidUrl -> {
                emitToast(resolved.reason)
                return
            }
            else -> {
                emitToast("Enter a valid website URL for shortcut")
                return
            }
        }
        val cleanTitle = title.trim().ifBlank { UrlValidatorAndResolver.extractHost(url) }
        viewModelScope.launch {
            shortcutRepo.addShortcut(cleanTitle, url)
            cloudAutoSync.syncShortcut(cleanTitle, url)
            emitToast("Shortcut added")
        }
    }

    fun removeQuickShortcut(id: Long) {
        val urlToDelete = quickShortcuts.value.firstOrNull { it.id == id }?.url
        viewModelScope.launch {
            shortcutRepo.removeShortcut(id)
            if (urlToDelete != null) {
                cloudAutoSync.deleteShortcutByUrl(urlToDelete)
            }
        }
    }

    fun saveCurrentPageOffline() {
        val tab = getCurrentTab() ?: return
        val session = tab.session
        if (session == null || tab.url.isBlank()) {
            emitToast("Open a webpage first to save it offline")
            return
        }
        if (tab.isIncognito) {
            emitToast("Offline page saving is disabled in Incognito mode")
            return
        }
        val host = UrlValidatorAndResolver.extractHost(tab.url).ifBlank { "webpage" }
        val fileName = "${host}_${System.currentTimeMillis()}.mht"
        val offlineDir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "OfflinePages").apply {
            mkdirs()
        }
        val targetFile = File(offlineDir, fileName)
        session.saveWebArchive(targetFile.absolutePath) { savedPath ->
            if (savedPath != null) {
                viewModelScope.launch {
                    downloadRepo.insert(
                        DownloadMetadataEntity(
                            fileName = fileName,
                            url = tab.url,
                            mimeType = "multipart/related",
                            localUri = Uri.fromFile(File(savedPath)).toString(),
                            totalBytes = File(savedPath).length(),
                            downloadedBytes = File(savedPath).length(),
                            status = DownloadStatus.SUCCESSFUL.name,
                        ),
                    )
                }
                emitToast("Saved offline copy: $fileName")
            } else {
                emitToast("This webpage could not be archived offline")
            }
        }
    }

    fun downloadPageOrLink(url: String) {
        if (url.isBlank()) {
            emitToast("No active page URL to download")
            return
        }
        _notificationPermissionRequests.tryEmit(Unit)
        viewModelScope.launch {
            when (
                val result = downloadManager.enqueueDownload(
                    url = url,
                    userAgent = "",
                    contentDisposition = null,
                    mimeType = "text/html",
                    contentLength = -1L,
                    subFolder = preferences.value.defaultDownloadFolder,
                )
            ) {
                is DownloadStartResult.Started -> emitToast("Downloading ${result.fileName}")
                is DownloadStartResult.Failed -> emitToast(result.reason)
            }
        }
    }

    fun openDownload(entity: DownloadMetadataEntity) {
        val res = downloadManager.openDownloadedFile(entity)
        res.onFailure { emitToast(it.message ?: "Unable to open downloaded file") }
    }

    fun cancelDownload(entity: DownloadMetadataEntity) {
        viewModelScope.launch { downloadManager.cancelDownload(entity) }
    }

    fun deleteDownload(entity: DownloadMetadataEntity, deleteFileFromDisk: Boolean) {
        viewModelScope.launch { downloadManager.deleteDownload(entity, deleteFileFromDisk) }
    }

    fun copyCurrentUrl() {
        val url = getCurrentTab()?.url.orEmpty()
        if (url.isBlank()) return
        ShareAndExternalNavigator.copyToClipboard(appContext, "Website URL", url)
        emitToast("URL copied to clipboard")
    }

    fun shareCurrentPage() {
        val tab = getCurrentTab() ?: return
        if (tab.url.isBlank()) return
        ShareAndExternalNavigator.shareUrl(appContext, tab.title, tab.url)
    }

    fun openCurrentPageExternally() {
        val url = getCurrentTab()?.url.orEmpty()
        if (url.isBlank()) return
        ShareAndExternalNavigator.openExternalUrl(appContext, url)
            .onFailure { emitToast(it.message ?: "Unable to open externally") }
    }

    fun openAutofillSystemSettings() {
        ShareAndExternalNavigator.openSystemAutofillSettings(appContext)
            .onFailure { emitToast(it.message ?: "Unable to open system Autofill settings") }
    }

    // Find in page
    fun openFindInPage() {
        _findInPageState.update { it.copy(isVisible = true) }
    }

    fun updateFindQuery(query: String) {
        _findInPageState.update { it.copy(query = query) }
        getCurrentTab()?.session?.findAllAsync(query)
    }

    fun findNextMatch(forward: Boolean) {
        getCurrentTab()?.session?.findNext(forward)
    }

    fun closeFindInPage() {
        getCurrentTab()?.session?.clearMatches()
        _findInPageState.value = FindInPageUiState()
    }

    // Local-only URL autocomplete (never queries remote suggestion APIs)
    fun updateAutocompleteSuggestions(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _suggestions.value = emptyList()
            return
        }
        viewModelScope.launch {
            val allBookmarks = withContext(Dispatchers.IO) { bookmarkRepo.getAllOnce() }
            val matchedBookmarks = allBookmarks
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.url.contains(trimmed, ignoreCase = true)
                }
                .take(4)
                .map { AutocompleteSuggestion(it.title, it.url, SuggestionSource.BOOKMARK) }

            val matchedHistory = withContext(Dispatchers.IO) {
                historyRepo.findSuggestions(trimmed, limit = 5)
            }
                .distinctBy { it.url }
                .filter { h -> matchedBookmarks.none { it.url == h.url } }
                .map { AutocompleteSuggestion(it.title, it.url, SuggestionSource.HISTORY) }

            _suggestions.value = (matchedBookmarks + matchedHistory).take(6)
        }
    }

    fun clearSuggestions() {
        _suggestions.value = emptyList()
    }

    // Prompts & error dismissal
    fun dismissPrompt() {
        _activePrompt.value = null
    }

    fun confirmExternalAppOpen(url: String) {
        _activePrompt.value = null
        ShareAndExternalNavigator.openExternalUrl(appContext, url)
            .onFailure { emitToast(it.message ?: "No installed app can handle this link") }
    }

    fun completeFileChooser(uris: List<Uri>) {
        val pending = _pendingFileChooser.value
        _pendingFileChooser.value = null
        pending?.onFilesSelected?.invoke(uris)
    }

    fun dismissTabErrorGoBack(tabId: String) {
        clearTabError(tabId)
        val tab = (_normalTabs.value + _incognitoTabs.value).firstOrNull { it.id == tabId } ?: return
        if (tab.canGoBack) {
            tab.session?.goBack()
        } else {
            goHome()
        }
    }

    fun recoverCrashedTab(tabId: String) {
        clearTabError(tabId)
        val tab = (_normalTabs.value + _incognitoTabs.value).firstOrNull { it.id == tabId } ?: return
        sessionJobs.remove(tabId)?.cancel()
        updateTab(tabId, tab.isIncognito) { it.copy(session = null, isSuspended = true) }
        val url = tab.url
        if (url.isNotBlank()) {
            activateAndLoadTab(tabId, tab.isIncognito, url)
        }
    }

    // Clear browsing data
    fun clearBrowsingData(
        clearHistory: Boolean,
        clearCache: Boolean,
        clearCookies: Boolean,
        clearSiteStorage: Boolean,
        clearClosedTabs: Boolean,
    ) {
        viewModelScope.launch {
            if (clearHistory) {
                lastRecordedHistoryUrl = ""
                lastRecordedHistoryVisitedAtMs = 0L
                historyRepo.clearAll()
            }
            if (clearClosedTabs) tabPersistenceRepo.clearAll()
            if (clearCache) faviconCache.clearAllNormalIcons()
            activeEngine.clearBrowsingData(
                clearCache = clearCache,
                clearCookies = clearCookies,
                clearStorage = clearSiteStorage,
            )
            emitToast("Selected browsing data cleared")
        }
    }

    fun revokeSitePermission(origin: String, type: SitePermissionType) {
        sitePermissionManager.revokePermission(origin, type)
    }

    fun clearAllSitePermissions() {
        sitePermissionManager.clearAllSavedPermissions()
        emitToast("All site permissions reset")
    }

    // Settings updates (auto-synced to Google Cloud when signed in & enabled)
    fun setSearchEngine(engine: SearchEngine) = updateSimplePref { preferencesRepo.setSearchEngine(engine) }
    fun setThemeMode(mode: AppThemeMode) = updateSimplePref { preferencesRepo.setThemeMode(mode) }
    fun setHomepageUrl(url: String) = updateSimplePref { preferencesRepo.setHomepageUrl(url) }
    fun setStartupBehavior(behavior: StartupBehavior) = updateSimplePref { preferencesRepo.setStartupBehavior(behavior) }
    fun setAddressBarPosition(position: AddressBarPosition) = updateSimplePref { preferencesRepo.setAddressBarPosition(position) }
    fun setShowHomeButton(show: Boolean) = updateSimplePref { preferencesRepo.setShowHomeButton(show) }
    fun setShowBookmarkButton(show: Boolean) = updateSimplePref { preferencesRepo.setShowBookmarkButton(show) }
    fun setDefaultDownloadFolder(folder: String) = updateSimplePref { preferencesRepo.setDefaultDownloadFolder(folder) }
    fun setPreferredLanguage(lang: String) = updateSimplePref { preferencesRepo.setPreferredLanguage(lang) }
    fun setClearIncognitoOnExit(enabled: Boolean) = updateSimplePref { preferencesRepo.setClearIncognitoOnExit(enabled) }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setAutoCheckUpdates(enabled) }
    }

    fun setGithubUpdateRepo(rawInput: String) {
        val normalized = GitHubUpdateParser.normalizeRepoSlug(rawInput)
        if (normalized == null) {
            emitToast("Enter a valid GitHub repo (e.g. username/repo or GitHub URL)")
            return
        }
        viewModelScope.launch {
            preferencesRepo.setGithubUpdateRepo(normalized)
            preferencesRepo.setDismissedUpdateTag("")
            emitToast("Update source set to $normalized")
        }
    }

    fun checkForAppUpdates(manual: Boolean = true) = githubUpdateController.checkForUpdates(manual = manual)
    fun downloadAppUpdate() = githubUpdateController.downloadUpdate()
    fun openDownloadedAppUpdate() = githubUpdateController.openDownloadedUpdate()
    fun openAppUpdateReleasePage() = githubUpdateController.openReleasePage()
    fun dismissAppUpdatePrompt(skipThisVersion: Boolean) = githubUpdateController.dismissPrompt(skipThisVersion)
    fun reopenAppUpdatePromptOrCheck() = githubUpdateController.reopenPromptOrCheck()

    fun setJavaScriptEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setJavaScriptEnabled(enabled) }
    fun setCookiesEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setCookiesEnabled(enabled) }
    fun setThirdPartyCookiesEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setThirdPartyCookiesEnabled(enabled) }
    fun setSafeBrowsingEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setSafeBrowsingEnabled(enabled) }
    fun setAdBlockerEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setAdBlockerEnabled(enabled) }
    fun setAutofillEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setAutofillEnabled(enabled) }
    fun setDoNotTrackEnabled(enabled: Boolean) = updateEnginePref { preferencesRepo.setDoNotTrackEnabled(enabled) }
    fun setDesktopSiteDefault(enabled: Boolean) = updateEnginePref { preferencesRepo.setDesktopSiteDefault(enabled) }

    // Auto BDIX & Fast Mode actions
    fun setNetworkMode(mode: NetworkMode) {
        bdixController.setNetworkMode(mode)
        applyFastModeToLiveTabs(mode == NetworkMode.FAST_MODE)
        syncCurrentPreferencesAsync()
    }

    fun toggleFastMode(enabled: Boolean) {
        bdixController.toggleFastMode(enabled)
        applyFastModeToLiveTabs(enabled)
        syncCurrentPreferencesAsync()
        emitToast(if (enabled) "Auto BDIX Fast Mode enabled" else "Fast Mode disabled")
    }

    fun runNetworkDiagnostics() {
        bdixController.runDiagnosticsNow()
    }

    fun updateIspInfo(ispName: String, hint: IspCompatibilityHint) {
        bdixController.updateIspInfo(ispName, hint)
        emitToast("ISP info updated")
    }

    fun addBdixDestination(name: String, url: String) {
        bdixController.addTrustedDestination(name, url)
            .onSuccess { emitToast("Trusted HTTPS destination added") }
            .onFailure { emitToast(it.message ?: "Unable to add destination") }
    }

    fun toggleBdixDestination(id: String, enabled: Boolean) {
        bdixController.toggleDestinationEnabled(id, enabled)
    }

    fun removeBdixDestination(id: String) {
        bdixController.removeCustomDestination(id)
    }

    private fun applyFastModeToLiveTabs(effectiveFastMode: Boolean) {
        val currentPrefs = preferences.value
        _normalTabs.value.forEach { tab ->
            tab.session?.applyConfiguration(
                currentPrefs.toEngineConfiguration(false, tab.isDesktopMode, effectiveFastMode),
            )
        }
        _incognitoTabs.value.forEach { tab ->
            tab.session?.applyConfiguration(
                currentPrefs.toEngineConfiguration(true, tab.isDesktopMode, false),
            )
        }
    }

    private fun updateSimplePref(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            val updated = preferencesRepo.preferencesFlow.first()
            cloudAutoSync.syncPreferences(updated)
        }
    }

    private fun syncCurrentPreferencesAsync() {
        viewModelScope.launch {
            val updated = preferencesRepo.preferencesFlow.first()
            cloudAutoSync.syncPreferences(updated)
        }
    }

    fun reapplyPreferencesToLiveTabs() {
        viewModelScope.launch {
            val updatedPrefs = preferencesRepo.preferencesFlow.first()
            val fastActive = bdixController.isFastModeOptimizationActive(updatedPrefs)
            _normalTabs.value.forEach { tab ->
                tab.session?.applyConfiguration(
                    updatedPrefs.toEngineConfiguration(false, tab.isDesktopMode, fastActive),
                )
            }
            _incognitoTabs.value.forEach { tab ->
                tab.session?.applyConfiguration(
                    updatedPrefs.toEngineConfiguration(true, tab.isDesktopMode, false),
                )
            }
        }
    }

    fun restoreCloudTabsFromSync(cloudTabs: List<CloudTab>): Int {
        val existingUrls = _normalTabs.value.map { it.url.trim().lowercase() }.toHashSet()
        val toAdd = cloudTabs
            .sortedBy { it.sortOrder }
            .filter { tab ->
                tab.url.isNotBlank() &&
                    (tab.url.startsWith("http://", true) || tab.url.startsWith("https://", true)) &&
                    existingUrls.add(tab.url.trim().lowercase())
            }
        if (toAdd.isEmpty()) return 0
        val newRecords = toAdd.map { ct ->
            TabRecord(
                title = ct.title.ifBlank { ct.host.ifBlank { "Restored Tab" } },
                url = ct.url,
                isIncognito = false,
                isDesktopMode = ct.desktopMode,
                securityStatus = if (UrlValidatorAndResolver.isHttpsUrl(ct.url)) {
                    SecurityStatus.SECURE_HTTPS
                } else {
                    SecurityStatus.INSECURE_HTTP
                },
                isSuspended = true,
            )
        }
        _normalTabs.update { it + newRecords }
        persistNormalTabsAsync()
        return newRecords.size
    }

    private fun updateEnginePref(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            val updatedPrefs = preferencesRepo.preferencesFlow.first()
            val fastActive = bdixController.isFastModeOptimizationActive(updatedPrefs)
            _normalTabs.value.forEach { tab ->
                tab.session?.applyConfiguration(
                    updatedPrefs.toEngineConfiguration(false, tab.isDesktopMode, fastActive),
                )
            }
            _incognitoTabs.value.forEach { tab ->
                tab.session?.applyConfiguration(
                    updatedPrefs.toEngineConfiguration(true, tab.isDesktopMode, false),
                )
            }
            cloudAutoSync.syncPreferences(updatedPrefs)
        }
    }

    // Hybrid Engine Migration Flow
    fun requestEngineMigrationPreview(destinationEngine: EngineType) {
        _migrationPreview.value = migrationService.buildMigrationPreview(
            currentEngine = activeEngine,
            destinationEngineType = destinationEngine,
            normalTabs = _normalTabs.value,
            incognitoTabs = _incognitoTabs.value,
        )
    }

    fun dismissMigrationPreview() {
        _migrationPreview.value = null
    }

    fun confirmEngineMigration(destinationEngine: EngineType) {
        _migrationPreview.value = null
        val prefs = preferences.value
        val result = migrationService.executeMigration(
            userConfirmed = true,
            currentEngine = activeEngine,
            destinationEngineType = destinationEngine,
            normalTabs = _normalTabs.value,
            onClearIncognito = {
                _incognitoTabs.value.forEach { tab ->
                    sessionJobs.remove(tab.id)?.cancel()
                    tab.session?.destroy()
                }
                _incognitoTabs.value = emptyList()
                _activeIncognitoTabId.value = ""
                _isIncognitoMode.value = false
                cleanupIncognitoSessionData()
            },
            configurationProvider = { isDesktop ->
                prefs.toEngineConfiguration(isIncognito = false, desktopOverride = isDesktop)
            },
        )
        result.onSuccess { outcome ->
            activeEngine = outcome.activeEngine
            _activeEngineInfo.value = activeEngine.displayName to activeEngine.engineVersion
            val rebuilt = outcome.migratedNormalSnapshots.map { snap ->
                TabRecord(
                    id = snap.sessionId,
                    title = snap.title.ifBlank { "Tab" },
                    url = snap.url,
                    isIncognito = false,
                    isDesktopMode = snap.isDesktopMode,
                    snapshot = snap,
                    isSuspended = true,
                )
            }
            _normalTabs.value = rebuilt
            rebuilt.firstOrNull()?.let { first ->
                _activeNormalTabId.value = first.id
                if (first.url.isNotBlank()) {
                    activateAndLoadTab(first.id, isIncognito = false, urlToLoad = first.url)
                }
            }
            emitToast(outcome.summaryMessage)
        }.onFailure { err ->
            emitToast(err.message ?: "Engine migration cancelled")
        }
    }

    fun onAppPaused() {
        pauseAllLiveSessions()
        persistNormalTabsAsync()
    }

    fun onAppResumed() {
        getCurrentTab()?.session?.resume()
        refreshAutofillStatus()
    }

    fun onTrimMemory() {
        // Memory-aware cleanup for low-RAM conditions
        val activeNormal = _activeNormalTabId.value
        _normalTabs.update { tabManager.enforceMemoryBudget(it, activeNormal) }
        val activeIncognito = _activeIncognitoTabId.value
        _incognitoTabs.update { tabManager.enforceMemoryBudget(it, activeIncognito) }
    }

    override fun onCleared() {
        super.onCleared()
        bdixController.stop()
        val snapshotsToSave = buildNormalTabSnapshots()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { tabPersistenceRepo.saveOpenNormalTabs(snapshotsToSave) }
        }
        sessionJobs.values.forEach { it.cancel() }
        sessionJobs.clear()
        (_normalTabs.value + _incognitoTabs.value).forEach { it.session?.destroy() }
        if (preferences.value.clearIncognitoOnExit && _incognitoTabs.value.isNotEmpty()) {
            cleanupIncognitoSessionData()
        }
        activeEngine.shutdown()
    }

    private fun addTab(tab: TabRecord) {
        if (tab.isIncognito) {
            _incognitoTabs.update { it + tab }
            _activeIncognitoTabId.value = tab.id
            _isIncognitoMode.value = true
        } else {
            _normalTabs.update { it + tab }
            _activeNormalTabId.value = tab.id
            _isIncognitoMode.value = false
        }
    }

    private fun ensureSessionActivated(tab: TabRecord): BrowserEngineSession {
        val prefs = preferences.value
        val fastActive = bdixController.isFastModeOptimizationActive(prefs)
        val config = prefs.toEngineConfiguration(tab.isIncognito, tab.isDesktopMode, fastActive)
        val activated = tabManager.ensureSessionForTab(tab, activeEngine, config)
        updateTab(tab.id, tab.isIncognito) { activated }
        observeSessionEvents(activated)
        enforceTabMemoryBudget(tab.id, tab.isIncognito)
        return activated.session!!
    }

    private fun activateAndLoadTab(tabId: String, isIncognito: Boolean, urlToLoad: String) {
        val list = if (isIncognito) _incognitoTabs.value else _normalTabs.value
        val tab = list.firstOrNull { it.id == tabId } ?: return
        val session = ensureSessionActivated(tab)
        updateTab(tabId, isIncognito) {
            it.copy(
                url = urlToLoad,
                isLoading = true,
                progress = 10,
                securityStatus = if (UrlValidatorAndResolver.isHttpsUrl(urlToLoad)) {
                    SecurityStatus.SECURE_HTTPS
                } else {
                    SecurityStatus.INSECURE_HTTP
                },
            )
        }
        session.loadUrl(urlToLoad)
    }

    private fun enforceTabMemoryBudget(activeTabId: String, isIncognito: Boolean) {
        if (isIncognito) {
            _incognitoTabs.update { tabManager.enforceMemoryBudget(it, activeTabId) }
        } else {
            _normalTabs.update { tabManager.enforceMemoryBudget(it, activeTabId) }
        }
    }

    private fun observeSessionEvents(tab: TabRecord) {
        val session = tab.session ?: return
        if (sessionJobs.containsKey(tab.id)) return

        sessionJobs[tab.id] = viewModelScope.launch {
            session.events.collect { event ->
                handleEngineEvent(tab.id, tab.isIncognito, event)
            }
        }
    }

    private suspend fun handleEngineEvent(tabId: String, isIncognito: Boolean, event: EngineEvents) {
        when (event) {
            is EngineEvents.PageStarted -> {
                clearTabError(tabId)
                updateTab(tabId, isIncognito) {
                    it.copy(
                        url = event.url,
                        isLoading = true,
                        progress = 12,
                        blockedTrackersCount = 0,
                    )
                }
            }
            is EngineEvents.PageProgressChanged -> {
                updateTab(tabId, isIncognito) {
                    it.copy(
                        progress = event.progress,
                        isLoading = event.progress < 100,
                    )
                }
            }
            is EngineEvents.PageCompleted -> {
                var resolvedTitle = event.title.orEmpty()
                updateTab(tabId, isIncognito) {
                    resolvedTitle = event.title?.takeIf { t -> t.isNotBlank() } ?: it.title
                    it.copy(
                        url = event.url.ifBlank { it.url },
                        title = resolvedTitle,
                        isLoading = false,
                        progress = 100,
                    )
                }
                if (!isIncognito) {
                    persistNormalTabsAsync()
                    if (event.url.isNotBlank() && event.url != lastRecordedHistoryUrl) {
                        val visitTimestamp = System.currentTimeMillis()
                        val recordedId = historyRepo.recordVisit(
                            url = event.url,
                            title = resolvedTitle,
                            isIncognito = false,
                            visitedAt = visitTimestamp,
                        )
                        if (recordedId != null) {
                            lastRecordedHistoryUrl = event.url
                            lastRecordedHistoryVisitedAtMs = visitTimestamp
                            syncVisitToGoogleServerAsync(
                                url = event.url,
                                title = resolvedTitle,
                                visitedAtMs = visitTimestamp,
                            )
                        }
                    }
                }
            }
            is EngineEvents.NavigationChanged -> {
                updateTab(tabId, isIncognito) {
                    it.copy(
                        url = event.url.ifBlank { it.url },
                        canGoBack = event.canGoBack,
                        canGoForward = event.canGoForward,
                    )
                }
            }
            is EngineEvents.TitleReceived -> {
                var currentTabUrl = ""
                updateTab(tabId, isIncognito) {
                    currentTabUrl = it.url
                    it.copy(title = event.title)
                }
                if (!isIncognito && currentTabUrl.isNotBlank() && currentTabUrl == lastRecordedHistoryUrl) {
                    historyRepo.updateLatestTitle(currentTabUrl, event.title, isIncognito = false)
                    val recordedAt = lastRecordedHistoryVisitedAtMs
                    if (recordedAt > 0L) {
                        syncVisitToGoogleServerAsync(
                            url = currentTabUrl,
                            title = event.title,
                            visitedAtMs = recordedAt,
                        )
                    }
                }
            }
            is EngineEvents.FaviconReceived -> {
                val host = UrlValidatorAndResolver.extractHost(event.url)
                if (host.isNotBlank()) {
                    faviconCache.putIcon(host, event.icon, isIncognito)
                }
            }
            is EngineEvents.SecurityStateChanged -> {
                updateTab(tabId, isIncognito) { it.copy(securityStatus = event.status) }
            }
            is EngineEvents.TrackerBlocked -> {
                updateTab(tabId, isIncognito) {
                    it.copy(blockedTrackersCount = it.blockedTrackersCount + 1)
                }
                _adBlockStats.value = adBlockEngine.getStats()
            }
            is EngineEvents.DownloadRequested -> {
                _notificationPermissionRequests.tryEmit(Unit)
                when (
                    val res = downloadManager.enqueueDownload(
                        url = event.url,
                        userAgent = event.userAgent,
                        contentDisposition = event.contentDisposition,
                        mimeType = event.mimeType,
                        contentLength = event.contentLength,
                        subFolder = preferences.value.defaultDownloadFolder,
                    )
                ) {
                    is DownloadStartResult.Started -> emitToast("Downloading ${res.fileName}")
                    is DownloadStartResult.Failed -> emitToast(res.reason)
                }
            }
            is EngineEvents.PermissionRequested -> {
                val origin = sitePermissionManager.normalizeOrigin(event.origin)
                val allSavedTrue = event.requestedTypes.all { type ->
                    sitePermissionManager.getSavedDecision(origin, type, isIncognito) == true
                }
                val anySavedFalse = event.requestedTypes.any { type ->
                    sitePermissionManager.getSavedDecision(origin, type, isIncognito) == false
                }
                when {
                    allSavedTrue -> event.onDecision(true)
                    anySavedFalse -> event.onDecision(false)
                    else -> {
                        _activePrompt.value = BrowserPromptDialog.SitePermissionPrompt(
                            origin = origin,
                            types = event.requestedTypes,
                            onDecision = { granted ->
                                event.requestedTypes.forEach { type ->
                                    sitePermissionManager.recordDecision(origin, type, granted, isIncognito)
                                }
                                event.onDecision(granted)
                                _activePrompt.value = null
                            },
                        )
                    }
                }
            }
            is EngineEvents.GeolocationRequested -> {
                val origin = sitePermissionManager.normalizeOrigin(event.origin)
                val saved = sitePermissionManager.getSavedDecision(origin, SitePermissionType.LOCATION, isIncognito)
                if (saved != null) {
                    event.onDecision(saved, !isIncognito)
                } else {
                    _activePrompt.value = BrowserPromptDialog.GeolocationPrompt(
                        origin = origin,
                        onDecision = { granted, retain ->
                            if (retain) {
                                sitePermissionManager.recordDecision(origin, SitePermissionType.LOCATION, granted, isIncognito)
                            }
                            event.onDecision(granted, retain && !isIncognito)
                            _activePrompt.value = null
                        },
                    )
                }
            }
            is EngineEvents.SslErrorOccurred -> {
                setTabError(tabId, PageErrorOverlay.SslError(event.summary))
            }
            is EngineEvents.SafeBrowsingBlocked -> {
                setTabError(tabId, PageErrorOverlay.SafeBrowsingWarning(event.url, event.threatTypeLabel))
            }
            is EngineEvents.RendererCrashed -> {
                sessionJobs.remove(tabId)?.cancel()
                updateTab(tabId, isIncognito) { it.copy(session = null, isLoading = false) }
                setTabError(tabId, PageErrorOverlay.RendererCrashed(event.url))
            }
            is EngineEvents.NetworkError -> {
                updateTab(tabId, isIncognito) { it.copy(isLoading = false, progress = 0) }
                setTabError(
                    tabId,
                    PageErrorOverlay.NetworkError(
                        url = event.failingUrl,
                        category = event.category,
                        errorCode = event.errorCode,
                        description = event.description,
                    ),
                )
            }
            is EngineEvents.UnsupportedSchemeBlocked -> {
                setTabError(tabId, PageErrorOverlay.UnsupportedScheme(event.url, event.scheme))
            }
            is EngineEvents.ExternalAppRequested -> {
                _activePrompt.value = BrowserPromptDialog.ExternalAppPrompt(
                    url = event.url,
                    scheme = event.scheme,
                )
            }
            is EngineEvents.FullscreenMediaRequested -> {
                _isVideoFullscreen.value = true
            }
            is EngineEvents.FullscreenMediaExited -> {
                _isVideoFullscreen.value = false
            }
            is EngineEvents.OpenNewTabRequested -> {
                openUrlInNewTab(event.url, isIncognito = event.isIncognito)
            }
            is EngineEvents.JsDialogRequested -> {
                _activePrompt.value = BrowserPromptDialog.JsDialogPrompt(
                    type = event.type,
                    originUrl = event.originUrl,
                    message = event.message,
                    defaultValue = event.defaultPromptValue,
                    onConfirm = { text ->
                        event.onConfirm(text)
                        _activePrompt.value = null
                    },
                    onCancel = {
                        event.onCancel()
                        _activePrompt.value = null
                    },
                )
            }
            is EngineEvents.FileUploadRequested -> {
                _pendingFileChooser.value = PendingFileChooserRequest(
                    acceptTypes = event.acceptTypes,
                    allowMultiple = event.allowMultiple,
                    onFilesSelected = event.onFilesSelected,
                )
            }
            is EngineEvents.FindInPageResult -> {
                _findInPageState.update {
                    it.copy(
                        activeMatchIndex = if (event.numberOfMatches > 0) event.activeMatchOrdinal + 1 else 0,
                        totalMatches = event.numberOfMatches,
                    )
                }
            }
        }
    }

    private fun updateTab(tabId: String, isIncognito: Boolean, transform: (TabRecord) -> TabRecord) {
        val flow = if (isIncognito) _incognitoTabs else _normalTabs
        flow.update { list ->
            list.map { if (it.id == tabId) transform(it) else it }
        }
    }

    private fun setTabError(tabId: String, overlay: PageErrorOverlay) {
        _tabErrorOverlays.update { it + (tabId to overlay) }
    }

    private fun clearTabError(tabId: String) {
        _tabErrorOverlays.update { it - tabId }
    }

    private fun pauseAllLiveSessions(exceptTabId: String? = null) {
        (_normalTabs.value + _incognitoTabs.value).forEach { tab ->
            if (tab.id != exceptTabId) {
                tab.session?.pause()
            }
        }
    }

    private fun buildNormalTabSnapshots(): List<SavedTabEntity> {
        val activeId = _activeNormalTabId.value
        val now = System.currentTimeMillis()
        return _normalTabs.value
            .filter { !it.isIncognito }
            .mapIndexed { index, tab ->
                SavedTabEntity(
                    id = tab.id,
                    url = tab.url,
                    title = tab.title,
                    isDesktopMode = tab.isDesktopMode,
                    isActive = tab.id == activeId,
                    sortOrder = index,
                    updatedAt = now,
                )
            }
    }

    private fun persistNormalTabsAsync() {
        val snapshots = buildNormalTabSnapshots()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { tabPersistenceRepo.saveOpenNormalTabs(snapshots) }
        }
        cloudAutoSync.syncNormalTabs(_normalTabs.value)
    }

    private fun cleanupIncognitoSessionData() {
        sitePermissionManager.clearIncognitoPermissions()
        faviconCache.clearIncognitoIcons()
        activeEngine.clearIncognitoData()
    }

    private fun syncVisitToGoogleServerAsync(url: String, title: String, visitedAtMs: Long) {
        cloudAutoSync.syncHistoryVisit(url = url, title = title, visitedAtMs = visitedAtMs)
    }

    private fun emitToast(message: String) {
        _snackbarMessages.tryEmit(message)
    }
}
