package com.example.blackbrowser.cloud

import android.content.Context
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinates non-blocking Google Cloud Firestore background auto-sync for all signed-in
 * normal browsing data (history, bookmarks, shortcuts, open tabs, and preferences) while
 * leaving Incognito data strictly off the network.
 */
class CloudAutoSyncManager(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private var repository: CloudSyncRepository? = null
    private var tabsSyncJob: Job? = null
    private var settingsSyncJob: Job? = null

    private fun currentUserIdOrNull(): String? =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    private fun repo(): CloudSyncRepository =
        repository ?: CloudSyncRepository(context).also { repository = it }

    fun syncHistoryVisit(url: String, title: String, visitedAtMs: Long) {
        val uid = currentUserIdOrNull() ?: return
        if (visitedAtMs <= 0L) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.upsertCloudHistoryEntry(uid, title, url, visitedAtMs)
                }
            }
        }
    }

    fun syncBookmark(title: String, url: String, folderName: String? = null) {
        val uid = currentUserIdOrNull() ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.upsertCloudBookmark(uid, title, url, folderName)
                }
            }
        }
    }

    fun deleteBookmarkByUrl(url: String) {
        val uid = currentUserIdOrNull() ?: return
        val docId = deterministicCloudDocId("bm", url)
        scope.launch(Dispatchers.IO) {
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.deleteCloudBookmark(uid, docId)
                }
            }
        }
    }

    fun syncShortcut(title: String, url: String) {
        val uid = currentUserIdOrNull() ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.upsertCloudShortcut(uid, title, url)
                }
            }
        }
    }

    fun deleteShortcutByUrl(url: String) {
        val uid = currentUserIdOrNull() ?: return
        val docId = deterministicCloudDocId("sc", url)
        scope.launch(Dispatchers.IO) {
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.deleteCloudShortcut(uid, docId)
                }
            }
        }
    }

    fun syncNormalTabs(tabs: List<TabRecord>) {
        val uid = currentUserIdOrNull() ?: return
        val snapshot = tabs.filter { !it.isIncognito }
        tabsSyncJob?.cancel()
        tabsSyncJob = scope.launch(Dispatchers.IO) {
            delay(500)
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.replaceCloudTabs(uid, snapshot)
                }
            }
        }
    }

    fun syncPreferences(prefs: BrowserPreferences) {
        val uid = currentUserIdOrNull() ?: return
        settingsSyncJob?.cancel()
        settingsSyncJob = scope.launch(Dispatchers.IO) {
            delay(400)
            runCatching {
                val r = repo()
                if (r.isSyncEnabled(uid)) {
                    r.upsertCloudSettings(uid, prefs)
                }
            }
        }
    }
}
