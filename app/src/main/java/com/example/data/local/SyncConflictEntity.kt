package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_conflicts")
data class SyncConflictEntity(
    @PrimaryKey val entityId: String,
    val entityType: String, // "ACCOUNT" or "TRANSACTION"
    val title: String,
    val localSummary: String,
    val cloudSummary: String,
    val localJson: String,
    val cloudJson: String,
    val localUpdatedAt: Long,
    val cloudUpdatedAt: Long
)
