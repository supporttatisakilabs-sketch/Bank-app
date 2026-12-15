package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import java.io.File
import java.io.OutputStream

/**
 * Generates an A4 PDF Portfolio & Nominee Summary using native Android PdfDocument + StaticLayout
 * with the locally bundled Noto Sans Bengali font.
 */
object PdfPortfolioGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40

    fun writePortfolioPdf(
        context: Context,
        outputStream: OutputStream,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        isBangla: Boolean
    ) {
        val document = PdfDocument()
        val typeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.WHITE
            textSize = 18f
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.parseColor("#FFF1C7")
            textSize = 11f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.parseColor("#0B6E4F")
            textSize = 13f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.parseColor("#1A1F1D")
            textSize = 10.5f
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.parseColor("#1A1F1D")
            textSize = 10.5f
        }

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0B6E4F") }
        val goldLinePaint = Paint().apply {
            color = Color.parseColor("#C99700")
            strokeWidth = 2.5f
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#D5E3DC")
            strokeWidth = 1f
        }

        val summary = FinancialCalculator.buildPortfolioSummary(accounts, transactions)
        val txByAccount = transactions.filter { !it.deleted }.groupBy { it.accountId }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        // Header banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, headerBgPaint)
        canvas.drawLine(0f, 88f, PAGE_WIDTH.toFloat(), 88f, goldLinePaint)

        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val headerTitle = context.getString(R.string.reports_pdf_title)
        drawStaticText(canvas, headerTitle, titlePaint, MARGIN.toFloat(), 20f, contentWidth)
        val dateStr = BanglaFormatters.formatDate(System.currentTimeMillis(), isBangla)
        drawStaticText(canvas, dateStr, subtitlePaint, MARGIN.toFloat(), 54f, contentWidth)

        var y = 108f

        // Portfolio Summary Block
        val summaryTitle = if (isBangla) "পোর্টফোলিও সারাংশ" else "Portfolio Summary"
        y += drawStaticText(canvas, summaryTitle, sectionPaint, MARGIN.toFloat(), y, contentWidth) + 6f

        val totalSavingsLine = "${context.getString(R.string.home_total_savings)}: ${
            BanglaFormatters.formatTaka(summary.totalSavings, isBangla)
        }"
        val expectedProfitLine = "${context.getString(R.string.home_expected_profit)}: ${
            BanglaFormatters.formatTaka(summary.totalExpectedProfit, isBangla)
        }"
        val activeCountLine = context.getString(
            R.string.home_active_accounts,
            BanglaFormatters.formatInt(summary.activeAccountCount, isBangla)
        )
        y += drawStaticText(canvas, "$totalSavingsLine   |   $expectedProfitLine", boldBodyPaint, MARGIN.toFloat(), y, contentWidth) + 4f
        y += drawStaticText(canvas, activeCountLine, bodyPaint, MARGIN.toFloat(), y, contentWidth) + 12f
        canvas.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, dividerPaint)
        y += 14f

        // Accounts & Nominee Summary
        val nomineeSectionTitle = if (isBangla) "অ্যাকাউন্ট ও নমিনি বিবরণ" else "Accounts & Nominee Summary"
        y += drawStaticText(canvas, nomineeSectionTitle, sectionPaint, MARGIN.toFloat(), y, contentWidth) + 8f

        val activeAccounts = accounts.filter { !it.deleted }
        for (acc in activeAccounts) {
            val accTx = txByAccount[acc.id].orEmpty()
            val bal = FinancialCalculator.calculateAccountPrincipalOrBalance(acc, accTx)
            val profit = FinancialCalculator.calculateAccountExpectedProfit(acc, accTx)
            val typeLabel = when (acc.accountType) {
                AccountType.DPS -> context.getString(R.string.type_dps)
                AccountType.FDR -> context.getString(R.string.type_fdr)
                AccountType.SAVINGS -> context.getString(R.string.type_savings)
                AccountType.CURRENT -> context.getString(R.string.type_current)
            }
            val holderLabel = when (acc.accountHolder) {
                AccountHolder.SELF -> context.getString(R.string.holder_self)
                AccountHolder.SPOUSE -> context.getString(R.string.holder_spouse)
                AccountHolder.CHILD -> context.getString(R.string.holder_child)
                AccountHolder.OTHER -> context.getString(R.string.holder_other)
            }
            val nominee = acc.nomineeName.ifBlank { if (isBangla) "উল্লেখ নেই" else "Not specified" }
            val matDate = if (acc.maturityDateMillis > 0L) {
                BanglaFormatters.formatDate(acc.maturityDateMillis, isBangla)
            } else {
                "—"
            }

            val line1 = "${acc.bankName} (${acc.branch.ifBlank { "-" }}) • $typeLabel • •••• ${
                BanglaFormatters.toLocalizedDigits(acc.last4Digits, isBangla)
            }"
            val line2 = if (isBangla) {
                "ডাকনাম: ${acc.nickname} | অ্যাকাউন্টধারী: $holderLabel | নমিনি: $nominee"
            } else {
                "Nickname: ${acc.nickname} | Holder: $holderLabel | Nominee: $nominee"
            }
            val line3 = if (isBangla) {
                "বর্তমান/মূলধন: ${BanglaFormatters.formatTaka(bal, true)} | সম্ভাব্য মুনাফা: ${
                    BanglaFormatters.formatTaka(profit, true)
                } | সুদ: ${BanglaFormatters.formatPercent(acc.interestRate, true)}% | মেয়াদপূর্তি: $matDate"
            } else {
                "Balance/Principal: ${BanglaFormatters.formatTaka(bal, false)} | Est. Profit: ${
                    BanglaFormatters.formatTaka(profit, false)
                } | Rate: ${BanglaFormatters.formatPercent(acc.interestRate, false)}% | Maturity: $matDate"
            }

            if (y > PAGE_HEIGHT - 100) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = MARGIN.toFloat()
            }

            y += drawStaticText(canvas, line1, boldBodyPaint, MARGIN.toFloat(), y, contentWidth) + 2f
            y += drawStaticText(canvas, line2, bodyPaint, MARGIN.toFloat(), y, contentWidth) + 2f
            y += drawStaticText(canvas, line3, bodyPaint, MARGIN.toFloat(), y, contentWidth) + 8f
            canvas.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, dividerPaint)
            y += 10f
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    fun generateShareablePdfUri(
        context: Context,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        isBangla: Boolean
    ): Uri {
        val dir = File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
        }
        val file = File(dir, "bank_tracker_portfolio.pdf")
        file.outputStream().use { out ->
            writePortfolioPdf(context, out, accounts, transactions, isBangla)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun drawStaticText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
