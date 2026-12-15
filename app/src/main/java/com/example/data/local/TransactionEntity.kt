package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val userId: String = "",
    val txType: TransactionType,
    val amount: Double,
    val transactionDateMillis: Long,
    val installmentMonthKey: String = "",
    val notes: String = "",
    val attachmentPath: String = "",
    // Sync metadata
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val deleted: Boolean = false
)
