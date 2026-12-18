package com.example.util

import android.content.Context
import com.example.data.directory.CustomBranchRecord
import com.example.data.local.AccountEntity
import com.example.data.local.FamilyVaultItemEntity
import com.example.data.local.TransactionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class BankTrackerBackupPayload(
    val version: Int = 3,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val accounts: List<AccountEntity>,
    val transactions: List<TransactionEntity>,
    val customBranches: List<CustomBranchRecord> = emptyList(),
    val vaultItems: List<FamilyVaultItemEntity> = emptyList()
)

object BackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Writes Excel-compatible CSV encoded in UTF-8 with BOM (\uFEFF) so Bangla text opens cleanly in Excel.
     */
    fun writeUtf8BomCsv(
        outputStream: OutputStream,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>
    ) {
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        outputStream.write(utf8Bom)

        val sb = StringBuilder()
        sb.appendLine("RECORD_TYPE,ID,ACCOUNT_ID,BANK_NAME,BRANCH,ACCOUNT_TYPE,NICKNAME,ACCOUNT_NUMBER,HOLDER,NOMINEE,INTEREST_RATE,MONTHLY_INSTALLMENT,TENURE_MONTHS,PRINCIPAL_AMOUNT,TAX_EXCISE_RATE,TX_TYPE,AMOUNT,DATE_ISO,NOTES")

        for (a in accounts.filter { !it.deleted }) {
            sb.appendLine(
                listOf(
                    "ACCOUNT",
                    a.id,
                    a.id,
                    a.bankName,
                    a.branch,
                    a.accountType.name,
                    a.nickname,
                    a.last4Digits,
                    a.accountHolder.name,
                    a.nomineeName,
                    a.interestRate.toString(),
                    a.monthlyInstallment.toString(),
                    a.tenureMonths.toString(),
                    a.principalAmount.toString(),
                    a.taxExciseRate.toString(),
                    "",
                    "",
                    BanglaFormatters.formatDate(a.startDateMillis, isBangla = false),
                    a.notes
                ).joinToString(",") { csvEscape(it) }
            )
        }

        for (t in transactions.filter { !it.deleted }) {
            sb.appendLine(
                listOf(
                    "TRANSACTION",
                    t.id,
                    t.accountId,
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    t.txType.name,
                    t.amount.toString(),
                    BanglaFormatters.formatDate(t.transactionDateMillis, isBangla = false),
                    t.notes
                ).joinToString(",") { csvEscape(it) }
            )
        }

        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun writeJsonBackup(
        outputStream: OutputStream,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        customBranches: List<CustomBranchRecord> = emptyList(),
        vaultItems: List<FamilyVaultItemEntity> = emptyList()
    ) {
        val payload = BankTrackerBackupPayload(
            accounts = accounts.filter { !it.deleted },
            transactions = transactions.filter { !it.deleted },
            customBranches = customBranches,
            vaultItems = vaultItems.filter { !it.deleted }
        )
        val encoded = json.encodeToString(payload)
        outputStream.write(encoded.toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun readJsonBackup(inputStream: InputStream): BankTrackerBackupPayload {
        val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return json.decodeFromString<BankTrackerBackupPayload>(raw)
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
