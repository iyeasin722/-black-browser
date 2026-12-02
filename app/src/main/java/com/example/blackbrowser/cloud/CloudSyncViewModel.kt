package com.example.blackbrowser.cloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.data.preferences.BrowserPreferencesRepository
import com.example.blackbrowser.data.repository.BookmarkRepository
import com.example.blackbrowser.data.repository.HistoryRepository
import com.example.blackbrowser.data.repository.QuickShortcutRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(
        val message: String,
        val permissionDenied: Boolean = false,
    ) : CloudUiState<Nothing>
}

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val localBookmarkRepo: BookmarkRepository,
    private val localShortcutRepo: QuickShortcutRepository,
    private val localHistoryRepo: HistoryRepository,
    private val localPreferencesRepo: BrowserPreferencesRepository,
    private val normalTabsProvider: () -> List<TabRecord>,
    private val onRestoreCloudTabs: (List<CloudTab>) -> Int,
    private val onPreferencesRestored: () -> Unit,
    private val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    val userProfile: StateFlow<CloudUiState<UserProfile?>> = repository
        .observeUserProfile(currentUserId)
        .asCloudUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val cloudBookmarks: StateFlow<CloudUiState<List<CloudBookmark>>> = repository
        .observeCloudBookmarks(currentUserId)
        .asCloudUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val cloudShortcuts: StateFlow<CloudUiState<List<CloudShortcut>>> = repository
        .observeCloudShortcuts(currentUserId)
        .asCloudUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val cloudHistory: StateFlow<CloudUiState<List<CloudHistoryEntry>>> = repository
        .observeCloudHistory(currentUserId)
        .asCloudUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val cloudTabs: StateFlow<CloudUiState<List<CloudTab>>> = repository
        .observeCloudTabs(currentUserId)
        .asCloudUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val cloudSettings: StateFlow<CloudUiState<CloudBrowserSettings?>> = repository
        .observeCloudSettings(currentUserId)
        .asCloudUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
                .onFailure { err ->
                    _errorMessage.value = formatFriendlyError(err)
                }
        }
    }

    fun setSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            repository.setSyncEnabled(currentUserId, enabled)
                .onSuccess {
                    _statusMessage.value = if (enabled) {
                        "Google Cloud sync active for bookmarks, shortcuts, history, tabs & settings"
                    } else {
                        "Google Cloud sync paused"
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = formatFriendlyError(err)
                }
            _isBusy.value = false
        }
    }

    fun syncLocalToCloud() {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = null
            try {
                val ensureResult = repository.ensureUserProfile(currentUserId, initialDisplayName)
                if (ensureResult.isFailure) {
                    _errorMessage.value = formatFriendlyError(
                        ensureResult.exceptionOrNull() ?: IllegalStateException("Unable to prepare cloud profile"),
                    )
                    return@launch
                }

                val foldersById = localBookmarkRepo.allFolders.first().associateBy { it.id }
                val localBookmarks = localBookmarkRepo.getAllOnce()
                    .filter { isSyncableWebUrl(it.url) }
                val localShortcuts = localShortcutRepo.shortcuts.first()
                    .filter { isSyncableWebUrl(it.url) }
                val localHistory = localHistoryRepo.getAllOnce()
                    .filter { isSyncableWebUrl(it.url) && it.visitedAt > 0L }
                    .take(200)
                val localTabs = normalTabsProvider()
                val localPrefs = localPreferencesRepo.preferencesFlow.first()

                var syncedBookmarks = 0
                var syncedShortcuts = 0
                var syncedHistory = 0
                var syncedTabs = 0
                var settingsSynced = false
                var failureCount = 0
                var firstFailure: Throwable? = null

                for (bookmark in localBookmarks) {
                    val folderName = bookmark.folderId?.let { foldersById[it]?.name }
                    val res = repository.upsertCloudBookmark(currentUserId, bookmark.title, bookmark.url, folderName)
                    if (res.isSuccess) syncedBookmarks++ else {
                        failureCount++
                        if (firstFailure == null) firstFailure = res.exceptionOrNull()
                    }
                }

                for (shortcut in localShortcuts) {
                    val res = repository.upsertCloudShortcut(currentUserId, shortcut.title, shortcut.url)
                    if (res.isSuccess) syncedShortcuts++ else {
                        failureCount++
                        if (firstFailure == null) firstFailure = res.exceptionOrNull()
                    }
                }

                for (entry in localHistory) {
                    val res = repository.upsertCloudHistoryEntry(currentUserId, entry.title, entry.url, entry.visitedAt)
                    if (res.isSuccess) syncedHistory++ else {
                        failureCount++
                        if (firstFailure == null) firstFailure = res.exceptionOrNull()
                    }
                }

                val tabsResult = repository.replaceCloudTabs(currentUserId, localTabs)
                if (tabsResult.isSuccess) {
                    syncedTabs = tabsResult.getOrDefault(0)
                } else {
                    failureCount++
                    if (firstFailure == null) firstFailure = tabsResult.exceptionOrNull()
                }

                val settingsResult = repository.upsertCloudSettings(currentUserId, localPrefs)
                if (settingsResult.isSuccess) {
                    settingsSynced = true
                } else {
                    failureCount++
                    if (firstFailure == null) firstFailure = settingsResult.exceptionOrNull()
                }

                if (failureCount > 0 && syncedBookmarks == 0 && syncedShortcuts == 0 && syncedHistory == 0 && !settingsSynced) {
                    _errorMessage.value = firstFailure?.let(::formatFriendlyError)
                        ?: "Failed to upload browser data to Google Cloud"
                } else {
                    _statusMessage.value = buildString {
                        append("Synced $syncedBookmarks bookmark(s), $syncedShortcuts shortcut(s), ")
                        append("$syncedHistory history visit(s), $syncedTabs tab(s)")
                        if (settingsSynced) append(", & settings")
                        append(" to Google Cloud")
                        if (failureCount > 0) append(" ($failureCount skipped)")
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importCloudToLocal() {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = null
            try {
                val remoteBookmarks = (cloudBookmarks.value as? CloudUiState.Success)?.data
                    ?: repository.observeCloudBookmarks(currentUserId).first()
                val remoteShortcuts = (cloudShortcuts.value as? CloudUiState.Success)?.data
                    ?: repository.observeCloudShortcuts(currentUserId).first()
                val remoteHistory = (cloudHistory.value as? CloudUiState.Success)?.data
                    ?: repository.observeCloudHistory(currentUserId).first()
                val remoteTabs = (cloudTabs.value as? CloudUiState.Success)?.data
                    ?: repository.observeCloudTabs(currentUserId).first()
                val remoteSettings = (cloudSettings.value as? CloudUiState.Success)?.data
                    ?: repository.observeCloudSettings(currentUserId).first()

                val existingFolders = localBookmarkRepo.allFolders.first()
                    .associateBy { it.name.trim().lowercase() }
                    .toMutableMap()
                val existingShortcutUrls = localShortcutRepo.shortcuts.first()
                    .map { it.url.trim().lowercase() }
                    .toHashSet()
                val existingHistoryKeys = localHistoryRepo.getAllOnce()
                    .map { "${it.url.trim().lowercase()}_${it.visitedAt}" }
                    .toHashSet()

                var importedBookmarks = 0
                var importedShortcuts = 0
                var importedHistory = 0

                for (bookmark in remoteBookmarks) {
                    if (!isSyncableWebUrl(bookmark.url)) continue
                    val folderId = bookmark.folderName
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { folderName ->
                            val folderKey = folderName.lowercase()
                            existingFolders[folderKey]?.id ?: run {
                                val newId = localBookmarkRepo.createFolder(folderName)
                                val created = localBookmarkRepo.allFolders.first()
                                    .firstOrNull { it.id == newId }
                                if (created != null) existingFolders[folderKey] = created
                                newId
                            }
                        }

                    localBookmarkRepo.addOrUpdateBookmark(bookmark.title, bookmark.url, folderId)
                    importedBookmarks++
                }

                for (shortcut in remoteShortcuts) {
                    if (!isSyncableWebUrl(shortcut.url)) continue
                    val normalizedKey = shortcut.url.trim().lowercase()
                    if (existingShortcutUrls.add(normalizedKey)) {
                        localShortcutRepo.addShortcut(shortcut.title, shortcut.url)
                        importedShortcuts++
                    }
                }

                for (entry in remoteHistory) {
                    if (!isSyncableWebUrl(entry.url) || entry.visitedAtMs <= 0L) continue
                    val historyKey = "${entry.url.trim().lowercase()}_${entry.visitedAtMs}"
                    if (existingHistoryKeys.add(historyKey)) {
                        val rowId = localHistoryRepo.recordVisit(entry.url, entry.title, isIncognito = false, visitedAt = entry.visitedAtMs)
                        if (rowId != null) importedHistory++
                    }
                }

                val restoredTabsCount = onRestoreCloudTabs(remoteTabs)
                if (remoteSettings != null) {
                    localPreferencesRepo.applyCloudSettings(remoteSettings)
                    onPreferencesRestored()
                }

                _statusMessage.value = buildString {
                    append("Restored $importedBookmarks bookmark(s), $importedShortcuts new shortcut(s), ")
                    append("$importedHistory history visit(s), $restoredTabsCount tab(s)")
                    if (remoteSettings != null) append(", & settings")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = formatFriendlyError(e)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun applyCloudSettingsNow() {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                val remoteSettings = (cloudSettings.value as? CloudUiState.Success)?.data
                    ?: repository.observeCloudSettings(currentUserId).first()
                if (remoteSettings == null) {
                    _statusMessage.value = "No settings saved in Google Cloud yet"
                } else {
                    localPreferencesRepo.applyCloudSettings(remoteSettings)
                    onPreferencesRestored()
                    _statusMessage.value = "Applied synced browser settings to this device"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = formatFriendlyError(e)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteCloudBookmark(bookmarkId: String) {
        viewModelScope.launch {
            _errorMessage.value = null
            repository.deleteCloudBookmark(currentUserId, bookmarkId)
                .onSuccess { _statusMessage.value = "Removed bookmark from cloud" }
                .onFailure { _errorMessage.value = formatFriendlyError(it) }
        }
    }

    fun deleteCloudShortcut(shortcutId: String) {
        viewModelScope.launch {
            _errorMessage.value = null
            repository.deleteCloudShortcut(currentUserId, shortcutId)
                .onSuccess { _statusMessage.value = "Removed shortcut from cloud" }
                .onFailure { _errorMessage.value = formatFriendlyError(it) }
        }
    }

    fun deleteCloudHistoryEntry(historyId: String) {
        viewModelScope.launch {
            _errorMessage.value = null
            repository.deleteCloudHistoryEntry(currentUserId, historyId)
                .onSuccess { _statusMessage.value = "Removed history visit from Google Cloud" }
                .onFailure { _errorMessage.value = formatFriendlyError(it) }
        }
    }

    fun clearCloudHistory() {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            repository.clearCloudHistory(currentUserId)
                .onSuccess { count ->
                    _statusMessage.value = if (count == 0) {
                        "Google Cloud history is already empty"
                    } else {
                        "Cleared $count synced history visit(s) from Google Cloud"
                    }
                }
                .onFailure { _errorMessage.value = formatFriendlyError(it) }
            _isBusy.value = false
        }
    }

    fun deleteCloudTab(tabId: String) {
        viewModelScope.launch {
            _errorMessage.value = null
            repository.deleteCloudTab(currentUserId, tabId)
                .onSuccess { _statusMessage.value = "Removed open tab from Google Cloud" }
                .onFailure { _errorMessage.value = formatFriendlyError(it) }
        }
    }

    fun clearCloudTabs() {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            repository.clearCloudTabs(currentUserId)
                .onSuccess { count ->
                    _statusMessage.value = if (count == 0) {
                        "No open tabs stored in Google Cloud"
                    } else {
                        "Cleared $count synced open tab(s) from Google Cloud"
                    }
                }
                .onFailure { _errorMessage.value = formatFriendlyError(it) }
            _isBusy.value = false
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    private fun <T> Flow<T>.asCloudUiState(): Flow<CloudUiState<T>> =
        map<T, CloudUiState<T>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val denied = firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                emit(
                    CloudUiState.Error(
                        message = formatFriendlyError(firestoreError ?: error),
                        permissionDenied = denied,
                    ),
                )
            }

    private fun isSyncableWebUrl(url: String): Boolean {
        val trimmed = url.trim()
        return (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)) &&
            trimmed.length in 8..2048
    }

    private fun formatFriendlyError(error: Throwable): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (firestoreError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied by Firestore security rules. Please verify your Google account."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud Firestore is temporarily unavailable. Check your internet connection."
            else -> error.localizedMessage ?: "Cloud sync operation failed"
        }
    }
}
