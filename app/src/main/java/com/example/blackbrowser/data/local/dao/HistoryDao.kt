package com.example.blackbrowser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.blackbrowser.data.local.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM browsing_history ORDER BY visitedAt DESC")
    fun observeAllHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browsing_history ORDER BY visitedAt DESC")
    suspend fun getAllOnce(): List<HistoryEntity>

    @Query("SELECT * FROM browsing_history ORDER BY visitedAt DESC LIMIT :limit")
    fun observeRecentHistory(limit: Int): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browsing_history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitedAt DESC")
    fun searchHistory(query: String): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browsing_history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitedAt DESC LIMIT :limit")
    suspend fun findSuggestions(query: String, limit: Int): List<HistoryEntity>

    @Query("SELECT COUNT(*) FROM browsing_history")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntity): Long

    @Query(
        "UPDATE browsing_history SET title = :title " +
            "WHERE id = (SELECT id FROM browsing_history WHERE url = :url ORDER BY visitedAt DESC LIMIT 1)",
    )
    suspend fun updateLatestTitle(url: String, title: String)

    @Query("DELETE FROM browsing_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM browsing_history WHERE visitedAt >= :sinceTimestamp")
    suspend fun deleteSince(sinceTimestamp: Long)

    @Query("DELETE FROM browsing_history")
    suspend fun clearAll()
}
