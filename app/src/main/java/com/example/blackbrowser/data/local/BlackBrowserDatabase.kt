package com.example.blackbrowser.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        BookmarkEntity::class,
        BookmarkFolderEntity::class,
        HistoryEntity::class,
        RecentlyClosedTabEntity::class,
        DownloadMetadataEntity::class,
        QuickShortcutEntity::class,
        SavedTabEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class BlackBrowserDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun recentlyClosedTabDao(): RecentlyClosedTabDao
    abstract fun downloadMetadataDao(): DownloadMetadataDao
    abstract fun quickShortcutDao(): QuickShortcutDao
    abstract fun savedTabDao(): SavedTabDao

    companion object {
        @Volatile
        private var instance: BlackBrowserDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_tabs` (
                        `id` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `isDesktopMode` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): BlackBrowserDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(appContext: Context): BlackBrowserDatabase {
            return Room.databaseBuilder(
                appContext,
                BlackBrowserDatabase::class.java,
                "black_browser.db",
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            instance?.let { seedDefaults(it) }
                        }
                    }
                })
                .build()
        }

        internal suspend fun seedDefaults(db: BlackBrowserDatabase) {
            db.bookmarkDao().insertFolder(BookmarkFolderEntity(name = "Reading List"))
            db.bookmarkDao().insertFolder(BookmarkFolderEntity(name = "Developer"))
            db.quickShortcutDao().insertAll(
                listOf(
                    QuickShortcutEntity(title = "Google", url = "https://www.google.com", sortOrder = 0),
                    QuickShortcutEntity(title = "DuckDuckGo", url = "https://duckduckgo.com", sortOrder = 1),
                    QuickShortcutEntity(title = "Wikipedia", url = "https://www.wikipedia.org", sortOrder = 2),
                    QuickShortcutEntity(title = "GitHub", url = "https://github.com", sortOrder = 3),
                    QuickShortcutEntity(title = "MDN Docs", url = "https://developer.mozilla.org", sortOrder = 4),
                    QuickShortcutEntity(title = "Hacker News", url = "https://news.ycombinator.com", sortOrder = 5),
                ),
            )
        }
    }
}
