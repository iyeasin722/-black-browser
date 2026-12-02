package com.example.blackbrowser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentlyClosedTabDao {
    @Query("SELECT * FROM recently_closed_tabs ORDER BY closedAt DESC LIMIT 20")
    fun observeRecentlyClosed(): Flow<List<RecentlyClosedTabEntity>>

    @Query("SELECT * FROM recently_closed_tabs ORDER BY closedAt DESC LIMIT 1")
    suspend fun getMostRecent(): RecentlyClosedTabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClosedTab(tab: RecentlyClosedTabEntity): Long

    @Query("DELETE FROM recently_closed_tabs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recently_closed_tabs")
    suspend fun clearAll()
}
