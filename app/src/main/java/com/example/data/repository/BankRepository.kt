package com.example.data.repository

import android.content.Context
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.BankTrackerDao
import com.example.data.local.SampleDataSeeder
import com.example.data.local.SyncConflictEntity
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.AppPreferences
import com.example.data.remote.BankSyncEngine
import com.example.util.BanglaFormatters
import com.example.util.SecurityUtils
import com.example.widget.BankTrackerWidget
import com.example.worker.CloudSyncWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class BankRepository(
    private val context: Context,
    private val dao: BankTrackerDao,
    private val preferences: AppPreferences,
    private val syncEngine: BankSyncEngine
) {
    val activeAccounts: Flow<List<AccountEntity>> = dao.observeActiveAccounts()
    val activeTransactions: Flow<List<TransactionEntity>> = dao.observeActiveTransactions()
    val sampleAccountCount: Flow<Int> = dao.observeSampleAccountCount()
    val pendingUploadCount: Flow<Int> = dao.observePendingUploadCount()
    val conflicts: Flow<List<SyncConflictEntity>> = dao.observeConflicts()
    val conflictCount: Flow<Int> = dao.observeConflictCount()

    fun observeAccount(accountId: String): Flow<AccountEntity?> = dao.observeAccountById(accountId)

    fun observeTransactionsForAccount(accountId: String): Flow<List<TransactionEntity>> =
        dao.observeTransactionsForAccount(accountId)

    suspend fun ensureSampleDataSeeded() {
        val settings = preferences.settingsFlow.first()
        if (!settings.sampleSeeded) {
            val existing = dao.getAllAccountsIncludingDeleted()
            if (existing.isEmpty()) {
                val (accounts, txs) = SampleDataSeeder.createSampleAccounts()
                dao.upsertAccounts(accounts)
                dao.upsertTransactions(txs)
                BankTrackerWidget.refreshAll(context)
            }
            preferences.markSampleSeeded()
        }
    }

    suspend fun clearSampleData() {
        val now = System.currentTimeMillis()
        dao.softDeleteSampleTransactions(now)
        dao.softDeleteSampleAccounts(now)
        onLocalDataMutated()
    }

    suspend fun saveAccount(account: AccountEntity) {
        val now = System.currentTimeMillis()
        val sanitizedLast4 = account.last4Digits.filter { it.isDigit() }.takeLast(4).padStart(4, '0')
        val updated = account.copy(
            id = account.id.ifBlank { UUID.randomUUID().toString() },
            last4Digits = sanitizedLast4,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now,
            deleted = false
        )
        dao.upsertAccount(updated)
        onLocalDataMutated()
    }

    suspend fun deleteAccount(accountId: String) {
        val existing = dao.getAccountById(accountId) ?: return
        val now = System.currentTimeMillis()
        dao.softDeleteTransactionsForAccount(accountId, now)
        dao.upsertAccount(
            existing.copy(
                deleted = true,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        onLocalDataMutated()
    }

    suspend fun saveTransaction(tx: TransactionEntity) {
        val now = System.currentTimeMillis()
        val updated = tx.copy(
            id = tx.id.ifBlank { UUID.randomUUID().toString() },
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now,
            deleted = false
        )
        dao.upsertTransaction(updated)
        onLocalDataMutated()
    }

    suspend fun deleteTransaction(txId: String) {
        val existing = dao.getTransactionById(txId) ?: return
        val now = System.currentTimeMillis()
        SecurityUtils.deletePrivateAttachment(existing.attachmentPath)
        dao.upsertTransaction(
            existing.copy(
                deleted = true,
                attachmentPath = "",
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        onLocalDataMutated()
    }

    /**
     * Marks this month's DPS installment paid with duplicate-month protection.
     * Returns true if inserted, false if this month's installment was already paid.
     */
    suspend fun markDpsInstallmentPaidThisMonth(
        account: AccountEntity,
        noteText: String
    ): Boolean {
        if (account.accountType != AccountType.DPS) return false
        val now = System.currentTimeMillis()
        val monthKey = BanglaFormatters.monthKey(now)
        val existingCount = dao.countDpsInstallmentForMonth(account.id, monthKey)
        if (existingCount > 0) return false

        val tx = TransactionEntity(
            id = UUID.randomUUID().toString(),
            accountId = account.id,
            userId = account.userId,
            txType = TransactionType.DEPOSIT,
            amount = account.monthlyInstallment.coerceAtLeast(0.0),
            transactionDateMillis = now,
            installmentMonthKey = monthKey,
            notes = noteText,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now,
            createdAtMillis = now
        )
        dao.upsertTransaction(tx)
        onLocalDataMutated()
        return true
    }

    suspend fun getSnapshotForBackup(): Pair<List<AccountEntity>, List<TransactionEntity>> {
        return dao.getActiveAccountsOnce() to dao.getActiveTransactionsOnce()
    }

    suspend fun restoreFromBackup(accounts: List<AccountEntity>, transactions: List<TransactionEntity>) {
        val now = System.currentTimeMillis()
        val normalizedAccounts = accounts.map {
            it.copy(
                last4Digits = it.last4Digits.filter { ch -> ch.isDigit() }.takeLast(4).padStart(4, '0'),
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now,
                deleted = false
            )
        }
        val normalizedTx = transactions.map {
            it.copy(
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now,
                deleted = false
            )
        }
        dao.upsertAccounts(normalizedAccounts)
        dao.upsertTransactions(normalizedTx)
        onLocalDataMutated()
    }

    suspend fun resolveConflictKeepLocal(conflict: SyncConflictEntity) {
        syncEngine.resolveConflictKeepLocal(conflict)
        BankTrackerWidget.refreshAll(context)
    }

    suspend fun resolveConflictKeepCloud(conflict: SyncConflictEntity) {
        syncEngine.resolveConflictKeepCloud(conflict)
        BankTrackerWidget.refreshAll(context)
    }

    private suspend fun onLocalDataMutated() {
        BankTrackerWidget.refreshAll(context)
        CloudSyncWorker.enqueue(context)
        syncEngine.syncNow()
    }
}
