package com.example.blackbrowser.cloud

import android.content.Context
import com.example.R
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user profile read." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                },
        )
    }

    fun observeCloudBookmarks(userId: String): Flow<List<CloudBookmark>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user bookmark read." }
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeCloudShortcuts(userId: String): Flow<List<CloudShortcut>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user shortcut read." }
        val path = "users/$uid/shortcuts"
        emitAll(
            db.collection("users").document(uid).collection("shortcuts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudShortcut::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeCloudHistory(userId: String): Flow<List<CloudHistoryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user history read." }
        val path = "users/$uid/history"
        emitAll(
            db.collection("users").document(uid).collection("history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.visitedAtMs }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeCloudTabs(userId: String): Flow<List<CloudTab>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user tabs read." }
        val path = "users/$uid/tabs"
        emitAll(
            db.collection("users").document(uid).collection("tabs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudTab::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeCloudSettings(userId: String): Flow<CloudBrowserSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user settings read." }
        val path = "users/$uid/settings/preferences"
        emitAll(
            db.collection("users").document(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(CloudBrowserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                },
        )
    }

    suspend fun isSyncEnabled(userId: String): Boolean {
        return try {
            val uid = requireUserId()
            if (uid != userId) return false
            val doc = db.collection("users").document(uid).get().await()
            if (!doc.exists()) true else doc.getBoolean("syncEnabled") ?: true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user profile write." }
            val safeName = displayName.trim().ifBlank { "Black Browser User" }.take(100)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "syncEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setSyncEnabled(userId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user preference write." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "syncEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCloudBookmark(
        userId: String,
        title: String,
        url: String,
        folderName: String? = null,
    ): Result<Unit> {
        val docId = deterministicCloudDocId("bm", url)
        var docPath = "users/$userId/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user bookmark write." }
            val cleanUrl = url.trim()
            require(
                (cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) &&
                    cleanUrl.length in 8..2048,
            ) {
                "Only HTTP/HTTPS URLs between 8 and 2048 characters can be synced."
            }
            val cleanHost = UrlValidatorAndResolver.extractHost(cleanUrl).take(255)
            val cleanTitle = title.trim().ifBlank { cleanHost.ifBlank { cleanUrl } }.take(200)
            val cleanFolder = folderName?.trim()?.takeIf { it.isNotBlank() }?.take(80)

            val docRef = db.collection("users").document(uid).collection("bookmarks").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "host" to cleanHost,
                    "folderName" to cleanFolder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "host" to cleanHost,
                    "folderName" to cleanFolder,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBookmark(userId: String, bookmarkId: String): Result<Unit> {
        var docPath = "users/$userId/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user bookmark delete." }
            require(bookmarkId.isNotBlank()) { "Bookmark ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCloudShortcut(
        userId: String,
        title: String,
        url: String,
    ): Result<Unit> {
        val docId = deterministicCloudDocId("sc", url)
        var docPath = "users/$userId/shortcuts/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user shortcut write." }
            val cleanUrl = url.trim()
            require(
                (cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) &&
                    cleanUrl.length in 8..2048,
            ) {
                "Only HTTP/HTTPS URLs between 8 and 2048 characters can be synced."
            }
            val cleanHost = UrlValidatorAndResolver.extractHost(cleanUrl)
            val cleanTitle = title.trim().ifBlank { cleanHost.ifBlank { cleanUrl } }.take(80)

            val docRef = db.collection("users").document(uid).collection("shortcuts").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudShortcut(userId: String, shortcutId: String): Result<Unit> {
        var docPath = "users/$userId/shortcuts/$shortcutId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user shortcut delete." }
            require(shortcutId.isNotBlank()) { "Shortcut ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("shortcuts").document(shortcutId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCloudHistoryEntry(
        userId: String,
        title: String,
        url: String,
        visitedAtMs: Long,
    ): Result<Unit> {
        val cleanUrl = url.trim()
        val docId = deterministicCloudDocId("his", "${cleanUrl.lowercase()}_$visitedAtMs")
        var docPath = "users/$userId/history/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user history write." }
            require(
                (cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) &&
                    cleanUrl.length in 8..2048,
            ) {
                "Only HTTP/HTTPS URLs between 8 and 2048 characters can be synced."
            }
            require(visitedAtMs in 1L..4_102_444_800_000L) {
                "Visit timestamp out of valid range."
            }
            val cleanHost = UrlValidatorAndResolver.extractHost(cleanUrl).take(255)
            val cleanTitle = title.trim().ifBlank { cleanHost.ifBlank { cleanUrl } }.take(200)

            val docRef = db.collection("users").document(uid).collection("history").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "host" to cleanHost,
                    "visitedAtMs" to visitedAtMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "host" to cleanHost,
                        "visitedAtMs" to visitedAtMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudHistoryEntry(userId: String, historyId: String): Result<Unit> {
        var docPath = "users/$userId/history/$historyId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user history delete." }
            require(historyId.isNotBlank()) { "History ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("history").document(historyId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCloudHistory(userId: String): Result<Int> {
        val colPath = "users/$userId/history"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user history clear." }
            val colRef = db.collection("users").document(uid).collection("history")
            val docs = colRef.get().await().documents
            if (docs.isEmpty()) return Result.success(0)
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(docs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    suspend fun replaceCloudTabs(userId: String, tabs: List<TabRecord>): Result<Int> {
        val colPath = "users/$userId/tabs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user tabs write." }
            val colRef = db.collection("users").document(uid).collection("tabs")
            val syncableTabs = tabs
                .filter { !it.isIncognito && isValidWebUrl(it.url) }
                .take(500)

            val existingDocs = colRef.get().await().documents.associateBy { it.id }
            val desiredIds = HashSet<String>(syncableTabs.size)
            var syncedCount = 0

            syncableTabs.forEachIndexed { index, tab ->
                val cleanUrl = tab.url.trim()
                val docId = deterministicCloudDocId("tab", "${cleanUrl.lowercase()}_$index")
                desiredIds.add(docId)
                val cleanHost = UrlValidatorAndResolver.extractHost(cleanUrl).take(255)
                val cleanTitle = tab.title.trim().ifBlank { cleanHost.ifBlank { cleanUrl } }.take(200)
                val docRef = colRef.document(docId)
                if (!existingDocs.containsKey(docId)) {
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "host" to cleanHost,
                        "desktopMode" to tab.isDesktopMode,
                        "sortOrder" to index,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    docRef.set(payload).await()
                } else {
                    docRef.update(
                        mapOf(
                            "title" to cleanTitle,
                            "url" to cleanUrl,
                            "host" to cleanHost,
                            "desktopMode" to tab.isDesktopMode,
                            "sortOrder" to index,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
                syncedCount++
            }

            val staleDocs = existingDocs.values.filter { it.id !in desiredIds }
            for (chunk in staleDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudTab(userId: String, tabId: String): Result<Unit> {
        var docPath = "users/$userId/tabs/$tabId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user tab delete." }
            require(tabId.isNotBlank()) { "Tab ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("tabs").document(tabId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCloudTabs(userId: String): Result<Int> {
        val colPath = "users/$userId/tabs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user tabs clear." }
            val docs = db.collection("users").document(uid).collection("tabs").get().await().documents
            if (docs.isEmpty()) return Result.success(0)
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(docs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCloudSettings(userId: String, prefs: BrowserPreferences): Result<Unit> {
        var docPath = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user settings write." }
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            docPath = docRef.path
            val safeHomepage = prefs.homepageUrl.trim().ifBlank { BrowserPreferences.INTERNAL_HOMEPAGE_URI }.take(2048)
            val safeFolder = prefs.defaultDownloadFolder.trim().ifBlank { "Downloads" }.take(120)
            val safeLang = prefs.preferredLanguage.trim().ifBlank { "System Default" }.take(80)
            val safeZoom = prefs.textZoomPercent.coerceIn(50, 200)

            val mutableFields = mapOf(
                "searchEngine" to prefs.searchEngine.name,
                "themeMode" to prefs.themeMode.name,
                "homepageUrl" to safeHomepage,
                "startupBehavior" to prefs.startupBehavior.name,
                "addressBarPosition" to prefs.addressBarPosition.name,
                "showHomeButton" to prefs.showHomeButton,
                "showBookmarkButton" to prefs.showBookmarkButton,
                "javaScriptEnabled" to prefs.javaScriptEnabled,
                "cookiesEnabled" to prefs.cookiesEnabled,
                "thirdPartyCookiesEnabled" to prefs.thirdPartyCookiesEnabled,
                "safeBrowsingEnabled" to prefs.safeBrowsingEnabled,
                "adBlockerEnabled" to prefs.adBlockerEnabled,
                "autofillEnabled" to prefs.autofillEnabled,
                "doNotTrackEnabled" to prefs.doNotTrackEnabled,
                "desktopSiteDefault" to prefs.desktopSiteDefault,
                "textZoomPercent" to safeZoom,
                "clearIncognitoOnExit" to prefs.clearIncognitoOnExit,
                "defaultDownloadFolder" to safeFolder,
                "preferredLanguage" to safeLang,
                "networkMode" to prefs.networkMode.name,
                "fastModeEnabled" to prefs.fastModeEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun isValidWebUrl(url: String): Boolean {
        val trimmed = url.trim()
        return (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)) &&
            trimmed.length in 8..2048
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
