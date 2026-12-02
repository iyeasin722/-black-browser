package com.example.blackbrowser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.blackbrowser.data.local.entity.SavedTabEntity

@Dao
interface SavedTabDao {
    @Query("SELECT * FROM saved_tabs ORDER BY sortOrder ASC")
    suspend fun getSavedTabs(): List<SavedTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tabs: List<SavedTabEntity>)

    @Query("DELETE FROM saved_tabs")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceSavedTabs(tabs: List<SavedTabEntity>) {
        clearAll()
        if (tabs.isNotEmpty()) {
            insertAll(tabs)
        }
    }
}
