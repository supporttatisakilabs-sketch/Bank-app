package com.example.util

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class MonthlyDepositPulse(
    val activeDpsCount: Int,
    val paidDpsCount: Int,
    val unpaidDpsCount: Int,
    val expectedMonthlyDpsTotal: Double,
    val actualMonthlyDpsDeposited: Double,
    val totalDepositedThisMonthAllAccounts: Double,
    val completionFraction: Float
)

enum class LedgerPeriodFilter {
    THIS_MONTH,
    LAST_3_MONTHS,
    THIS_YEAR,
    ALL
}

enum class LedgerTypeFilter {
    ALL,
    DEPOSIT,
    WITHDRAWAL,
    WITH_RECEIPT
}

data class UnifiedTransactionRow(
    val transaction: TransactionEntity,
    val account: AccountEntity?
)

data class UnifiedLedgerResult(
    val rows: List<UnifiedTransactionRow>,
    val totalDeposit: Double,
    val totalWithdrawal: Double,
    val netFlow: Double
)

object MonthlyPulseAndPaymentCard {

    fun computeMonthlyDepositPulse(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): MonthlyDepositPulse {
        val currentMonthKey = BanglaFormatters.monthKey(nowMillis)
        val startToday = FinancialCalculator.startOfDayMillis(nowMillis)
        val activeTx = transactions.filter { !it.deleted }
        val activeAccounts = accounts.filter { !it.deleted && it.status == AccountStatus.ACTIVE }
        val activeIds = activeAccounts.map { it.id }.toSet()

        val activeDps = activeAccounts.filter { acc ->
            acc.accountType == AccountType.DPS &&
                (acc.maturityDateMillis <= 0L || FinancialCalculator.startOfDayMillis(acc.maturityDateMillis) >= startToday)
        }

        val txByAccount = activeTx.groupBy { it.accountId }
        var paidCount = 0
        var expectedTotal = 0.0
        var dpsDepositedThisMonth = 0.0

        for (acc in activeDps) {
            expectedTotal += acc.monthlyInstallment.coerceAtLeast(0.0)
            val thisMonthDeposits = txByAccount[acc.id].orEmpty().filter {
                it.txType == TransactionType.DEPOSIT &&
                    (it.installmentMonthKey == currentMonthKey ||
                        BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonthKey)
            }
            if (thisMonthDeposits.isNotEmpty()) {
                paidCount += 1
                dpsDepositedThisMonth += thisMonthDeposits.sumOf { it.amount }
            }
        }

        val allDepositedThisMonth = activeTx
            .filter {
                it.accountId in activeIds &&
                    it.txType == TransactionType.DEPOSIT &&
                    (it.installmentMonthKey == currentMonthKey ||
                        BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonthKey)
            }
            .sumOf { it.amount }

        val fraction = when {
            expectedTotal > 0.0 -> (dpsDepositedThisMonth / expectedTotal).toFloat().coerceIn(0f, 1f)
            activeDps.isNotEmpty() -> (paidCount.toFloat() / activeDps.size.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

        return MonthlyDepositPulse(
            activeDpsCount = activeDps.size,
            paidDpsCount = paidCount,
            unpaidDpsCount = (activeDps.size - paidCount).coerceAtLeast(0),
            expectedMonthlyDpsTotal = expectedTotal,
            actualMonthlyDpsDeposited = dpsDepositedThisMonth,
            totalDepositedThisMonthAllAccounts = allDepositedThisMonth,
            completionFraction = fraction
        )
    }

    /**
     * Builds a privacy-safe payment card for incoming fund transfers (NPSB/BEFTN/RTGS).
     * Intentionally EXCLUDES balances, principal amounts, interest rates, nominees, and private notes.
     */
    fun buildSafePaymentShareCard(account: AccountEntity, isBangla: Boolean): String {
        val routingInfo = BangladeshBankCatalog.resolveRoutingInfo(account.bankName, account.branch)
        val cleanAccountNumber = BanglaFormatters.sanitizeAccountNumber(account.last4Digits)
        val localizedAccountNo = BanglaFormatters.toLocalizedDigits(cleanAccountNumber, isBangla)
        val typeStr = when (account.accountType) {
            AccountType.DPS -> "DPS"
            AccountType.FDR -> "FDR"
            AccountType.SAVINGS -> if (isBangla) "সঞ্চয়ী (Savings)" else "Savings"
            AccountType.CURRENT -> if (isBangla) "চলতি (Current)" else "Current"
        }

        return buildString {
            appendLine(if (isBangla) "=== পেমেন্ট / ট্রান্সফার তথ্য ===" else "=== Bank Transfer Details ===")
            appendLine((if (isBangla) "অ্যাকাউন্ট নাম: " else "Account Title: ") + account.nickname)
            appendLine((if (isBangla) "ব্যাংক: " else "Bank: ") + account.bankName)
            if (account.branch.isNotBlank()) {
                appendLine((if (isBangla) "শাখা / উপশাখা: " else "Branch: ") + account.branch)
            }
            appendLine((if (isBangla) "ধরন: " else "Type: ") + typeStr)
            appendLine((if (isBangla) "অ্যাকাউন্ট নম্বর: " else "Account No: ") + localizedAccountNo)
            when {
                routingInfo.exactRoutingNumber != null -> appendLine(
                    (if (isBangla) "BEFTN রাউটিং নম্বর: " else "BEFTN Routing No: ") +
                        BanglaFormatters.toLocalizedDigits(routingInfo.exactRoutingNumber, isBangla)
                )
                routingInfo.bankPrefix != null -> appendLine(
                    (if (isBangla) "ব্যাংক রাউটিং কোড: " else "Bank Routing Code: ") +
                        BanglaFormatters.toLocalizedDigits(routingInfo.bankPrefix, isBangla)
                )
            }
        }.trim()
    }

    fun filterUnifiedTransactions(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        query: String,
        periodFilter: LedgerPeriodFilter,
        typeFilter: LedgerTypeFilter,
        holderFilter: AccountHolder? = null,
        accountIdFilter: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): UnifiedLedgerResult {
        val accountMap = accounts.filter { !it.deleted }.associateBy { it.id }
        val startOfToday = FinancialCalculator.startOfDayMillis(nowMillis)
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMonthKey = BanglaFormatters.monthKey(nowMillis)
        val currentYear = calNow.get(Calendar.YEAR)
        val ninetyDaysAgo = startOfToday - TimeUnit.DAYS.toMillis(90)

        val qRaw = query.trim().lowercase()
        val qDigits = BanglaFormatters.toAsciiDigits(qRaw)

        val matched = transactions
            .asSequence()
            .filter { !it.deleted }
            .filter { accountIdFilter.isNullOrBlank() || it.accountId == accountIdFilter }
            .map { tx -> UnifiedTransactionRow(transaction = tx, account = accountMap[tx.accountId]) }
            .filter { row ->
                holderFilter == null || row.account?.accountHolder == holderFilter
            }
            .filter { row ->
                when (typeFilter) {
                    LedgerTypeFilter.ALL -> true
                    LedgerTypeFilter.DEPOSIT -> row.transaction.txType == TransactionType.DEPOSIT
                    LedgerTypeFilter.WITHDRAWAL -> row.transaction.txType == TransactionType.WITHDRAWAL
                    LedgerTypeFilter.WITH_RECEIPT -> row.transaction.attachmentPath.isNotBlank()
                }
            }
            .filter { row ->
                val txMillis = row.transaction.transactionDateMillis
                when (periodFilter) {
                    LedgerPeriodFilter.ALL -> true
                    LedgerPeriodFilter.THIS_MONTH ->
                        BanglaFormatters.monthKey(txMillis) == currentMonthKey ||
                            row.transaction.installmentMonthKey == currentMonthKey
                    LedgerPeriodFilter.LAST_3_MONTHS -> txMillis >= ninetyDaysAgo
                    LedgerPeriodFilter.THIS_YEAR -> {
                        val c = Calendar.getInstance().apply { timeInMillis = txMillis }
                        c.get(Calendar.YEAR) == currentYear
                    }
                }
            }
            .filter { row ->
                if (qRaw.isBlank()) {
                    true
                } else {
                    val tx = row.transaction
                    val acc = row.account
                    val amtStr = tx.amount.toLong().toString()
                    val amtFormatted = BanglaFormatters.formatTaka(tx.amount, false).lowercase()
                    tx.notes.lowercase().contains(qRaw) ||
                        tx.installmentMonthKey.lowercase().contains(qRaw) ||
                        amtStr.contains(qDigits) ||
                        amtFormatted.contains(qRaw) ||
                        (acc != null && (
                            acc.bankName.lowercase().contains(qRaw) ||
                                acc.nickname.lowercase().contains(qRaw) ||
                                acc.branch.lowercase().contains(qRaw) ||
                                acc.last4Digits.contains(qDigits)
                            ))
                }
            }
            .sortedByDescending { it.transaction.transactionDateMillis }
            .toList()

        val deposits = matched
            .filter { it.transaction.txType == TransactionType.DEPOSIT }
            .sumOf { it.transaction.amount }
        val withdrawals = matched
            .filter { it.transaction.txType == TransactionType.WITHDRAWAL }
            .sumOf { it.transaction.amount }

        return UnifiedLedgerResult(
            rows = matched,
            totalDeposit = deposits,
            totalWithdrawal = withdrawals,
            netFlow = deposits - withdrawals
        )
    }
}
