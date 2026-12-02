package com.example.blackbrowser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadMetadataDao {
    @Query("SELECT * FROM download_metadata ORDER BY createdAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadMetadataEntity>>

    @Query("SELECT * FROM download_metadata WHERE status IN ('PENDING', 'RUNNING', 'PAUSED')")
    suspend fun getActiveDownloads(): List<DownloadMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadMetadataEntity): Long

    @Update
    suspend fun update(entity: DownloadMetadataEntity)

    @Query("DELETE FROM download_metadata WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM download_metadata")
    suspend fun clearAll()
}
