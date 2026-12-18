package com.example.util

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType

data class ParsedSmsDraft(
    val rawText: String,
    val amount: Double?,
    val transactionType: TransactionType,
    val last4Digits: String?,
    val matchedAccount: AccountEntity?
)

data class BatchSmsItem(
    val index: Int,
    val draft: ParsedSmsDraft,
    val isPossibleDuplicate: Boolean = false
)

/**
 * Zero-Permission Bank SMS Parser.
 * Parses pasted or ACTION_SEND shared SMS text locally without READ_SMS or RECEIVE_SMS permissions.
 */
object BankSmsParser {

    private val amountRegexPrimary = Regex(
        """(?:BDT|Tk\.?|TK|Taka|৳|টাকা|টঃ)[:\-\s]*([0-9০-৯,]+(?:\.[0-9০-৯]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val amountRegexSecondary = Regex(
        """([0-9০-৯,]+(?:\.[0-9০-৯]{1,2})?)\s*(?:BDT|Tk\.?|TK|Taka|৳|টাকা|টঃ)""",
        RegexOption.IGNORE_CASE
    )
    private val accountTokenRegexPrimary = Regex(
        """(?:A/C|Acc(?:ount)?|AC|Card|Acct|হিসাব|একাউন্ট|অ্যাকাউন্ট)[^0-9০-৯A-Za-z\n]{0,20}([*xX#\-0-9০-৯]{4,32})""",
        RegexOption.IGNORE_CASE
    )
    private val accountTokenRegexFallback = Regex(
        """[*xX]{2,}([*xX\-0-9০-৯]{4,16})"""
    )

    private val creditKeywords = listOf(
        "credited", "credit", "deposited", "deposit", "received", "cr.", " cr ", "জমা", "প্রাপ্ত"
    )
    private val debitKeywords = listOf(
        "debited", "debit", "withdrawn", "withdraw", "deducted", "paid", "purchase", "dr.", " dr ", "উত্তোলন", "খরচ"
    )

    fun looksLikeBankSms(text: String): Boolean {
        val clean = text.trim()
        if (clean.length < 10) return false
        val normalized = BanglaFormatters.toAsciiDigits(clean)
        val hasAmount = amountRegexPrimary.containsMatchIn(normalized) || amountRegexSecondary.containsMatchIn(normalized)
        val lower = normalized.lowercase()
        val hasKeyword = creditKeywords.any { lower.contains(it) } ||
            debitKeywords.any { lower.contains(it) } ||
            lower.contains("a/c") || lower.contains("ac ") || lower.contains("account") || lower.contains("হিসাব")
        return hasAmount && hasKeyword
    }

    fun parseBatch(
        multiSmsText: String,
        accounts: List<AccountEntity>,
        existingTransactions: List<TransactionEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<BatchSmsItem> {
        val trimmed = multiSmsText.trim()
        if (trimmed.isBlank()) return emptyList()

        val rawBlocks = trimmed
            .split(Regex("""(?:\r?\n\s*---+\s*\r?\n|\r?\n\s*\r?\n+)"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val finalBlocks = if (rawBlocks.size == 1 && rawBlocks[0].lines().size > 1) {
            val lineChunks = rawBlocks[0].lines().map { it.trim() }.filter { it.isNotBlank() }
            val multiLineWithAmounts = lineChunks.count { line ->
                val norm = BanglaFormatters.toAsciiDigits(line)
                amountRegexPrimary.containsMatchIn(norm) || amountRegexSecondary.containsMatchIn(norm)
            }
            if (multiLineWithAmounts >= 2) lineChunks else rawBlocks
        } else {
            rawBlocks
        }

        val activeTx = existingTransactions.filter { !it.deleted }
        val dayWindowMs = 86_400_000L

        return finalBlocks
            .mapIndexedNotNull { idx, block ->
                val draft = parse(block, accounts)
                if (draft.amount == null || draft.amount <= 0.0) {
                    null
                } else {
                    val isDuplicate = draft.matchedAccount != null && activeTx.any { tx ->
                        tx.accountId == draft.matchedAccount.id &&
                            tx.txType == draft.transactionType &&
                            kotlin.math.abs(tx.amount - draft.amount) < 0.5 &&
                            kotlin.math.abs(nowMillis - tx.transactionDateMillis) <= dayWindowMs
                    }
                    BatchSmsItem(
                        index = idx,
                        draft = draft,
                        isPossibleDuplicate = isDuplicate
                    )
                }
            }
    }

    fun parse(smsText: String, accounts: List<AccountEntity>): ParsedSmsDraft {
        val normalized = BanglaFormatters.toAsciiDigits(smsText)

        val amountStr = amountRegexPrimary.find(normalized)?.groupValues?.getOrNull(1)
            ?: amountRegexSecondary.find(normalized)?.groupValues?.getOrNull(1)
        val amount = amountStr?.replace(",", "")?.toDoubleOrNull()

        val rawToken = accountTokenRegexPrimary.find(normalized)?.groupValues?.getOrNull(1)
            ?: accountTokenRegexFallback.find(normalized)?.groupValues?.getOrNull(1)
        val last4 = rawToken
            ?.filter { it.isDigit() }
            ?.takeIf { it.length >= 4 }
            ?.takeLast(4)

        val lower = normalized.lowercase()
        val hasDebit = debitKeywords.any { lower.contains(it) }
        val hasCredit = creditKeywords.any { lower.contains(it) }
        val txType = when {
            hasDebit && !hasCredit -> TransactionType.WITHDRAWAL
            hasCredit && !hasDebit -> TransactionType.DEPOSIT
            hasDebit -> TransactionType.WITHDRAWAL
            else -> TransactionType.DEPOSIT
        }

        val activeAccounts = accounts.filter { !it.deleted }
        val matched = if (!last4.isNullOrBlank()) {
            activeAccounts.firstOrNull {
                it.last4Digits == last4 || BanglaFormatters.maskedLast4(it.last4Digits) == last4
            }
        } else {
            val matchedBanks = BangladeshBankCatalog.scheduledBanks.filter { bank ->
                lower.contains(bank.nameEn.lowercase()) ||
                    lower.contains(bank.nameBn.lowercase()) ||
                    bank.aliases.any { alias -> alias.length >= 3 && lower.contains(alias.lowercase()) }
            }
            if (matchedBanks.size == 1) {
                val targetBank = matchedBanks.first()
                val candidates = activeAccounts.filter { acc ->
                    BangladeshBankCatalog.findBank(acc.bankName)?.id == targetBank.id
                }
                candidates.singleOrNull()
            } else {
                null
            }
        }

        return ParsedSmsDraft(
            rawText = smsText,
            amount = amount,
            transactionType = txType,
            last4Digits = last4,
            matchedAccount = matched
        )
    }
}
