package com.example.blackbrowser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.blackbrowser.data.local.entity.QuickShortcutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickShortcutDao {
    @Query("SELECT * FROM quick_shortcuts ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllShortcuts(): Flow<List<QuickShortcutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shortcuts: List<QuickShortcutEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shortcut: QuickShortcutEntity): Long

    @Query("DELETE FROM quick_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
