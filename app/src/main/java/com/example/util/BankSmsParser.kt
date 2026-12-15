package com.example.util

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
        """(?:BDT|Tk\.?|TK|Taka|৳)\s*([0-9০-৯,]+(?:\.[0-9০-৯]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val amountRegexSecondary = Regex(
        """([0-9০-৯,]+(?:\.[0-9০-৯]{1,2})?)\s*(?:BDT|Tk\.?|TK|Taka|৳)""",
        RegexOption.IGNORE_CASE
    )
    private val last4RegexPrimary = Regex(
        """(?:A/C|Acc(?:ount)?|AC|Card|Acct)[^0-9০-৯\n]{0,16}[*xX#\-]*([0-9০-৯]{4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val last4RegexFallback = Regex(
        """[*xX]{2,}([0-9০-৯]{4})\b"""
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

        val last4 = last4RegexPrimary.find(normalized)?.groupValues?.getOrNull(1)
            ?: last4RegexFallback.find(normalized)?.groupValues?.getOrNull(1)

        val lower = normalized.lowercase()
        val hasDebit = debitKeywords.any { lower.contains(it) }
        val hasCredit = creditKeywords.any { lower.contains(it) }
        val txType = when {
            hasDebit && !hasCredit -> TransactionType.WITHDRAWAL
            hasCredit && !hasDebit -> TransactionType.DEPOSIT
            hasDebit -> TransactionType.WITHDRAWAL
            else -> TransactionType.DEPOSIT
        }

        val matched = if (!last4.isNullOrBlank()) {
            accounts.firstOrNull { !it.deleted && it.last4Digits == last4 }
        } else {
            null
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
