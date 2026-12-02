package com.example.blackbrowser.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.blackbrowser.data.preferences.AddressBarPosition
import com.example.blackbrowser.data.preferences.AppThemeMode
import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.data.preferences.StartupBehavior
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.engine.api.SitePermissionType
import com.example.blackbrowser.network.BlackNetworkUiState
import com.example.blackbrowser.security.SitePermissionEntry
import com.example.blackbrowser.security.SystemAutofillStatus
import com.example.blackbrowser.security.adblock.AdBlockStats
import com.example.blackbrowser.update.AppUpdateUiState
import com.example.blackbrowser.update.GitHubUpdateDefaults
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: BrowserPreferences,
    activeEngineName: String,
    activeEngineVersion: String,
    adBlockStats: AdBlockStats,
    autofillStatus: SystemAutofillStatus,
    networkUiState: BlackNetworkUiState,
    appUpdateState: AppUpdateUiState,
    savedSitePermissions: List<SitePermissionEntry>,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onHomepageChange: (String) -> Unit,
    onStartupBehaviorChange: (StartupBehavior) -> Unit,
    onDownloadFolderChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAddressBarPositionChange: (AddressBarPosition) -> Unit,
    onShowHomeButtonChange: (Boolean) -> Unit,
    onShowBookmarkButtonChange: (Boolean) -> Unit,
    onClearIncognitoOnExitChange: (Boolean) -> Unit,
    onCookiesEnabledChange: (Boolean) -> Unit,
    onThirdPartyCookiesChange: (Boolean) -> Unit,
    onSafeBrowsingChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onAutofillChange: (Boolean) -> Unit,
    onOpenSystemAutofillSettings: () -> Unit,
    onDoNotTrackChange: (Boolean) -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onOpenNetworkDashboard: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    onGithubRepoChange: (String) -> Unit,
    onCheckForUpdatesClick: () -> Unit,
    onClearBrowsingData: (history: Boolean, cache: Boolean, cookies: Boolean, storage: Boolean, closedTabs: Boolean) -> Unit,
    onRevokeSitePermission: (origin: String, type: SitePermissionType) -> Unit,
    onClearAllSitePermissions: () -> Unit,
    onJavaScriptChange: (Boolean) -> Unit,
    onDesktopDefaultChange: (Boolean) -> Unit,
    onTextZoomChange: (Int) -> Unit,
    onRequestEngineMigrationPreview: (EngineType) -> Unit,
    onNavigateBack: () -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    var showSearchEngineDialog by remember { mutableStateOf(false) }
    var showHomepageDialog by remember { mutableStateOf(false) }
    var showStartupDialog by remember { mutableStateOf(false) }
    var showDownloadFolderDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAddressBarDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showSitePermissionsDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showGithubRepoDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    SettingsSectionCard(title = "Cloud Sync & Account") {
                        SettingsClickableRow(
                            title = "Google Cloud Sync",
                            subtitle = "Auto-sync & restore bookmarks, shortcuts, history, tabs, and settings",
                            icon = Icons.Default.CloudSync,
                            onClick = onOpenCloudSync,
                            testTag = "settings_cloud_sync_row",
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "General") {
                        SettingsClickableRow(
                            title = "Default Search Engine",
                            subtitle = preferences.searchEngine.label,
                            onClick = { showSearchEngineDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Homepage",
                            subtitle = preferences.homepageUrl,
                            onClick = { showHomepageDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Startup Behavior",
                            subtitle = preferences.startupBehavior.label,
                            onClick = { showStartupDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Default Download Subfolder",
                            subtitle = "Downloads/${preferences.defaultDownloadFolder}",
                            onClick = { showDownloadFolderDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Language Preference",
                            subtitle = preferences.preferredLanguage,
                            onClick = { showLanguageDialog = true },
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "Appearance") {
                        SettingsClickableRow(
                            title = "Theme",
                            subtitle = preferences.themeMode.label,
                            onClick = { showThemeDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Address Bar Layout",
                            subtitle = preferences.addressBarPosition.label,
                            onClick = { showAddressBarDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Show Home Button in Toolbar",
                            subtitle = "Quick access to Black Browser homepage",
                            checked = preferences.showHomeButton,
                            onCheckedChange = onShowHomeButtonChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Show Bookmark Button in Toolbar",
                            subtitle = "One-tap page bookmarking from bottom bar",
                            checked = preferences.showBookmarkButton,
                            onCheckedChange = onShowBookmarkButtonChange,
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "Privacy & Security") {
                        SettingsSwitchRow(
                            title = "EasyList Ad & Tracker Blocker",
                            subtitle = "Blocks third-party ads & trackers (${adBlockStats.totalRuleCount} rules, ${adBlockStats.sessionBlockedCount} blocked)",
                            checked = preferences.adBlockerEnabled,
                            onCheckedChange = onAdBlockerChange,
                            testTag = "settings_adblock_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Safe Browsing",
                            subtitle = "Warn before loading malicious or phishing pages",
                            checked = preferences.safeBrowsingEnabled,
                            onCheckedChange = onSafeBrowsingChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Android Autofill & Password Manager",
                            subtitle = autofillStatus.providerSummary,
                            checked = preferences.autofillEnabled && autofillStatus.supportedByOs,
                            enabled = autofillStatus.supportedByOs,
                            onCheckedChange = onAutofillChange,
                            testTag = "settings_autofill_switch",
                        )
                        if (autofillStatus.supportedByOs) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsClickableRow(
                                title = "Configure System Autofill Provider",
                                subtitle = if (autofillStatus.serviceEnabledInSystem) {
                                    "Manage saved passwords in Android System Settings"
                                } else {
                                    "Tap to select a system password manager"
                                },
                                icon = Icons.Default.Password,
                                onClick = onOpenSystemAutofillSettings,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Allow Website Cookies",
                            subtitle = "Required for logins on most websites",
                            checked = preferences.cookiesEnabled,
                            onCheckedChange = onCookiesEnabledChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Allow Third-Party Cookies",
                            subtitle = "Disabled by default to limit cross-site tracking",
                            checked = preferences.thirdPartyCookiesEnabled,
                            enabled = preferences.cookiesEnabled,
                            onCheckedChange = onThirdPartyCookiesChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Send Do Not Track (DNT)",
                            subtitle = "Include DNT: 1 header on outgoing web requests",
                            checked = preferences.doNotTrackEnabled,
                            onCheckedChange = onDoNotTrackChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Wipe Incognito Data on Exit",
                            subtitle = "Clear private session cookies & cache when browser closes",
                            checked = preferences.clearIncognitoOnExit,
                            onCheckedChange = onClearIncognitoOnExitChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Website Permissions",
                            subtitle = "${savedSitePermissions.size} saved site permission(s) for Camera, Mic & Location",
                            icon = Icons.Default.Security,
                            onClick = { showSitePermissionsDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Clear Browsing Data",
                            subtitle = "Clear history, cache, cookies, and site storage",
                            icon = Icons.Default.DeleteForever,
                            onClick = { showClearDataDialog = true },
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "Network & Auto BDIX") {
                        SettingsSwitchRow(
                            title = "Auto BDIX Fast Mode",
                            subtitle = "Respect HTTP cache headers, reuse valid connections, and reduce telemetry noise",
                            checked = networkUiState.fastModeEnabled,
                            onCheckedChange = onToggleFastMode,
                            testTag = "settings_fast_mode_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Open BLACK NETWORK Dashboard",
                            subtitle = "${networkUiState.networkSnapshot.connectionType.label} • ${networkUiState.autoBdixStatus.label}",
                            icon = Icons.Default.NetworkCheck,
                            onClick = onOpenNetworkDashboard,
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "Advanced & Engine Architecture") {
                        SettingsSwitchRow(
                            title = "Enable JavaScript",
                            subtitle = "Required for modern interactive websites",
                            checked = preferences.javaScriptEnabled,
                            onCheckedChange = onJavaScriptChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = "Desktop Site by Default",
                            subtitle = "Requests desktop layout via User-Agent (compatibility depends on website)",
                            checked = preferences.desktopSiteDefault,
                            onCheckedChange = onDesktopDefaultChange,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Default Text Zoom", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${preferences.textZoomPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = preferences.textZoomPercent.toFloat(),
                                onValueChange = { onTextZoomChange((it / 5f).roundToInt() * 5) },
                                valueRange = 70f..160f,
                                steps = 17,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Active Browser Engine",
                            subtitle = "$activeEngineName\n$activeEngineVersion",
                            icon = Icons.Default.Memory,
                            onClick = { onRequestEngineMigrationPreview(EngineType.CHROMIUM_FUTURE) },
                        )
                    }
                }

                item {
                    val updateStatusSubtitle = when (appUpdateState) {
                        is AppUpdateUiState.Checking -> "Checking GitHub for new APK releases..."
                        is AppUpdateUiState.Available -> "Update v${appUpdateState.release.versionName} available — tap to download"
                        is AppUpdateUiState.Downloading -> {
                            val pct = appUpdateState.progressPercent?.let { " ($it%)" }.orEmpty()
                            "Downloading ${appUpdateState.fileName}$pct"
                        }
                        is AppUpdateUiState.ReadyToInstall -> "APK ready: ${appUpdateState.fileName} — tap to open Downloads"
                        is AppUpdateUiState.UpToDate -> "Up to date (v${BuildConfig.VERSION_NAME}) — tap to re-check"
                        is AppUpdateUiState.Error -> "${appUpdateState.message} — tap to retry"
                        AppUpdateUiState.Idle -> "Installed v${BuildConfig.VERSION_NAME} • Tap to check GitHub"
                    }
                    SettingsSectionCard(title = "App Updates (GitHub)") {
                        SettingsSwitchRow(
                            title = "Auto-Check GitHub Updates",
                            subtitle = "Automatically notify users when a newer APK release is pushed to GitHub",
                            checked = preferences.autoCheckUpdates,
                            onCheckedChange = onAutoCheckUpdatesChange,
                            testTag = "settings_auto_update_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "GitHub Update Repository",
                            subtitle = preferences.githubUpdateRepo.ifBlank { GitHubUpdateDefaults.DEFAULT_GITHUB_REPO },
                            icon = Icons.Default.Code,
                            onClick = { showGithubRepoDialog = true },
                            testTag = "settings_github_repo_row",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Check for App Updates",
                            subtitle = updateStatusSubtitle,
                            icon = Icons.Default.SystemUpdate,
                            onClick = onCheckForUpdatesClick,
                            testTag = "settings_check_updates_row",
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "About") {
                        SettingsClickableRow(
                            title = "BLACK BROWSER",
                            subtitle = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Powered by Yeasin XYZ",
                            icon = Icons.Default.Shield,
                            onClick = {},
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Privacy Information",
                            subtitle = "Local-first storage, zero telemetry, SSL enforcement",
                            icon = Icons.Default.Info,
                            onClick = { showPrivacyDialog = true },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            title = "Open-Source Licenses",
                            subtitle = "AndroidX, Jetpack Compose, Room, DataStore, EasyList syntax",
                            icon = Icons.Default.Code,
                            onClick = { showLicensesDialog = true },
                        )
                    }
                }
            }
        }
    }

    if (showSearchEngineDialog) {
        SingleChoiceDialog(
            title = "Default Search Engine",
            options = SearchEngine.entries.map { it to it.label },
            selected = preferences.searchEngine,
            onSelect = { onSearchEngineChange(it); showSearchEngineDialog = false },
            onDismiss = { showSearchEngineDialog = false },
        )
    }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = "Appearance Theme",
            options = AppThemeMode.entries.map { it to it.label },
            selected = preferences.themeMode,
            onSelect = { onThemeModeChange(it); showThemeDialog = false },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showAddressBarDialog) {
        SingleChoiceDialog(
            title = "Address Bar Position",
            options = AddressBarPosition.entries.map { it to it.label },
            selected = preferences.addressBarPosition,
            onSelect = { onAddressBarPositionChange(it); showAddressBarDialog = false },
            onDismiss = { showAddressBarDialog = false },
        )
    }

    if (showStartupDialog) {
        SingleChoiceDialog(
            title = "Startup Behavior",
            options = StartupBehavior.entries.map { it to it.label },
            selected = preferences.startupBehavior,
            onSelect = { onStartupBehaviorChange(it); showStartupDialog = false },
            onDismiss = { showStartupDialog = false },
        )
    }

    if (showLanguageDialog) {
        val languages = listOf("System Default", "English (US)", "English (UK)", "Bengali", "Spanish", "German", "Japanese")
        SingleChoiceDialog(
            title = "Preferred Language",
            options = languages.map { it to it },
            selected = preferences.preferredLanguage,
            onSelect = { onLanguageChange(it); showLanguageDialog = false },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showHomepageDialog) {
        var hp by remember { mutableStateOf(preferences.homepageUrl) }
        AlertDialog(
            onDismissRequest = { showHomepageDialog = false },
            title = { Text("Homepage URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hp,
                        onValueChange = { hp = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { hp = BrowserPreferences.INTERNAL_HOMEPAGE_URI }) {
                        Text("Reset to Black Browser Home")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onHomepageChange(hp); showHomepageDialog = false }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showHomepageDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDownloadFolderDialog) {
        var folder by remember { mutableStateOf(preferences.defaultDownloadFolder) }
        AlertDialog(
            onDismissRequest = { showDownloadFolderDialog = false },
            title = { Text("Default Download Subfolder") },
            text = {
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    label = { Text("Folder inside Downloads/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDownloadFolderChange(folder.trim().ifBlank { "BlackBrowser" })
                    showDownloadFolderDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadFolderDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showClearDataDialog) {
        ClearBrowsingDataDialog(
            onDismiss = { showClearDataDialog = false },
            onConfirm = { h, c, ck, st, ct ->
                onClearBrowsingData(h, c, ck, st, ct)
                showClearDataDialog = false
            },
        )
    }

    if (showSitePermissionsDialog) {
        AlertDialog(
            onDismissRequest = { showSitePermissionsDialog = false },
            title = { Text("Website Permissions") },
            text = {
                if (savedSitePermissions.isEmpty()) {
                    Text("No saved website permissions yet. Websites must ask your consent before accessing Camera, Microphone, or Location.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedSitePermissions.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.origin, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        "${entry.type.name} • ${if (entry.granted) "Allowed" else "Blocked"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onRevokeSitePermission(entry.origin, entry.type) }) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (savedSitePermissions.isNotEmpty()) {
                    OutlinedButton(onClick = onClearAllSitePermissions) { Text("Reset All") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSitePermissionsDialog = false }) { Text("Close") }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Black Browser Privacy") },
            text = {
                Text(
                    "• All bookmarks, history, shortcuts, and preferences are stored locally on your device, with optional encrypted-in-transit Google Cloud Sync when signed in.\n" +
                        "• URL autocomplete uses only local history and bookmarks—no keystrokes are sent to remote suggestion APIs.\n" +
                        "• Incognito sessions never record history, cookies, cache, or autofill inputs after closing.\n" +
                        "• SSL certificate errors are strictly blocked and never bypassed.\n" +
                        "• Credentials use the Android System Autofill Framework instead of plain-text storage.",
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("OK") }
            },
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open-Source Licenses") },
            text = {
                Text(
                    "BLACK BROWSER — Powered by Yeasin XYZ\n\n" +
                        "Built with Android Jetpack (Compose, Material 3, Room, DataStore, Lifecycle), Kotlin Coroutines, Android System WebView (Chromium), Firebase Auth/Firestore, and EasyList-compatible host filtering rules.",
                )
            },
            confirmButton = {
                Button(onClick = { showLicensesDialog = false }) { Text("Close") }
            },
        )
    }

    if (showGithubRepoDialog) {
        var repoInput by remember {
            mutableStateOf(preferences.githubUpdateRepo.ifBlank { GitHubUpdateDefaults.DEFAULT_GITHUB_REPO })
        }
        AlertDialog(
            onDismissRequest = { showGithubRepoDialog = false },
            title = { Text("GitHub Update Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your GitHub repository (owner/repo or full GitHub URL) where APK releases or update.json are published.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("owner/repo or GitHub URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { repoInput = GitHubUpdateDefaults.DEFAULT_GITHUB_REPO }) {
                        Text("Reset to Default")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGithubRepoChange(repoInput)
                        showGithubRepoDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGithubRepoDialog = false }) { Text("Cancel") }
            },
        )
    }
}
