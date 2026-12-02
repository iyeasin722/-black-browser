package com.example.blackbrowser.data.repository

import com.example.blackbrowser.data.local.dao.BookmarkDao
import com.example.blackbrowser.data.local.dao.DownloadMetadataDao
import com.example.blackbrowser.data.local.dao.HistoryDao
import com.example.blackbrowser.data.local.dao.QuickShortcutDao
import com.example.blackbrowser.data.local.dao.RecentlyClosedTabDao
import com.example.blackbrowser.data.local.dao.SavedTabDao
import com.example.blackbrowser.data.local.entity.BookmarkEntity
import com.example.blackbrowser.data.local.entity.BookmarkFolderEntity
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import com.example.blackbrowser.data.local.entity.HistoryEntity
import com.example.blackbrowser.data.local.entity.QuickShortcutEntity
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import com.example.blackbrowser.data.local.entity.SavedTabEntity
import com.example.blackbrowser.security.UrlValidatorAndResolver
import kotlinx.coroutines.flow.Flow

class BookmarkRepository(private val dao: BookmarkDao) {
    val allBookmarks: Flow<List<BookmarkEntity>> = dao.observeAllBookmarks()
    val allFolders: Flow<List<BookmarkFolderEntity>> = dao.observeAllFolders()

    fun search(query: String): Flow<List<BookmarkEntity>> = dao.searchBookmarks(query)

    suspend fun getAllOnce(): List<BookmarkEntity> = dao.getAllOnce()

    suspend fun isBookmarked(url: String): Boolean = dao.getByUrl(url) != null

    suspend fun addOrUpdateBookmark(
        title: String,
        url: String,
        folderId: Long? = null,
    ): Long {
        val existing = dao.getByUrl(url)
        val host = UrlValidatorAndResolver.extractHost(url)
        val now = System.currentTimeMillis()
        val entity = existing?.copy(
            title = title.ifBlank { host.ifBlank { url } },
            folderId = folderId ?: existing.folderId,
            updatedAt = now,
        ) ?: BookmarkEntity(
            title = title.ifBlank { host.ifBlank { url } },
            url = url,
            folderId = folderId,
            host = host,
            createdAt = now,
            updatedAt = now,
        )
        return dao.insertBookmark(entity)
    }

    suspend fun updateBookmark(bookmark: BookmarkEntity): Boolean {
        val conflicting = dao.getByUrl(bookmark.url)
        if (conflicting != null && conflicting.id != bookmark.id) {
            return false
        }
        val host = UrlValidatorAndResolver.extractHost(bookmark.url)
        dao.updateBookmark(
            bookmark.copy(
                host = host,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    suspend fun removeById(id: Long) = dao.deleteBookmarkById(id)

    suspend fun removeByUrl(url: String) = dao.deleteBookmarkByUrl(url)

    suspend fun createFolder(name: String): Long =
        dao.insertFolder(BookmarkFolderEntity(name = name.trim()))

    suspend fun deleteFolder(folderId: Long) {
        dao.clearFolderFromBookmarks(folderId)
        dao.deleteFolderById(folderId)
    }
}

class HistoryRepository(private val dao: HistoryDao) {
    val allHistory: Flow<List<HistoryEntity>> = dao.observeAllHistory()
    val totalCount: Flow<Int> = dao.observeTotalCount()

    suspend fun getAllOnce(): List<HistoryEntity> = dao.getAllOnce()

    fun observeRecent(limit: Int = 8): Flow<List<HistoryEntity>> = dao.observeRecentHistory(limit)

    fun search(query: String): Flow<List<HistoryEntity>> = dao.searchHistory(query)

    suspend fun findSuggestions(query: String, limit: Int = 5): List<HistoryEntity> =
        if (query.isBlank()) emptyList() else dao.findSuggestions(query, limit)

    suspend fun recordVisit(
        url: String,
        title: String,
        isIncognito: Boolean,
        visitedAt: Long = System.currentTimeMillis(),
    ): Long? {
        // Security & Privacy guarantee: never save Incognito browsing or non-web URIs to persistent history.
        if (isIncognito) return null
        val normalized = url.trim()
        if (normalized.isBlank() ||
            (!normalized.startsWith("http://", ignoreCase = true) && !normalized.startsWith("https://", ignoreCase = true))
        ) {
            return null
        }
        val host = UrlValidatorAndResolver.extractHost(normalized)
        return dao.insertHistory(
            HistoryEntity(
                url = normalized,
                title = title.ifBlank { host.ifBlank { normalized } },
                host = host,
                visitedAt = visitedAt,
            ),
        )
    }

    suspend fun updateLatestTitle(url: String, title: String, isIncognito: Boolean) {
        if (isIncognito || url.isBlank() || title.isBlank()) return
        dao.updateLatestTitle(url.trim(), title.trim())
    }

    suspend fun deleteEntry(id: Long) = dao.deleteById(id)

    suspend fun deleteSince(sinceTimestamp: Long) = dao.deleteSince(sinceTimestamp)

    suspend fun clearAll() = dao.clearAll()
}

class TabPersistenceRepository(
    private val dao: RecentlyClosedTabDao,
    private val savedTabDao: SavedTabDao? = null,
) {
    val recentlyClosedTabs: Flow<List<RecentlyClosedTabEntity>> = dao.observeRecentlyClosed()

    suspend fun saveRecentlyClosed(
        url: String,
        title: String,
        isDesktopMode: Boolean,
        isIncognito: Boolean,
    ) {
        // Never persist private/incognito tabs in recently closed tabs.
        if (isIncognito) return
        if (url.isBlank() || url == "about:blank") return
        dao.insertClosedTab(
            RecentlyClosedTabEntity(
                url = url,
                title = title.ifBlank { url },
                isDesktopMode = isDesktopMode,
                closedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun popMostRecent(): RecentlyClosedTabEntity? {
        val recent = dao.getMostRecent() ?: return null
        dao.deleteById(recent.id)
        return recent
    }

    suspend fun saveOpenNormalTabs(tabs: List<SavedTabEntity>) {
        savedTabDao?.replaceSavedTabs(tabs)
    }

    suspend fun getSavedNormalTabs(): List<SavedTabEntity> {
        return savedTabDao?.getSavedTabs().orEmpty()
    }

    suspend fun clearSavedNormalTabs() {
        savedTabDao?.clearAll()
    }

    suspend fun clearAll() = dao.clearAll()
}

class DownloadRepository(private val dao: DownloadMetadataDao) {
    val allDownloads: Flow<List<DownloadMetadataEntity>> = dao.observeAllDownloads()

    suspend fun getActiveDownloads(): List<DownloadMetadataEntity> = dao.getActiveDownloads()

    suspend fun insert(entity: DownloadMetadataEntity): Long = dao.insert(entity)

    suspend fun update(entity: DownloadMetadataEntity) = dao.update(entity)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}

class QuickShortcutRepository(private val dao: QuickShortcutDao) {
    val shortcuts: Flow<List<QuickShortcutEntity>> = dao.observeAllShortcuts()

    suspend fun addShortcut(title: String, url: String) {
        dao.insert(
            QuickShortcutEntity(
                title = title.trim(),
                url = url.trim(),
            ),
        )
    }

    suspend fun removeShortcut(id: Long) = dao.deleteById(id)
}
