package com.example.util

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionType

data class ParsedSmsDraft(
    val rawText: String,
    val amount: Double?,
    val transactionType: TransactionType,
    val last4Digits: String?,
    val matchedAccount: AccountEntity?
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
