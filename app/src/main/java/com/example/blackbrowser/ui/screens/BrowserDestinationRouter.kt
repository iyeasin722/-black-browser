package com.example.blackbrowser.ui.screens

import androidx.compose.runtime.Composable
import com.example.blackbrowser.core.MigrationPreview
import com.example.blackbrowser.data.local.entity.BookmarkEntity
import com.example.blackbrowser.data.local.entity.BookmarkFolderEntity
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import com.example.blackbrowser.data.local.entity.HistoryEntity
import com.example.blackbrowser.data.local.entity.QuickShortcutEntity
import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.example.blackbrowser.network.BlackNetworkUiState
import com.example.blackbrowser.security.SitePermissionEntry
import com.example.blackbrowser.security.SystemAutofillStatus
import com.example.blackbrowser.security.adblock.AdBlockStats
import com.example.blackbrowser.ui.components.AppUpdateDialog
import com.example.blackbrowser.ui.components.BrowserPromptDialogs
import com.example.blackbrowser.ui.viewmodel.BrowserDestination
import com.example.blackbrowser.ui.viewmodel.BrowserViewModel
import com.example.blackbrowser.update.AppUpdateUiState

@Composable
internal fun BrowserSubDestinationHost(
    destination: BrowserDestination,
    viewModel: BrowserViewModel,
    preferences: BrowserPreferences,
    bookmarks: List<BookmarkEntity>,
    bookmarkFolders: List<BookmarkFolderEntity>,
    history: List<HistoryEntity>,
    downloads: List<DownloadMetadataEntity>,
    quickShortcuts: List<QuickShortcutEntity>,
    savedSitePermissions: List<SitePermissionEntry>,
    adBlockStats: AdBlockStats,
    autofillStatus: SystemAutofillStatus,
    migrationPreview: MigrationPreview?,
    activeEngineInfo: Pair<String, String>,
    networkUiState: BlackNetworkUiState,
    appUpdateState: AppUpdateUiState,
) {
    when (destination) {
        BrowserDestination.BOOKMARKS -> {
            BookmarksScreen(
                bookmarks = bookmarks,
                folders = bookmarkFolders,
                onOpenUrl = { url -> viewModel.openUrlInCurrentTab(url) },
                onAddBookmark = viewModel::addBookmarkManual,
                onUpdateBookmark = viewModel::updateBookmark,
                onDeleteBookmark = viewModel::deleteBookmark,
                onCreateFolder = viewModel::createBookmarkFolder,
                onNavigateBack = { viewModel.navigateDestination(BrowserDestination.BROWSER) },
            )
        }
        BrowserDestination.HISTORY -> {
            HistoryScreen(
                history = history,
                onOpenUrl = { url -> viewModel.openUrlInCurrentTab(url) },
                onDeleteEntry = viewModel::deleteHistoryEntry,
                onClearAll = viewModel::clearAllHistory,
                onNavigateBack = { viewModel.navigateDestination(BrowserDestination.BROWSER) },
                onOpenCloudSync = { viewModel.navigateDestination(BrowserDestination.CLOUD_SYNC) },
            )
        }
        BrowserDestination.DOWNLOADS -> {
            DownloadsScreen(
                downloads = downloads,
                onOpenDownload = viewModel::openDownload,
                onCancelDownload = viewModel::cancelDownload,
                onDeleteDownload = viewModel::deleteDownload,
                onNavigateBack = { viewModel.navigateDestination(BrowserDestination.BROWSER) },
            )
        }
        BrowserDestination.NETWORK -> {
            BlackNetworkScreen(
                uiState = networkUiState,
                onSetNetworkMode = viewModel::setNetworkMode,
                onToggleFastMode = viewModel::toggleFastMode,
                onRunDiagnostics = viewModel::runNetworkDiagnostics,
                onUpdateIspInfo = viewModel::updateIspInfo,
                onAddDestination = viewModel::addBdixDestination,
                onToggleDestinationEnabled = viewModel::toggleBdixDestination,
                onRemoveCustomDestination = viewModel::removeBdixDestination,
                onOpenUrlInBrowser = { url -> viewModel.openUrlInCurrentTab(url) },
                onNavigateBack = { viewModel.navigateDestination(BrowserDestination.BROWSER) },
            )
        }
        BrowserDestination.CLOUD_SYNC -> {
            CloudSyncScreen(
                localBookmarkRepo = viewModel.bookmarkRepo,
                localShortcutRepo = viewModel.shortcutRepo,
                localHistoryRepo = viewModel.historyRepo,
                localPreferencesRepo = viewModel.preferencesRepo,
                localBookmarksCount = bookmarks.size,
                localShortcutsCount = quickShortcuts.size,
                localHistoryCount = history.size,
                localNormalTabsCount = viewModel.normalTabs.value.size,
                normalTabsProvider = { viewModel.normalTabs.value },
                onRestoreCloudTabs = viewModel::restoreCloudTabsFromSync,
                onPreferencesRestored = viewModel::reapplyPreferencesToLiveTabs,
                onOpenUrl = { url -> viewModel.openUrlInCurrentTab(url) },
                onNavigateBack = { viewModel.navigateDestination(BrowserDestination.BROWSER) },
            )
        }
        BrowserDestination.SETTINGS -> {
            SettingsScreen(
                preferences = preferences,
                activeEngineName = activeEngineInfo.first,
                activeEngineVersion = activeEngineInfo.second,
                adBlockStats = adBlockStats,
                autofillStatus = autofillStatus,
                networkUiState = networkUiState,
                appUpdateState = appUpdateState,
                savedSitePermissions = savedSitePermissions,
                onSearchEngineChange = viewModel::setSearchEngine,
                onHomepageChange = viewModel::setHomepageUrl,
                onStartupBehaviorChange = viewModel::setStartupBehavior,
                onDownloadFolderChange = viewModel::setDefaultDownloadFolder,
                onLanguageChange = viewModel::setPreferredLanguage,
                onThemeModeChange = viewModel::setThemeMode,
                onAddressBarPositionChange = viewModel::setAddressBarPosition,
                onShowHomeButtonChange = viewModel::setShowHomeButton,
                onShowBookmarkButtonChange = viewModel::setShowBookmarkButton,
                onClearIncognitoOnExitChange = viewModel::setClearIncognitoOnExit,
                onCookiesEnabledChange = viewModel::setCookiesEnabled,
                onThirdPartyCookiesChange = viewModel::setThirdPartyCookiesEnabled,
                onSafeBrowsingChange = viewModel::setSafeBrowsingEnabled,
                onAdBlockerChange = viewModel::setAdBlockerEnabled,
                onAutofillChange = viewModel::setAutofillEnabled,
                onOpenSystemAutofillSettings = viewModel::openAutofillSystemSettings,
                onDoNotTrackChange = viewModel::setDoNotTrackEnabled,
                onToggleFastMode = viewModel::toggleFastMode,
                onOpenNetworkDashboard = { viewModel.navigateDestination(BrowserDestination.NETWORK) },
                onOpenCloudSync = { viewModel.navigateDestination(BrowserDestination.CLOUD_SYNC) },
                onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                onGithubRepoChange = viewModel::setGithubUpdateRepo,
                onCheckForUpdatesClick = viewModel::reopenAppUpdatePromptOrCheck,
                onClearBrowsingData = viewModel::clearBrowsingData,
                onRevokeSitePermission = viewModel::revokeSitePermission,
                onClearAllSitePermissions = viewModel::clearAllSitePermissions,
                onJavaScriptChange = viewModel::setJavaScriptEnabled,
                onDesktopDefaultChange = viewModel::setDesktopSiteDefault,
                onTextZoomChange = viewModel::setActiveTabTextZoom,
                onRequestEngineMigrationPreview = viewModel::requestEngineMigrationPreview,
                onNavigateBack = { viewModel.navigateDestination(BrowserDestination.BROWSER) },
            )
            BrowserPromptDialogs(
                prompt = null,
                migrationPreview = migrationPreview,
                onRequestAndroidPermissionsAndGrant = { _, _ -> },
                onConfirmExternalApp = {},
                onDismissPrompt = {},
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
        BrowserDestination.BROWSER -> Unit
    }
}
