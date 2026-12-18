package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BankTrackerDao {

    @Query("SELECT * FROM accounts WHERE is_deleted = 0 ORDER BY pinned DESC, updatedAt DESC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE is_deleted = 0 ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getActiveAccountsOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsIncludingDeleted(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id AND is_deleted = 0 LIMIT 1")
    fun observeAccountById(id: String): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingAccounts(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccounts(accounts: List<AccountEntity>)

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY transactionDateMillis DESC")
    fun observeActiveTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY transactionDateMillis DESC")
    suspend fun getActiveTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId AND is_deleted = 0 ORDER BY transactionDateMillis DESC")
    fun observeTransactionsForAccount(accountId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId AND is_deleted = 0")
    suspend fun getTransactionsForAccountOnce(accountId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsIncludingDeleted(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingTransactions(): List<TransactionEntity>

    @Query(
        "SELECT COUNT(*) FROM transactions WHERE accountId = :accountId AND is_deleted = 0 " +
            "AND txType = 'DEPOSIT' AND installmentMonthKey = :monthKey"
    )
    suspend fun countDpsInstallmentForMonth(accountId: String, monthKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<TransactionEntity>)

    @Query(
        "UPDATE transactions SET is_deleted = 1, syncStatus = 'PENDING_UPLOAD', updatedAt = :nowMillis " +
            "WHERE accountId = :accountId AND is_deleted = 0"
    )
    suspend fun softDeleteTransactionsForAccount(accountId: String, nowMillis: Long)

    @Query(
        "SELECT (SELECT COUNT(*) FROM accounts WHERE sampleAccount = 1 OR id LIKE 'sample-%') + " +
            "(SELECT COUNT(*) FROM transactions WHERE id LIKE 'sample-%' OR accountId IN (SELECT id FROM accounts WHERE sampleAccount = 1 OR id LIKE 'sample-%'))"
    )
    suspend fun countAnyDemoRecords(): Int

    @Query(
        "DELETE FROM transactions WHERE " +
            "(id LIKE 'sample-%' OR accountId IN (SELECT id FROM accounts WHERE sampleAccount = 1 OR id LIKE 'sample-%')) " +
            "AND lastSyncedAt = 0 AND userId = ''"
    )
    suspend fun deleteLocalOnlyDemoTransactions()

    @Query(
        "UPDATE transactions SET is_deleted = 1, syncStatus = 'PENDING_UPLOAD', updatedAt = :nowMillis " +
            "WHERE is_deleted = 0 AND " +
            "(id LIKE 'sample-%' OR accountId IN (SELECT id FROM accounts WHERE sampleAccount = 1 OR id LIKE 'sample-%')) " +
            "AND (lastSyncedAt > 0 OR userId != '')"
    )
    suspend fun softDeleteSyncedDemoTransactions(nowMillis: Long)

    @Query(
        "DELETE FROM accounts WHERE (sampleAccount = 1 OR id LIKE 'sample-%') " +
            "AND lastSyncedAt = 0 AND userId = ''"
    )
    suspend fun deleteLocalOnlyDemoAccounts()

    @Query(
        "UPDATE accounts SET is_deleted = 1, syncStatus = 'PENDING_UPLOAD', updatedAt = :nowMillis " +
            "WHERE is_deleted = 0 AND (sampleAccount = 1 OR id LIKE 'sample-%') " +
            "AND (lastSyncedAt > 0 OR userId != '')"
    )
    suspend fun softDeleteSyncedDemoAccounts(nowMillis: Long)

    @Query("DELETE FROM sync_conflicts WHERE entityId LIKE 'sample-%'")
    suspend fun deleteSampleConflicts()

    @Query(
        "SELECT (SELECT COUNT(*) FROM accounts WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM transactions WHERE syncStatus = 'PENDING_UPLOAD')"
    )
    fun observePendingUploadCount(): Flow<Int>

    // Conflicts
    @Query("SELECT * FROM sync_conflicts ORDER BY localUpdatedAt DESC")
    fun observeConflicts(): Flow<List<SyncConflictEntity>>

    @Query("SELECT COUNT(*) FROM sync_conflicts")
    fun observeConflictCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConflict(conflict: SyncConflictEntity)

    @Query("DELETE FROM sync_conflicts WHERE entityId = :entityId")
    suspend fun deleteConflict(entityId: String)

    @Query("DELETE FROM sync_conflicts")
    suspend fun clearAllConflicts()

    @Query("DELETE FROM accounts WHERE userId != '' AND userId != :activeUid")
    suspend fun deleteAccountsForOtherUsers(activeUid: String)

    @Query("DELETE FROM transactions WHERE userId != '' AND userId != :activeUid")
    suspend fun deleteTransactionsForOtherUsers(activeUid: String)

    // Family Vault Items
    @Query("SELECT * FROM family_vault_items WHERE is_deleted = 0 ORDER BY updatedAt DESC")
    fun observeActiveVaultItems(): Flow<List<FamilyVaultItemEntity>>

    @Query("SELECT * FROM family_vault_items WHERE is_deleted = 0 ORDER BY updatedAt DESC")
    suspend fun getActiveVaultItemsOnce(): List<FamilyVaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultItem(item: FamilyVaultItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultItems(items: List<FamilyVaultItemEntity>)

    @Query("UPDATE family_vault_items SET is_deleted = 1, updatedAt = :nowMillis WHERE id = :id")
    suspend fun softDeleteVaultItem(id: String, nowMillis: Long)
}
