package com.example.blackbrowser.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_tabs")
data class SavedTabEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val title: String,
    val isDesktopMode: Boolean = false,
    val isActive: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)
