package com.example.data.local

import kotlinx.serialization.Serializable

@Serializable
enum class AccountType {
    DPS, FDR, SAVINGS, CURRENT
}

@Serializable
enum class AccountStatus {
    ACTIVE, CLOSED
}

@Serializable
enum class AccountHolder {
    SELF, SPOUSE, CHILD, OTHER
}

@Serializable
enum class TransactionType {
    DEPOSIT, WITHDRAWAL
}

@Serializable
enum class SyncStatus {
    PENDING_UPLOAD,
    SYNCED,
    CONFLICT
}

enum class AppLanguage(val tag: String) {
    BN("bn"),
    EN("en")
}

sealed interface SyncIndicatorState {
    data object OfflineOnly : SyncIndicatorState
    data class OfflinePending(val pendingCount: Int) : SyncIndicatorState
    data object Syncing : SyncIndicatorState
    data object AutoSynced : SyncIndicatorState
    data class Conflicts(val count: Int) : SyncIndicatorState
}
