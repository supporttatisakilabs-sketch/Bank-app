package com.example.util

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.maskedLast4
import java.util.concurrent.TimeUnit

data class MaturityTimelineInfo(
    val hasMaturityDate: Boolean,
    val daysRemaining: Int,
    val isMatured: Boolean,
    val elapsedProgress: Float
)

data class FilteredAccountsSummary(
    val count: Int,
    val totalBalance: Double,
    val attentionCount: Int
)

object AccountMetricsAndStatement {

    fun computeMaturityTimeline(
        startDateMillis: Long,
        maturityDateMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): MaturityTimelineInfo {
        if (maturityDateMillis <= 0L) {
            return MaturityTimelineInfo(
                hasMaturityDate = false,
                daysRemaining = 0,
                isMatured = false,
                elapsedProgress = 0f
            )
        }
        val today = FinancialCalculator.startOfDayMillis(nowMillis)
        val startDay = FinancialCalculator.startOfDayMillis(startDateMillis)
        val maturityDay = FinancialCalculator.startOfDayMillis(maturityDateMillis)

        val daysRemaining = TimeUnit.MILLISECONDS.toDays(maturityDay - today).toInt()
        val isMatured = maturityDay <= today
        val totalSpan = (maturityDay - startDay).coerceAtLeast(0L)
        val progress = when {
            isMatured -> 1f
            totalSpan <= 0L -> 0f
            today <= startDay -> 0f
            else -> ((today - startDay).toDouble() / totalSpan.toDouble()).toFloat().coerceIn(0f, 1f)
        }

        return MaturityTimelineInfo(
            hasMaturityDate = true,
            daysRemaining = daysRemaining,
            isMatured = isMatured,
            elapsedProgress = progress
        )
    }

    fun isPaidThisMonth(
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val currentMonthKey = BanglaFormatters.monthKey(nowMillis)
        return transactions.any {
            !it.deleted && it.txType == TransactionType.DEPOSIT &&
                (it.installmentMonthKey == currentMonthKey ||
                    BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonthKey)
        }
    }

    fun needsAccountAttention(
        account: AccountEntity,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (account.deleted || account.status == AccountStatus.CLOSED) return false
        val startToday = FinancialCalculator.startOfDayMillis(nowMillis)
        val isDpsOverdue = account.accountType == AccountType.DPS &&
            FinancialCalculator.isDpsOverdueThisMonth(account, transactions, nowMillis)
        val isFdrMatured = account.accountType == AccountType.FDR &&
            account.maturityDateMillis > 0L &&
            FinancialCalculator.startOfDayMillis(account.maturityDateMillis) <= startToday
        val bal = FinancialCalculator.calculateAccountPrincipalOrBalance(account, transactions)
        return isDpsOverdue || isFdrMatured || bal < 0.0
    }

    fun computeFilteredAccountsSummary(
        accounts: List<AccountEntity>,
        txByAccount: Map<String, List<TransactionEntity>>,
        nowMillis: Long = System.currentTimeMillis()
    ): FilteredAccountsSummary {
        var total = 0.0
        var attention = 0
        for (acc in accounts) {
            val accTx = txByAccount[acc.id].orEmpty()
            total += FinancialCalculator.calculateAccountPrincipalOrBalance(acc, accTx)
            if (needsAccountAttention(acc, accTx, nowMillis)) {
                attention += 1
            }
        }
        return FilteredAccountsSummary(
            count = accounts.size,
            totalBalance = total,
            attentionCount = attention
        )
    }

    fun buildAccountStatementText(
        account: AccountEntity,
        transactions: List<TransactionEntity>,
        isBangla: Boolean,
        maskBalances: Boolean = false
    ): String {
        val sb = StringBuilder()
        val routing = BangladeshBankCatalog.resolveRoutingInfo(account.bankName, account.branch)
        val holderStr = when (account.accountHolder) {
            AccountHolder.SELF -> if (isBangla) "নিজে" else "Self"
            AccountHolder.SPOUSE -> if (isBangla) "স্বামী/স্ত্রী" else "Spouse"
            AccountHolder.CHILD -> if (isBangla) "সন্তান" else "Child"
            AccountHolder.OTHER -> if (isBangla) "অন্যান্য" else "Other"
        }
        val typeStr = when (account.accountType) {
            AccountType.DPS -> "DPS"
            AccountType.FDR -> "FDR"
            AccountType.SAVINGS -> if (isBangla) "সঞ্চয়ী" else "Savings"
            AccountType.CURRENT -> if (isBangla) "চলতি" else "Current"
        }

        fun money(v: Double): String = BanglaFormatters.formatTakaMaybeMasked(v, isBangla, maskBalances)

        sb.appendLine(if (isBangla) "=== Bank Tracker — অ্যাকাউন্ট বিবরণী ===" else "=== Bank Tracker — Account Statement ===")
        sb.appendLine("${account.bankName}${if (account.branch.isNotBlank()) " (${account.branch})" else ""}")
        sb.appendLine("${account.nickname} • $typeStr • $holderStr")
        sb.appendLine(
            (if (isBangla) "অ্যাকাউন্ট নম্বর: " else "Account No: ") +
                "•••• ${BanglaFormatters.toLocalizedDigits(account.maskedLast4(), isBangla)}"
        )
        if (routing.exactRoutingNumber != null) {
            sb.appendLine(
                (if (isBangla) "রাউটিং নম্বর: " else "Routing No: ") +
                    BanglaFormatters.toLocalizedDigits(routing.exactRoutingNumber, isBangla)
            )
        }
        sb.appendLine(
            (if (isBangla) "সুদের হার: " else "Interest Rate: ") +
                "${BanglaFormatters.formatPercent(account.interestRate, isBangla)}%"
        )
        if (account.nomineeName.isNotBlank()) {
            sb.appendLine((if (isBangla) "নমিনি: " else "Nominee: ") + account.nomineeName)
        }
        sb.appendLine(
            (if (isBangla) "শুরু: " else "Start: ") + BanglaFormatters.formatDate(account.startDateMillis, isBangla) +
                if (account.maturityDateMillis > 0L) {
                    (if (isBangla) " | মেয়াদপূর্তি: " else " | Maturity: ") +
                        BanglaFormatters.formatDate(account.maturityDateMillis, isBangla)
                } else ""
        )
        sb.appendLine()

        when (account.accountType) {
            AccountType.DPS -> {
                val dps = FinancialCalculator.calculateDps(account, transactions)
                sb.appendLine((if (isBangla) "মাসিক কিস্তি: " else "Monthly Installment: ") + money(dps.monthlyInstallment))
                sb.appendLine(
                    (if (isBangla) "কিস্তি অগ্রগতি: " else "Installments: ") +
                        "${BanglaFormatters.formatInt(dps.paidInstallments, isBangla)}/${BanglaFormatters.formatInt(dps.tenureMonths, isBangla)}"
                )
                sb.appendLine((if (isBangla) "বর্তমান জমা: " else "Deposited So Far: ") + money(dps.actualDeposited))
                sb.appendLine((if (isBangla) "প্রত্যাশিত মুনাফা: " else "Expected Profit: ") + money(dps.expectedProfit))
                sb.appendLine((if (isBangla) "মেয়াদপূর্তিতে প্রাপ্য: " else "Maturity Receivable: ") + money(dps.maturityReceivable))
            }
            AccountType.FDR -> {
                val fdr = FinancialCalculator.calculateFdr(account)
                sb.appendLine((if (isBangla) "মূলধন: " else "Principal: ") + money(fdr.principal))
                sb.appendLine((if (isBangla) "মোট সুদ: " else "Gross Interest: ") + money(fdr.grossInterest))
                sb.appendLine((if (isBangla) "উৎসে কর ও আবগারি শুল্ক: " else "Tax & Excise Duty: ") + money(fdr.taxAndExciseDeduction))
                sb.appendLine((if (isBangla) "নিট মুনাফা: " else "Net Profit: ") + money(fdr.netProfit))
                sb.appendLine((if (isBangla) "মেয়াদপূর্তিতে নিট প্রাপ্য: " else "Net Maturity: ") + money(fdr.netMaturityReceivable))
            }
            AccountType.SAVINGS, AccountType.CURRENT -> {
                val bal = FinancialCalculator.calculateLedgerBalance(transactions)
                sb.appendLine((if (isBangla) "বর্তমান ব্যালেন্স: " else "Current Balance: ") + money(bal))
            }
        }

        val recentTx = transactions.filter { !it.deleted }.sortedByDescending { it.transactionDateMillis }.take(10)
        if (recentTx.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(if (isBangla) "সাম্প্রতিক লেনদেন (সর্বোচ্চ ১০টি):" else "Recent Transactions (up to 10):")
            recentTx.forEach { tx ->
                val sign = if (tx.txType == TransactionType.DEPOSIT) "+" else "-"
                val date = BanglaFormatters.formatDate(tx.transactionDateMillis, isBangla)
                val note = if (tx.notes.isNotBlank()) " — ${tx.notes}" else ""
                sb.appendLine("• $date | $sign${money(tx.amount)}$note")
            }
        }
        return sb.toString().trim()
    }
}
