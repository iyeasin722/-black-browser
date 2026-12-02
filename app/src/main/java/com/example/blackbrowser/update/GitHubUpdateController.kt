package com.example.blackbrowser.update

import android.content.Context
import com.example.BuildConfig
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import com.example.blackbrowser.data.local.entity.DownloadStatus
import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.example.blackbrowser.system.BrowserDownloadManager
import com.example.blackbrowser.system.DownloadStartResult
import com.example.blackbrowser.system.ShareAndExternalNavigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GitHubUpdateController(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val preferencesFlow: StateFlow<BrowserPreferences>,
    private val downloadsFlow: StateFlow<List<DownloadMetadataEntity>>,
    private val downloadManager: BrowserDownloadManager,
    private val onSaveDismissedTag: suspend (String) -> Unit,
    private val onRequestNotificationPermission: () -> Unit,
    private val onEmitToast: (String) -> Unit,
    private val onNavigateDownloadsFallback: () -> Unit,
    private val updater: GitHubAppUpdater = GitHubAppUpdater(),
) {
    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private var startupCheckLaunched = false

    fun start() {
        observeActiveUpdateDownload()
        if (!startupCheckLaunched) {
            startupCheckLaunched = true
            scope.launch {
                delay(1500L)
                val prefs = preferencesFlow.value
                if (prefs.autoCheckUpdates &&
                    GitHubUpdateParser.normalizeRepoSlug(prefs.githubUpdateRepo) != null
                ) {
                    checkForUpdates(manual = false)
                }
            }
        }
    }

    fun checkForUpdates(manual: Boolean) {
        val current = _uiState.value
        if (current is AppUpdateUiState.Checking || current is AppUpdateUiState.Downloading) {
            if (manual) onEmitToast("Update check or download is already in progress.")
            return
        }

        val prefs = preferencesFlow.value
        _uiState.value = AppUpdateUiState.Checking(manual = manual)
        scope.launch {
            when (
                val result = updater.checkForUpdate(
                    repoInput = prefs.githubUpdateRepo,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                )
            ) {
                is UpdateCheckResult.UpdateFound -> {
                    val release = result.release
                    if (!manual && release.tagName == prefs.dismissedUpdateTag) {
                        _uiState.value = AppUpdateUiState.Available(
                            release = release,
                            isManualCheck = false,
                            promptVisible = false,
                        )
                    } else {
                        _uiState.value = AppUpdateUiState.Available(
                            release = release,
                            isManualCheck = manual,
                            promptVisible = true,
                        )
                    }
                }
                is UpdateCheckResult.AlreadyUpToDate -> {
                    _uiState.value = AppUpdateUiState.UpToDate(
                        currentVersion = result.currentVersion,
                        checkedAtEpochMs = System.currentTimeMillis(),
                        isManualCheck = manual,
                    )
                    if (manual) {
                        onEmitToast("You're on the latest version (v${result.currentVersion}).")
                    }
                }
                is UpdateCheckResult.Failure -> {
                    _uiState.value = if (manual) {
                        AppUpdateUiState.Error(message = result.reason, isManualCheck = true)
                    } else {
                        AppUpdateUiState.Idle
                    }
                    if (manual) {
                        onEmitToast(result.reason)
                    }
                }
            }
        }
    }

    fun downloadUpdate() {
        val release = extractRelease(_uiState.value) ?: return
        val apkUrl = release.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            openReleasePage()
            return
        }

        onRequestNotificationPermission()
        val subFolder = preferencesFlow.value.defaultDownloadFolder.ifBlank { "BlackBrowser" }
        val fileNameHint = release.apkFileName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "BlackBrowser-${release.tagName}.apk"

        scope.launch {
            when (
                val startResult = downloadManager.enqueueDownload(
                    url = apkUrl,
                    userAgent = "BlackBrowser-Updater/${BuildConfig.VERSION_NAME}",
                    contentDisposition = "attachment; filename=\"$fileNameHint\"",
                    mimeType = "application/vnd.android.package-archive",
                    contentLength = release.apkSizeBytes.takeIf { it > 0L } ?: -1L,
                    subFolder = subFolder,
                )
            ) {
                is DownloadStartResult.Started -> {
                    _uiState.value = AppUpdateUiState.Downloading(
                        release = release,
                        metadataId = startResult.metadataId,
                        fileName = startResult.fileName,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes.coerceAtLeast(0L),
                        progressPercent = null,
                        promptVisible = true,
                    )
                    onEmitToast("Downloading ${startResult.fileName}...")
                }
                is DownloadStartResult.Failed -> {
                    _uiState.value = AppUpdateUiState.Error(startResult.reason, isManualCheck = true)
                    onEmitToast(startResult.reason)
                }
            }
        }
    }

    fun openDownloadedUpdate() {
        ShareAndExternalNavigator.openSystemDownloads(appContext)
            .onFailure {
                onNavigateDownloadsFallback()
            }
    }

    fun openReleasePage() {
        val release = extractRelease(_uiState.value)
        val url = release?.releasePageUrl ?: run {
            val slug = GitHubUpdateParser.normalizeRepoSlug(preferencesFlow.value.githubUpdateRepo)
                ?: GitHubUpdateDefaults.DEFAULT_GITHUB_REPO
            "https://github.com/$slug/releases/latest"
        }
        ShareAndExternalNavigator.openExternalUrl(appContext, url)
            .onFailure { err ->
                onEmitToast(err.message ?: "Unable to open GitHub release page.")
            }
    }

    fun dismissPrompt(skipThisVersion: Boolean) {
        when (val state = _uiState.value) {
            is AppUpdateUiState.Available -> {
                if (skipThisVersion) {
                    scope.launch { onSaveDismissedTag(state.release.tagName) }
                }
                _uiState.value = state.copy(promptVisible = false)
            }
            is AppUpdateUiState.Downloading -> {
                _uiState.value = state.copy(promptVisible = false)
                onEmitToast("Update download continuing in background.")
            }
            is AppUpdateUiState.ReadyToInstall -> {
                _uiState.value = state.copy(promptVisible = false)
            }
            else -> Unit
        }
    }

    fun reopenPromptOrCheck() {
        when (val state = _uiState.value) {
            is AppUpdateUiState.Available -> _uiState.value = state.copy(promptVisible = true)
            is AppUpdateUiState.Downloading -> _uiState.value = state.copy(promptVisible = true)
            is AppUpdateUiState.ReadyToInstall -> _uiState.value = state.copy(promptVisible = true)
            else -> checkForUpdates(manual = true)
        }
    }

    private fun observeActiveUpdateDownload() {
        scope.launch {
            downloadsFlow.collect { items ->
                val current = _uiState.value as? AppUpdateUiState.Downloading ?: return@collect
                val match = items.firstOrNull { it.id == current.metadataId } ?: return@collect
                val status = runCatching { DownloadStatus.valueOf(match.status) }
                    .getOrDefault(DownloadStatus.RUNNING)

                when (status) {
                    DownloadStatus.PENDING, DownloadStatus.RUNNING, DownloadStatus.PAUSED -> {
                        val total = match.totalBytes.takeIf { it > 0L } ?: current.totalBytes
                        val pct = if (total > 0L) {
                            ((match.downloadedBytes * 100L) / total).toInt().coerceIn(0, 100)
                        } else {
                            null
                        }
                        _uiState.value = current.copy(
                            downloadedBytes = match.downloadedBytes,
                            totalBytes = total,
                            progressPercent = pct,
                        )
                    }
                    DownloadStatus.SUCCESSFUL -> {
                        _uiState.value = AppUpdateUiState.ReadyToInstall(
                            release = current.release,
                            metadataId = current.metadataId,
                            fileName = match.fileName,
                            promptVisible = true,
                        )
                        onEmitToast("Update APK ready: ${match.fileName}")
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                        val msg = match.errorMessage ?: "APK update download did not complete."
                        _uiState.value = AppUpdateUiState.Error(message = msg, isManualCheck = true)
                        onEmitToast(msg)
                    }
                }
            }
        }
    }

    private fun extractRelease(state: AppUpdateUiState): GitHubReleaseInfo? = when (state) {
        is AppUpdateUiState.Available -> state.release
        is AppUpdateUiState.Downloading -> state.release
        is AppUpdateUiState.ReadyToInstall -> state.release
        else -> null
    }
}
