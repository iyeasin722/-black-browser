package com.example.blackbrowser

import com.example.blackbrowser.data.local.dao.BookmarkDao
import com.example.blackbrowser.data.local.dao.DownloadMetadataDao
import com.example.blackbrowser.data.local.dao.HistoryDao
import com.example.blackbrowser.data.local.dao.RecentlyClosedTabDao
import com.example.blackbrowser.data.local.dao.SavedTabDao
import com.example.blackbrowser.data.local.entity.BookmarkEntity
import com.example.blackbrowser.data.local.entity.BookmarkFolderEntity
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import com.example.blackbrowser.data.local.entity.DownloadStatus
import com.example.blackbrowser.data.local.entity.HistoryEntity
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import com.example.blackbrowser.data.local.entity.SavedTabEntity
import com.example.blackbrowser.data.repository.BookmarkRepository
import com.example.blackbrowser.data.repository.DownloadRepository
import com.example.blackbrowser.data.repository.HistoryRepository
import com.example.blackbrowser.data.repository.TabPersistenceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class InMemoryBookmarkDao : BookmarkDao {
    private val bookmarks = MutableStateFlow<List<BookmarkEntity>>(emptyList())
    private val folders = MutableStateFlow<List<BookmarkFolderEntity>>(emptyList())
    private var nextBookmarkId = 1L
    private var nextFolderId = 1L

    override fun observeAllBookmarks(): Flow<List<BookmarkEntity>> = bookmarks
    override fun searchBookmarks(query: String): Flow<List<BookmarkEntity>> =
        bookmarks.map { list -> list.filter { it.title.contains(query, true) || it.url.contains(query, true) } }
    override suspend fun getByUrl(url: String): BookmarkEntity? = bookmarks.value.firstOrNull { it.url == url }
    override suspend fun getAllOnce(): List<BookmarkEntity> = bookmarks.value
    override suspend fun insertBookmark(bookmark: BookmarkEntity): Long {
        val id = if (bookmark.id == 0L) nextBookmarkId++ else bookmark.id
        val saved = bookmark.copy(id = id)
        bookmarks.value = bookmarks.value.filterNot { it.url == bookmark.url } + saved
        return id
    }
    override suspend fun updateBookmark(bookmark: BookmarkEntity) {
        bookmarks.value = bookmarks.value.map { if (it.id == bookmark.id) bookmark else it }
    }
    override suspend fun deleteBookmarkById(id: Long) {
        bookmarks.value = bookmarks.value.filterNot { it.id == id }
    }
    override suspend fun deleteBookmarkByUrl(url: String) {
        bookmarks.value = bookmarks.value.filterNot { it.url == url }
    }
    override fun observeAllFolders(): Flow<List<BookmarkFolderEntity>> = folders
    override suspend fun insertFolder(folder: BookmarkFolderEntity): Long {
        val id = nextFolderId++
        folders.value = folders.value + folder.copy(id = id)
        return id
    }
    override suspend fun deleteFolderById(folderId: Long) {
        folders.value = folders.value.filterNot { it.id == folderId }
    }
    override suspend fun clearFolderFromBookmarks(folderId: Long) {
        bookmarks.value = bookmarks.value.map { if (it.folderId == folderId) it.copy(folderId = null) else it }
    }
}

private class InMemoryHistoryDao : HistoryDao {
    private val entries = MutableStateFlow<List<HistoryEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAllHistory(): Flow<List<HistoryEntity>> =
        entries.map { list -> list.sortedByDescending { it.visitedAt } }
    override suspend fun getAllOnce(): List<HistoryEntity> =
        entries.value.sortedByDescending { it.visitedAt }
    override fun observeRecentHistory(limit: Int): Flow<List<HistoryEntity>> =
        observeAllHistory().map { it.take(limit) }
    override fun searchHistory(query: String): Flow<List<HistoryEntity>> =
        observeAllHistory().map { list ->
            list.filter { it.title.contains(query, true) || it.url.contains(query, true) }
        }
    override suspend fun findSuggestions(query: String, limit: Int): List<HistoryEntity> =
        entries.value
            .sortedByDescending { it.visitedAt }
            .filter { it.title.contains(query, true) || it.url.contains(query, true) }
            .take(limit)
    override fun observeTotalCount(): Flow<Int> = entries.map { it.size }
    override suspend fun insertHistory(entry: HistoryEntity): Long {
        val id = nextId++
        entries.value = (entries.value + entry.copy(id = id)).sortedByDescending { it.visitedAt }
        return id
    }
    override suspend fun updateLatestTitle(url: String, title: String) {
        val latest = entries.value.filter { it.url == url }.maxByOrNull { it.visitedAt } ?: return
        entries.value = entries.value.map { if (it.id == latest.id) it.copy(title = title) else it }
    }
    override suspend fun deleteById(id: Long) {
        entries.value = entries.value.filterNot { it.id == id }
    }
    override suspend fun deleteSince(sinceTimestamp: Long) {
        entries.value = entries.value.filterNot { it.visitedAt >= sinceTimestamp }
    }
    override suspend fun clearAll() {
        entries.value = emptyList()
    }
}

private class InMemoryClosedTabDao : RecentlyClosedTabDao {
    private val items = MutableStateFlow<List<RecentlyClosedTabEntity>>(emptyList())
    private var nextId = 1L

    override fun observeRecentlyClosed(): Flow<List<RecentlyClosedTabEntity>> = items
    override suspend fun getMostRecent(): RecentlyClosedTabEntity? = items.value.maxByOrNull { it.closedAt }
    override suspend fun insertClosedTab(tab: RecentlyClosedTabEntity): Long {
        val id = nextId++
        items.value = listOf(tab.copy(id = id)) + items.value
        return id
    }
    override suspend fun deleteById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
    override suspend fun clearAll() {
        items.value = emptyList()
    }
}

private class InMemoryDownloadDao : DownloadMetadataDao {
    private val items = MutableStateFlow<List<DownloadMetadataEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAllDownloads(): Flow<List<DownloadMetadataEntity>> = items
    override suspend fun getActiveDownloads(): List<DownloadMetadataEntity> =
        items.value.filter { it.status in setOf("PENDING", "RUNNING", "PAUSED") }
    override suspend fun insert(entity: DownloadMetadataEntity): Long {
        val id = nextId++
        items.value = listOf(entity.copy(id = id)) + items.value
        return id
    }
    override suspend fun update(entity: DownloadMetadataEntity) {
        items.value = items.value.map { if (it.id == entity.id) entity else it }
    }
    override suspend fun deleteById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
    override suspend fun clearAll() {
        items.value = emptyList()
    }
}

private class InMemorySavedTabDao : SavedTabDao {
    private var items: List<SavedTabEntity> = emptyList()

    override suspend fun getSavedTabs(): List<SavedTabEntity> = items.sortedBy { it.sortOrder }

    override suspend fun insertAll(tabs: List<SavedTabEntity>) {
        items = items + tabs
    }

    override suspend fun clearAll() {
        items = emptyList()
    }
}

class BrowserDatabaseAndPersistenceTest {

    private lateinit var bookmarkRepo: BookmarkRepository
    private lateinit var historyRepo: HistoryRepository
    private lateinit var tabRepo: TabPersistenceRepository
    private lateinit var downloadRepo: DownloadRepository

    @Before
    fun setup() {
        bookmarkRepo = BookmarkRepository(InMemoryBookmarkDao())
        historyRepo = HistoryRepository(InMemoryHistoryDao())
        tabRepo = TabPersistenceRepository(InMemoryClosedTabDao(), InMemorySavedTabDao())
        downloadRepo = DownloadRepository(InMemoryDownloadDao())
    }

    @Test
    fun `bookmarks persist with folder support and prevent duplicates on edit`() = runBlocking {
        val folderId = bookmarkRepo.createFolder("Docs")
        val id1 = bookmarkRepo.addOrUpdateBookmark("Kotlin Docs", "https://kotlinlang.org/docs", folderId)
        val id2 = bookmarkRepo.addOrUpdateBookmark("Android Dev", "https://developer.android.com", null)

        val saved = bookmarkRepo.allBookmarks.first()
        assertEquals(2, saved.size)
        assertTrue(bookmarkRepo.isBookmarked("https://kotlinlang.org/docs"))

        // Editing bookmark 2 to an already-bookmarked URL should be rejected to avoid duplicates
        val second = saved.first { it.id == id2 }
        assertEquals(false, bookmarkRepo.updateBookmark(second.copy(url = "https://kotlinlang.org/docs")))

        // Editing bookmark 1 title/URL to a unique URL succeeds and updates host
        val first = saved.first { it.id == id1 }
        assertTrue(bookmarkRepo.updateBookmark(first.copy(title = "Kotlin Lang", url = "https://kotlinlang.org")))
        assertTrue(bookmarkRepo.isBookmarked("https://kotlinlang.org"))
    }

    @Test
    fun `history excludes incognito visits and non-web schemes completely`() = runBlocking {
        historyRepo.recordVisit("https://public.example.com", "Public Page", isIncognito = false)
        historyRepo.recordVisit("https://secret.example.com", "Private Page", isIncognito = true)
        historyRepo.recordVisit("blackbrowser://home", "Home", isIncognito = false)
        historyRepo.recordVisit("data:text/html,<h1>test</h1>", "Data", isIncognito = false)
        historyRepo.recordVisit("file:///sdcard/test.html", "Local", isIncognito = false)

        val entries = historyRepo.allHistory.first()
        assertEquals(1, entries.size)
        assertEquals("https://public.example.com", entries.first().url)
    }

    @Test
    fun `recently closed tabs exclude incognito and restore normal tabs`() = runBlocking {
        tabRepo.saveRecentlyClosed("https://priv.example.com", "Private", isDesktopMode = false, isIncognito = true)
        assertNull(tabRepo.popMostRecent())

        tabRepo.saveRecentlyClosed("https://news.ycombinator.com", "HN", isDesktopMode = true, isIncognito = false)
        val restored = tabRepo.popMostRecent()
        assertEquals("https://news.ycombinator.com", restored?.url)
        assertTrue(restored?.isDesktopMode == true)
    }

    @Test
    fun `download metadata persists status updates`() = runBlocking {
        val id = downloadRepo.insert(
            DownloadMetadataEntity(
                systemDownloadId = 42L,
                fileName = "spec.pdf",
                url = "https://example.com/spec.pdf",
                mimeType = "application/pdf",
                status = DownloadStatus.RUNNING.name,
            ),
        )
        val inserted = downloadRepo.allDownloads.first().first { it.id == id }
        downloadRepo.update(inserted.copy(status = DownloadStatus.SUCCESSFUL.name, downloadedBytes = 1024L))

        val updated = downloadRepo.allDownloads.first().first { it.id == id }
        assertEquals(DownloadStatus.SUCCESSFUL.name, updated.status)
        assertEquals(1024L, updated.downloadedBytes)
    }

    @Test
    fun `open normal tabs persist and restore active selection`() = runBlocking {
        tabRepo.saveOpenNormalTabs(
            listOf(
                SavedTabEntity(id = "t1", url = "https://kotlinlang.org", title = "Kotlin", isActive = false, sortOrder = 0),
                SavedTabEntity(id = "t2", url = "https://developer.android.com", title = "Android", isDesktopMode = true, isActive = true, sortOrder = 1),
            ),
        )
        val restored = tabRepo.getSavedNormalTabs()
        assertEquals(2, restored.size)
        assertEquals("https://kotlinlang.org", restored[0].url)
        assertEquals("https://developer.android.com", restored[1].url)
        assertTrue(restored[1].isActive)
        assertTrue(restored[1].isDesktopMode)
    }

    @Test
    fun `history log orders visits by descending timestamp and supports title updates search and deletion`() = runBlocking {
        val olderId = historyRepo.recordVisit(
            url = "https://kotlinlang.org",
            title = "",
            isIncognito = false,
            visitedAt = 1_700_000_000_000L,
        )!!
        historyRepo.recordVisit(
            url = "https://developer.android.com/compose",
            title = "Jetpack Compose",
            isIncognito = false,
            visitedAt = 1_700_000_600_000L,
        )
        historyRepo.recordVisit(
            url = "https://example.org",
            title = "Example",
            isIncognito = false,
            visitedAt = 1_700_001_200_000L,
        )

        // Update title on a previously recorded URL
        historyRepo.updateLatestTitle("https://kotlinlang.org", "Kotlin Programming Language", isIncognito = false)

        val ordered = historyRepo.allHistory.first()
        assertEquals(3, ordered.size)
        assertEquals(3, historyRepo.totalCount.first())
        assertEquals(1_700_001_200_000L, ordered[0].visitedAt)
        assertEquals("https://example.org", ordered[0].url)
        assertEquals("Kotlin Programming Language", ordered[2].title)
        assertEquals("kotlinlang.org", ordered[2].host)

        // Search works by title and URL
        val composeMatches = historyRepo.search("Compose").first()
        assertEquals(1, composeMatches.size)
        assertEquals("https://developer.android.com/compose", composeMatches.first().url)

        // Delete recent window (after 1_700_001_000_000L) leaves the 2 earlier visits
        historyRepo.deleteSince(1_700_001_000_000L)
        assertEquals(2, historyRepo.totalCount.first())

        // Delete single entry by id, then clear remaining
        historyRepo.deleteEntry(olderId)
        assertEquals(1, historyRepo.totalCount.first())

        historyRepo.clearAll()
        assertEquals(0, historyRepo.totalCount.first())
    }
}
