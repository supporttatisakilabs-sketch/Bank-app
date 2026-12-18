package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val userId: String = "",
    val bankName: String,
    val branch: String = "",
    val accountType: AccountType,
    val nickname: String,
    val last4Digits: String,
    val accountHolder: AccountHolder = AccountHolder.SELF,
    val nomineeName: String = "",
    val interestRate: Double = 0.0,
    val startDateMillis: Long = System.currentTimeMillis(),
    val maturityDateMillis: Long = 0L,
    val notes: String = "",
    val sampleAccount: Boolean = false,
    // DPS-specific fields
    val monthlyInstallment: Double = 0.0,
    val tenureMonths: Int = 60,
    val installmentDay: Int = 10,
    // FDR-specific fields
    val principalAmount: Double = 0.0,
    val autoRenewal: Boolean = false,
    val taxExciseRate: Double = 10.0,
    val pinned: Boolean = false,
    // Lifecycle status
    val status: AccountStatus = AccountStatus.ACTIVE,
    val closedAtMillis: Long = 0L,
    val renewalCount: Int = 0,
    // Sync metadata
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val deleted: Boolean = false
)

fun AccountEntity.maskedLast4(): String =
    com.example.util.BanglaFormatters.maskedLast4(last4Digits)

