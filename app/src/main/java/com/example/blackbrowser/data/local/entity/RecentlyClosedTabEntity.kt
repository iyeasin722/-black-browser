package com.example.blackbrowser.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recently_closed_tabs")
data class RecentlyClosedTabEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val isDesktopMode: Boolean = false,
    val closedAt: Long = System.currentTimeMillis(),
)
