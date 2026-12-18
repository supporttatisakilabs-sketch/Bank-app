package com.example.data.repository

import android.content.Context
import com.example.data.local.AccountEntity
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.BankTrackerDao
import com.example.data.local.DemoDataCleanup
import com.example.data.local.FamilyVaultItemEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.AppPreferences
import com.example.data.remote.BankSyncEngine
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import com.example.util.SecurityUtils
import com.example.widget.BankTrackerWidget
import com.example.worker.CloudSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

class BankRepository(
    private val context: Context,
    private val dao: BankTrackerDao,
    private val preferences: AppPreferences,
    private val syncEngine: BankSyncEngine
) {
    private val bgSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val activeAccounts: Flow<List<AccountEntity>> = dao.observeActiveAccounts()
    val activeTransactions: Flow<List<TransactionEntity>> = dao.observeActiveTransactions()
    val activeVaultItems: Flow<List<FamilyVaultItemEntity>> = dao.observeActiveVaultItems()
    val pendingUploadCount: Flow<Int> = dao.observePendingUploadCount()
    val conflicts: Flow<List<SyncConflictEntity>> = dao.observeConflicts()
    val conflictCount: Flow<Int> = dao.observeConflictCount()

    fun observeAccount(accountId: String): Flow<AccountEntity?> = dao.observeAccountById(accountId)

    fun observeTransactionsForAccount(accountId: String): Flow<List<TransactionEntity>> =
        dao.observeTransactionsForAccount(accountId)

    suspend fun purgeDemoDataOnStartup() {
        val settings = preferences.settingsFlow.first()
        val demoCount = dao.countAnyDemoRecords()
        if (!settings.demoPurged || demoCount > 0) {
            val now = System.currentTimeMillis()
            dao.deleteLocalOnlyDemoTransactions()
            dao.softDeleteSyncedDemoTransactions(now)
            dao.deleteLocalOnlyDemoAccounts()
            dao.softDeleteSyncedDemoAccounts(now)
            dao.deleteSampleConflicts()
            preferences.markDemoPurged()
            if (demoCount > 0) {
                onLocalDataMutated()
            }
        }
    }

    suspend fun saveAccount(account: AccountEntity) {
        val now = System.currentTimeMillis()
        val sanitizedAccountNo = BanglaFormatters.sanitizeAccountNumber(account.last4Digits)
        val updated = account.copy(
            id = account.id.ifBlank { UUID.randomUUID().toString() },
            last4Digits = sanitizedAccountNo,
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
        preferences.clearReminderSnooze(account.id)
        onLocalDataMutated()
        return true
    }

    suspend fun payBatchDpsInstallments(
        items: List<Pair<AccountEntity, Double>>,
        noteText: String
    ): Int {
        if (items.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val monthKey = BanglaFormatters.monthKey(now)
        val toInsert = mutableListOf<TransactionEntity>()
        val paidAccountIds = mutableListOf<String>()

        for ((account, customAmount) in items) {
            if (account.accountType != AccountType.DPS || account.status != AccountStatus.ACTIVE) continue
            val existingCount = dao.countDpsInstallmentForMonth(account.id, monthKey)
            if (existingCount > 0) continue
            val safeAmount = customAmount.coerceAtLeast(0.0)
            if (safeAmount <= 0.0) continue
            toInsert += TransactionEntity(
                id = UUID.randomUUID().toString(),
                accountId = account.id,
                userId = account.userId,
                txType = TransactionType.DEPOSIT,
                amount = safeAmount,
                transactionDateMillis = now,
                installmentMonthKey = monthKey,
                notes = noteText,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now,
                createdAtMillis = now
            )
            paidAccountIds += account.id
        }

        if (toInsert.isEmpty()) return 0
        dao.upsertTransactions(toInsert)
        for (accId in paidAccountIds) {
            preferences.clearReminderSnooze(accId)
        }
        onLocalDataMutated()
        return toInsert.size
    }

    suspend fun saveBatchTransactions(transactions: List<TransactionEntity>): Int {
        if (transactions.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val sanitized = transactions
            .filter { it.accountId.isNotBlank() && it.amount > 0.0 }
            .map { tx ->
                tx.copy(
                    id = tx.id.ifBlank { UUID.randomUUID().toString() },
                    notes = tx.notes.trim().take(240),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = now,
                    createdAtMillis = if (tx.createdAtMillis > 0L) tx.createdAtMillis else now,
                    deleted = false
                )
            }
        if (sanitized.isEmpty()) return 0
        dao.upsertTransactions(sanitized)
        onLocalDataMutated()
        return sanitized.size
    }

    suspend fun saveVaultItem(item: FamilyVaultItemEntity) {
        val now = System.currentTimeMillis()
        val clean = item.copy(
            id = item.id.ifBlank { UUID.randomUUID().toString() },
            title = item.title.trim().take(100),
            referenceCode = item.referenceCode.trim().take(100),
            note = item.note.trim().take(400),
            updatedAt = now,
            deleted = false
        )
        dao.upsertVaultItem(clean)
    }

    suspend fun deleteVaultItem(id: String) {
        dao.softDeleteVaultItem(id, System.currentTimeMillis())
    }

    suspend fun updateAccountNominee(accountId: String, nomineeName: String) {
        val existing = dao.getAccountById(accountId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertAccount(
            existing.copy(
                nomineeName = nomineeName.trim().take(80),
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        onLocalDataMutated()
    }

    suspend fun toggleAccountPinned(accountId: String) {
        val existing = dao.getAccountById(accountId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertAccount(
            existing.copy(
                pinned = !existing.pinned,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        onLocalDataMutated()
    }

    suspend fun renewAccount(
        sourceAccountId: String,
        targetType: AccountType,
        newPrincipalOrInstallment: Double,
        newInterestRate: Double,
        newTenureMonths: Int,
        newStartDateMillis: Long,
        newAutoRenewal: Boolean,
        renewalNote: String
    ): String? {
        val existing = dao.getAccountById(sourceAccountId) ?: return null
        val now = System.currentTimeMillis()
        val safeTenure = newTenureMonths.coerceIn(1, 600)
        val newMaturity = FinancialCalculator.calculateAutoMaturityDateMillis(newStartDateMillis, safeTenure)
        val newAccountId = UUID.randomUUID().toString()

        val closedOld = existing.copy(
            status = AccountStatus.CLOSED,
            closedAtMillis = now,
            pinned = false,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now
        )
        val renewedAccount = AccountEntity(
            id = newAccountId,
            userId = existing.userId,
            bankName = existing.bankName,
            branch = existing.branch,
            accountType = targetType,
            nickname = existing.nickname,
            last4Digits = existing.last4Digits,
            accountHolder = existing.accountHolder,
            nomineeName = existing.nomineeName,
            interestRate = newInterestRate.coerceIn(0.0, 50.0),
            startDateMillis = newStartDateMillis,
            maturityDateMillis = newMaturity,
            notes = renewalNote.trim().take(500),
            sampleAccount = false,
            monthlyInstallment = if (targetType == AccountType.DPS) newPrincipalOrInstallment.coerceAtLeast(0.0) else 0.0,
            tenureMonths = safeTenure,
            installmentDay = existing.installmentDay,
            principalAmount = if (targetType == AccountType.FDR) newPrincipalOrInstallment.coerceAtLeast(0.0) else 0.0,
            autoRenewal = newAutoRenewal,
            taxExciseRate = existing.taxExciseRate,
            pinned = existing.pinned,
            status = AccountStatus.ACTIVE,
            closedAtMillis = 0L,
            renewalCount = existing.renewalCount + 1,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now,
            createdAtMillis = now
        )
        dao.upsertAccounts(listOf(closedOld, renewedAccount))
        preferences.clearReminderSnooze(sourceAccountId)
        onLocalDataMutated()
        return newAccountId
    }

    suspend fun encashAndCloseAccount(
        accountId: String,
        finalPayoutAmount: Double,
        closingDateMillis: Long,
        noteText: String
    ): Boolean {
        val existing = dao.getAccountById(accountId) ?: return false
        val now = System.currentTimeMillis()
        dao.upsertAccount(
            existing.copy(
                status = AccountStatus.CLOSED,
                closedAtMillis = closingDateMillis,
                pinned = false,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        if (finalPayoutAmount > 0.0) {
            dao.upsertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    accountId = existing.id,
                    userId = existing.userId,
                    txType = TransactionType.WITHDRAWAL,
                    amount = finalPayoutAmount,
                    transactionDateMillis = closingDateMillis,
                    notes = noteText.trim().take(240),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = now,
                    createdAtMillis = now
                )
            )
        }
        preferences.clearReminderSnooze(accountId)
        onLocalDataMutated()
        return true
    }

    suspend fun reopenAccount(accountId: String) {
        val existing = dao.getAccountById(accountId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertAccount(
            existing.copy(
                status = AccountStatus.ACTIVE,
                closedAtMillis = 0L,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        onLocalDataMutated()
    }

    suspend fun getSnapshotForBackup(): Pair<List<AccountEntity>, List<TransactionEntity>> {
        return dao.getActiveAccountsOnce() to dao.getActiveTransactionsOnce()
    }

    suspend fun getVaultSnapshotForBackup(): List<FamilyVaultItemEntity> {
        return dao.getActiveVaultItemsOnce()
    }

    suspend fun restoreFromBackup(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        vaultItems: List<FamilyVaultItemEntity> = emptyList()
    ) {
        val now = System.currentTimeMillis()
        val (realAccounts, realTransactions) = DemoDataCleanup.filterRealAccountsAndTransactions(accounts, transactions)
        val normalizedAccounts = realAccounts
            .filter { it.id.isNotBlank() }
            .map {
                it.copy(
                    bankName = it.bankName.trim().ifBlank { "Bank" }.take(80),
                    branch = it.branch.trim().take(80),
                    nickname = it.nickname.trim().ifBlank { it.bankName.trim().ifBlank { "Account" } }.take(60),
                    last4Digits = BanglaFormatters.sanitizeAccountNumber(it.last4Digits),
                    interestRate = it.interestRate.coerceIn(0.0, 100.0),
                    monthlyInstallment = it.monthlyInstallment.coerceAtLeast(0.0),
                    tenureMonths = it.tenureMonths.coerceIn(0, 600),
                    installmentDay = it.installmentDay.coerceIn(1, 31),
                    principalAmount = it.principalAmount.coerceAtLeast(0.0),
                    taxExciseRate = it.taxExciseRate.coerceIn(0.0, 100.0),
                    sampleAccount = false,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = now,
                    deleted = false
                )
            }
        val existingIds = dao.getActiveAccountsOnce().map { it.id }.toSet()
        val validAccountIds = existingIds + normalizedAccounts.map { it.id }
        val normalizedTx = realTransactions
            .filter { it.id.isNotBlank() && it.accountId in validAccountIds && it.amount > 0.0 }
            .map {
                it.copy(
                    amount = it.amount.coerceAtLeast(0.01),
                    notes = it.notes.trim().take(240),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = now,
                    deleted = false
                )
            }
        val normalizedVault = vaultItems
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .map {
                it.copy(
                    title = it.title.trim().take(100),
                    referenceCode = it.referenceCode.trim().take(100),
                    note = it.note.trim().take(400),
                    updatedAt = now,
                    deleted = false
                )
            }
        dao.upsertAccounts(normalizedAccounts)
        dao.upsertTransactions(normalizedTx)
        if (normalizedVault.isNotEmpty()) {
            dao.upsertVaultItems(normalizedVault)
        }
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
        bgSyncScope.launch {
            syncEngine.syncNow()
        }
    }
}
