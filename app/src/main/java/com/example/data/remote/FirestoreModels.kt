package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.BanglaFormatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bankName: String = "",
    val branch: String = "",
    val accountType: String = AccountType.SAVINGS.name,
    val nickname: String = "",
    val last4Digits: String = "0000",
    val accountHolder: String = AccountHolder.SELF.name,
    val nomineeName: String = "",
    val interestRate: Double = 0.0,
    val startDateMillis: Long = 0L,
    val maturityDateMillis: Long = 0L,
    val notes: String = "",
    val sampleAccount: Boolean = false,
    val monthlyInstallment: Double = 0.0,
    val tenureMonths: Int = 0,
    val installmentDay: Int = 10,
    val principalAmount: Double = 0.0,
    val autoRenewal: Boolean = false,
    val taxExciseRate: Double = 10.0,
    val pinned: Boolean = false,
    val status: String = AccountStatus.ACTIVE.name,
    val closedAtMillis: Long = 0L,
    val renewalCount: Int = 0,
    val deleted: Boolean = false,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(syncStatus: SyncStatus = SyncStatus.SYNCED): AccountEntity {
        val safeAccountNo = BanglaFormatters.sanitizeAccountNumber(last4Digits)
        return AccountEntity(
            id = id,
            userId = userId,
            bankName = bankName,
            branch = branch,
            accountType = AccountType.entries.firstOrNull { it.name == accountType } ?: AccountType.SAVINGS,
            nickname = nickname,
            last4Digits = safeAccountNo,
            accountHolder = AccountHolder.entries.firstOrNull { it.name == accountHolder } ?: AccountHolder.SELF,
            nomineeName = nomineeName,
            interestRate = interestRate,
            startDateMillis = startDateMillis,
            maturityDateMillis = maturityDateMillis,
            notes = notes,
            sampleAccount = sampleAccount,
            monthlyInstallment = monthlyInstallment,
            tenureMonths = tenureMonths,
            installmentDay = installmentDay.coerceIn(1, 31),
            principalAmount = principalAmount,
            autoRenewal = autoRenewal,
            taxExciseRate = taxExciseRate,
            pinned = pinned,
            status = AccountStatus.entries.firstOrNull { it.name == status } ?: AccountStatus.ACTIVE,
            closedAtMillis = closedAtMillis,
            renewalCount = renewalCount.coerceAtLeast(0),
            syncStatus = syncStatus,
            updatedAt = clientUpdatedAt.coerceAtLeast(updatedAt?.toDate()?.time ?: 0L),
            lastSyncedAt = clientUpdatedAt,
            createdAtMillis = createdAt?.toDate()?.time ?: clientUpdatedAt,
            deleted = deleted
        )
    }

    companion object {
        fun fromEntityCreateMap(account: AccountEntity, uid: String): Map<String, Any> {
            val safeBank = account.bankName.trim().take(80).ifBlank { "Bank" }
            val safeNick = account.nickname.trim().take(60).ifBlank { safeBank }
            val safeLast4 = BanglaFormatters.sanitizeAccountNumber(account.last4Digits)
            return mapOf(
                "userId" to uid,
                "bankName" to safeBank,
                "branch" to account.branch.trim().take(80),
                "accountType" to account.accountType.name,
                "nickname" to safeNick,
                "last4Digits" to safeLast4,
                "accountHolder" to account.accountHolder.name,
                "nomineeName" to account.nomineeName.trim().take(80),
                "interestRate" to account.interestRate.coerceIn(0.0, 50.0),
                "startDateMillis" to account.startDateMillis.coerceAtLeast(0L),
                "maturityDateMillis" to account.maturityDateMillis.coerceAtLeast(0L),
                "notes" to account.notes.trim().take(500),
                "sampleAccount" to account.sampleAccount,
                "monthlyInstallment" to account.monthlyInstallment.coerceIn(0.0, 1_000_000_000.0),
                "tenureMonths" to account.tenureMonths.coerceIn(0, 600),
                "installmentDay" to account.installmentDay.coerceIn(1, 31),
                "principalAmount" to account.principalAmount.coerceIn(0.0, 1_000_000_000.0),
                "autoRenewal" to account.autoRenewal,
                "taxExciseRate" to account.taxExciseRate.coerceIn(0.0, 100.0),
                "pinned" to account.pinned,
                "status" to account.status.name,
                "closedAtMillis" to account.closedAtMillis.coerceAtLeast(0L),
                "renewalCount" to account.renewalCount.coerceAtLeast(0),
                "deleted" to account.deleted,
                "clientUpdatedAt" to account.updatedAt.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

        fun fromEntityUpdateMap(account: AccountEntity): Map<String, Any> {
            val safeBank = account.bankName.trim().take(80).ifBlank { "Bank" }
            val safeNick = account.nickname.trim().take(60).ifBlank { safeBank }
            val safeLast4 = BanglaFormatters.sanitizeAccountNumber(account.last4Digits)
            return mapOf(
                "bankName" to safeBank,
                "branch" to account.branch.trim().take(80),
                "accountType" to account.accountType.name,
                "nickname" to safeNick,
                "last4Digits" to safeLast4,
                "accountHolder" to account.accountHolder.name,
                "nomineeName" to account.nomineeName.trim().take(80),
                "interestRate" to account.interestRate.coerceIn(0.0, 50.0),
                "startDateMillis" to account.startDateMillis.coerceAtLeast(0L),
                "maturityDateMillis" to account.maturityDateMillis.coerceAtLeast(0L),
                "notes" to account.notes.trim().take(500),
                "sampleAccount" to account.sampleAccount,
                "monthlyInstallment" to account.monthlyInstallment.coerceIn(0.0, 1_000_000_000.0),
                "tenureMonths" to account.tenureMonths.coerceIn(0, 600),
                "installmentDay" to account.installmentDay.coerceIn(1, 31),
                "principalAmount" to account.principalAmount.coerceIn(0.0, 1_000_000_000.0),
                "autoRenewal" to account.autoRenewal,
                "taxExciseRate" to account.taxExciseRate.coerceIn(0.0, 100.0),
                "pinned" to account.pinned,
                "status" to account.status.name,
                "closedAtMillis" to account.closedAtMillis.coerceAtLeast(0L),
                "renewalCount" to account.renewalCount.coerceAtLeast(0),
                "deleted" to account.deleted,
                "clientUpdatedAt" to account.updatedAt.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountId: String = "",
    val txType: String = TransactionType.DEPOSIT.name,
    val amount: Double = 0.0,
    val transactionDateMillis: Long = 0L,
    val installmentMonthKey: String = "",
    val notes: String = "",
    val deleted: Boolean = false,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(
        syncStatus: SyncStatus = SyncStatus.SYNCED,
        existingAttachmentPath: String = ""
    ): TransactionEntity {
        return TransactionEntity(
            id = id,
            accountId = accountId,
            userId = userId,
            txType = TransactionType.entries.firstOrNull { it.name == txType } ?: TransactionType.DEPOSIT,
            amount = amount,
            transactionDateMillis = transactionDateMillis,
            installmentMonthKey = installmentMonthKey,
            notes = notes,
            attachmentPath = existingAttachmentPath,
            syncStatus = syncStatus,
            updatedAt = clientUpdatedAt.coerceAtLeast(updatedAt?.toDate()?.time ?: 0L),
            lastSyncedAt = clientUpdatedAt,
            createdAtMillis = createdAt?.toDate()?.time ?: clientUpdatedAt,
            deleted = deleted
        )
    }

    companion object {
        fun fromEntityCreateMap(tx: TransactionEntity, uid: String): Map<String, Any> {
            return mapOf(
                "userId" to uid,
                "accountId" to tx.accountId,
                "txType" to tx.txType.name,
                "amount" to tx.amount.coerceIn(0.01, 1_000_000_000.0),
                "transactionDateMillis" to tx.transactionDateMillis.coerceAtLeast(0L),
                "installmentMonthKey" to tx.installmentMonthKey.take(16),
                "notes" to tx.notes.trim().take(500),
                "deleted" to tx.deleted,
                "clientUpdatedAt" to tx.updatedAt.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

        fun fromEntityUpdateMap(tx: TransactionEntity): Map<String, Any> {
            return mapOf(
                "accountId" to tx.accountId,
                "txType" to tx.txType.name,
                "amount" to tx.amount.coerceIn(0.01, 1_000_000_000.0),
                "transactionDateMillis" to tx.transactionDateMillis.coerceAtLeast(0L),
                "installmentMonthKey" to tx.installmentMonthKey.take(16),
                "notes" to tx.notes.trim().take(500),
                "deleted" to tx.deleted,
                "clientUpdatedAt" to tx.updatedAt.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}
