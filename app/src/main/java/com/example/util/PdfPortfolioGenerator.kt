package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.maskedLast4
import java.io.File
import java.io.OutputStream

/**
 * Generates an Executive Emerald & Gold A4 PDF Portfolio & Nominee Statement
 * using native Android PdfDocument + StaticLayout with bundled Noto Sans Bengali font.
 */
object PdfPortfolioGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val FOOTER_RESERVED = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt() // 523

    private data class PreparedAccountRow(
        val col1: StaticLayout,
        val col2: StaticLayout,
        val col3: StaticLayout,
        val col4: StaticLayout,
        val rowHeight: Float
    )

    fun writePortfolioPdf(
        context: Context,
        outputStream: OutputStream,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        isBangla: Boolean,
        holderFilter: AccountHolder? = null
    ) {
        val document = PdfDocument()
        val typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
        }.getOrNull() ?: Typeface.DEFAULT

        val styles = PdfReportStyles(typeface)
        val report = ReportsAnalytics.buildFilteredReport(
            accounts = accounts,
            transactions = transactions,
            selectedHolder = holderFilter,
            cashflowMonths = 6,
            isBangla = isBangla
        )
        val txByAccount = report.filteredTransactions.groupBy { it.accountId }

        val colWidths = intArrayOf(178, 108, 118, 107) // sum 511 + gaps = 523
        val headerRow = buildTableHeaderRow(styles, colWidths, isBangla)

        val preparedRows = report.filteredAccounts.map { acc ->
            buildAccountRow(context, acc, txByAccount[acc.id].orEmpty(), styles, colWidths, isBangla)
        }

        // First-page overhead before account table starts
        val firstPageTopContentHeight = 84f + 16f + 68f + 14f + measureBankSectionHeight(report.summary.bankBreakdown) + 28f
        val maxBodyY = PAGE_HEIGHT - FOOTER_RESERVED

        // Paginate cleanly so we know totalPages upfront for "Page X of Y"
        val pagesOfRows = mutableListOf<List<PreparedAccountRow>>()
        if (preparedRows.isEmpty()) {
            pagesOfRows.add(emptyList())
        } else {
            var idx = 0
            var isFirst = true
            while (idx < preparedRows.size) {
                var yCursor = if (isFirst) {
                    firstPageTopContentHeight + headerRow.rowHeight + 6f
                } else {
                    48f + headerRow.rowHeight + 8f
                }
                val pageRows = mutableListOf<PreparedAccountRow>()
                while (idx < preparedRows.size) {
                    val row = preparedRows[idx]
                    if (pageRows.isNotEmpty() && yCursor + row.rowHeight > maxBodyY) {
                        break
                    }
                    pageRows.add(row)
                    yCursor += row.rowHeight
                    idx++
                }
                pagesOfRows.add(pageRows)
                isFirst = false
            }
        }

        val totalPages = pagesOfRows.size.coerceAtLeast(1)
        val dateStr = BanglaFormatters.formatDate(System.currentTimeMillis(), isBangla)
        val scopeLabel = holderLabel(context, holderFilter, isBangla)

        pagesOfRows.forEachIndexed { pageIndex, pageRows ->
            val pageNumber = pageIndex + 1
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            val canvas = page.canvas

            var y = if (pageIndex == 0) {
                drawFirstPageHeaderAndKpis(
                    context = context,
                    canvas = canvas,
                    styles = styles,
                    report = report,
                    dateStr = dateStr,
                    scopeLabel = scopeLabel,
                    isBangla = isBangla
                )
            } else {
                drawContinuationHeader(context, canvas, styles, scopeLabel, dateStr, isBangla)
            }

            // Accounts & Nominee Table Section
            val tableSectionTitle = if (isBangla) "অ্যাকাউন্ট ও নমিনি স্টেটমেন্ট" else "Accounts & Nominee Statement"
            y += drawStaticText(canvas, tableSectionTitle, styles.sectionTitle, MARGIN, y, CONTENT_WIDTH) + 6f

            if (report.filteredAccounts.isEmpty()) {
                drawStaticText(
                    canvas,
                    context.getString(R.string.accounts_no_results),
                    styles.body,
                    MARGIN,
                    y,
                    CONTENT_WIDTH
                )
            } else {
                y = drawTableRow(
                    canvas = canvas,
                    row = headerRow,
                    y = y,
                    colWidths = colWidths,
                    bgPaint = styles.tableHeaderBgPaint,
                    styles = styles
                )
                pageRows.forEachIndexed { rowIdx, row ->
                    val bg = if (rowIdx % 2 == 1) styles.zebraBgPaint else null
                    y = drawTableRow(
                        canvas = canvas,
                        row = row,
                        y = y,
                        colWidths = colWidths,
                        bgPaint = bg,
                        styles = styles
                    )
                }
            }

            drawFooter(canvas, styles, pageNumber, totalPages, isBangla)
            document.finishPage(page)
        }

        document.writeTo(outputStream)
        document.close()
    }

    fun generateShareablePdfUri(
        context: Context,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        isBangla: Boolean,
        holderFilter: AccountHolder? = null
    ): Uri {
        val dir = File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
        }
        val file = File(dir, "bank_tracker_portfolio.pdf")
        file.outputStream().use { out ->
            writePortfolioPdf(context, out, accounts, transactions, isBangla, holderFilter)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun drawFirstPageHeaderAndKpis(
        context: Context,
        canvas: Canvas,
        styles: PdfReportStyles,
        report: FilteredReportsBundle,
        dateStr: String,
        scopeLabel: String,
        isBangla: Boolean
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, styles.emeraldHeaderPaint)
        canvas.drawLine(0f, 84f, PAGE_WIDTH.toFloat(), 84f, styles.goldAccentLinePaint)

        val title = context.getString(R.string.reports_pdf_title)
        drawStaticText(canvas, title, styles.headerTitle, MARGIN, 18f, CONTENT_WIDTH)
        val sub = if (isBangla) {
            "তারিখ: $dateStr  •  আওতা: $scopeLabel"
        } else {
            "Generated: $dateStr  •  Scope: $scopeLabel"
        }
        drawStaticText(canvas, sub, styles.headerSub, MARGIN, 48f, CONTENT_WIDTH)

        var y = 100f

        // 4 KPI Cards across 523pt
        val gap = 8f
        val boxW = (CONTENT_WIDTH - gap * 3) / 4f
        val boxH = 60f
        val kpis = listOf(
            Triple(
                if (isBangla) "মোট সঞ্চয়" else "Total Savings",
                BanglaFormatters.formatTaka(report.summary.totalSavings, isBangla),
                "${BanglaFormatters.formatInt(report.summary.activeAccountCount, isBangla)} ${if (isBangla) "অ্যাকাউন্ট" else "accounts"}"
            ),
            Triple(
                if (isBangla) "প্রত্যাশিত মুনাফা" else "Expected Profit",
                BanglaFormatters.formatTaka(report.summary.totalExpectedProfit, isBangla),
                if (isBangla) {
                    "গড় হার ${BanglaFormatters.formatPercent(report.summary.weightedAverageNominalRate, true)}%"
                } else {
                    "Avg ${BanglaFormatters.formatPercent(report.summary.weightedAverageNominalRate, false)}%"
                }
            ),
            Triple(
                if (isBangla) "বার্ষিক কর ও শুল্ক" else "Est. Tax + Duty/yr",
                BanglaFormatters.formatTaka(report.taxAndRisk.estimatedTotalAnnualDeduction, isBangla),
                if (isBangla) {
                    "আবগারি ${BanglaFormatters.formatTaka(report.taxAndRisk.estimatedAnnualBdExciseDuty, true)}"
                } else {
                    "Excise ${BanglaFormatters.formatTaka(report.taxAndRisk.estimatedAnnualBdExciseDuty, false)}"
                }
            ),
            Triple(
                if (isBangla) "নমিনি সম্পূর্ণতা" else "Nominee Health",
                "${BanglaFormatters.formatInt(report.taxAndRisk.nomineeCompletedCount, isBangla)} / ${
                    BanglaFormatters.formatInt(report.taxAndRisk.totalActiveAccounts, isBangla)
                }",
                "${BanglaFormatters.formatPercent(report.taxAndRisk.nomineeCompletionPercent, isBangla)}%"
            )
        )

        kpis.forEachIndexed { idx, (label, value, hint) ->
            val x = MARGIN + idx * (boxW + gap)
            val rect = RectF(x, y, x + boxW, y + boxH)
            canvas.drawRoundRect(
                rect,
                8f,
                8f,
                if (idx == 1) styles.goldBoxBgPaint else styles.kpiBoxBgPaint
            )
            canvas.drawRoundRect(
                rect,
                8f,
                8f,
                if (idx == 1) styles.goldBorderPaint else styles.kpiBorderPaint
            )
            val innerW = (boxW - 14f).toInt()
            drawStaticText(canvas, label, styles.kpiLabel, x + 7f, y + 7f, innerW)
            drawStaticText(canvas, value, styles.kpiValue, x + 7f, y + 23f, innerW)
            drawStaticText(canvas, hint, styles.kpiHint, x + 7f, y + 43f, innerW)
        }
        y += boxH + 14f

        // Bank Allocation Bars (top 5 banks)
        val topBanks = report.summary.bankBreakdown.entries.take(5)
        if (topBanks.isNotEmpty() && report.summary.totalSavings > 0.0) {
            val allocTitle = if (isBangla) "ব্যাংক ভিত্তিক সঞ্চয় বিভাজন" else "Bank Allocation Summary"
            y += drawStaticText(canvas, allocTitle, styles.sectionTitle, MARGIN, y, CONTENT_WIDTH) + 6f
            val totalBankVal = report.summary.bankBreakdown.values.sum().coerceAtLeast(1.0)
            for ((bankName, amount) in topBanks) {
                val pct = (amount / totalBankVal).toFloat().coerceIn(0f, 1f)
                val pctStr = "${BanglaFormatters.formatPercent((pct * 100f).toDouble(), isBangla)}%"
                val labelText = "$bankName — ${BanglaFormatters.formatTaka(amount, isBangla)} ($pctStr)"
                y += drawStaticText(canvas, labelText, styles.smallBody, MARGIN, y, CONTENT_WIDTH) + 2f
                val trackRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + 6f)
                canvas.drawRoundRect(trackRect, 3f, 3f, styles.barTrackPaint)
                val fillRect = RectF(MARGIN, y, MARGIN + (CONTENT_WIDTH * pct).coerceAtLeast(4f), y + 6f)
                canvas.drawRoundRect(fillRect, 3f, 3f, styles.emeraldHeaderPaint)
                y += 11f
            }
            y += 6f
        }
        return y
    }

    private fun drawContinuationHeader(
        context: Context,
        canvas: Canvas,
        styles: PdfReportStyles,
        scopeLabel: String,
        dateStr: String,
        isBangla: Boolean
    ): Float {
        val text = "${context.getString(R.string.app_name)} • $scopeLabel • $dateStr"
        drawStaticText(canvas, text, styles.kpiHint, MARGIN, 18f, CONTENT_WIDTH)
        canvas.drawLine(MARGIN, 34f, PAGE_WIDTH - MARGIN, 34f, styles.goldAccentLinePaint)
        return 42f
    }

    private fun measureBankSectionHeight(bankBreakdown: Map<String, Double>): Float {
        val count = bankBreakdown.size.coerceAtMost(5)
        return if (count == 0) 0f else 22f + count * 25f
    }

    private fun buildTableHeaderRow(
        styles: PdfReportStyles,
        colWidths: IntArray,
        isBangla: Boolean
    ): PreparedAccountRow {
        val h1 = buildStaticLayout(if (isBangla) "ব্যাংক ও অ্যাকাউন্ট" else "Bank & Account", styles.tableHeaderText, colWidths[0])
        val h2 = buildStaticLayout(if (isBangla) "সদস্য ও নমিনি" else "Holder & Nominee", styles.tableHeaderText, colWidths[1])
        val h3 = buildStaticLayout(if (isBangla) "স্থিতি ও মুনাফা" else "Balance & Profit", styles.tableHeaderText, colWidths[2])
        val h4 = buildStaticLayout(if (isBangla) "কর/শুল্ক ও মেয়াদ" else "Tax/Duty & Maturity", styles.tableHeaderText, colWidths[3])
        val maxH = maxOf(h1.height, h2.height, h3.height, h4.height) + 12f
        return PreparedAccountRow(h1, h2, h3, h4, maxH)
    }

    private fun buildAccountRow(
        context: Context,
        acc: AccountEntity,
        accTx: List<TransactionEntity>,
        styles: PdfReportStyles,
        colWidths: IntArray,
        isBangla: Boolean
    ): PreparedAccountRow {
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
        val routingInfo = BangladeshBankCatalog.resolveRoutingInfo(acc.bankName, acc.branch)
        val routingTag = when {
            routingInfo.exactRoutingNumber != null ->
                if (isBangla) "রাউটিং: ${BanglaFormatters.toLocalizedDigits(routingInfo.exactRoutingNumber, true)}"
                else "Routing: ${routingInfo.exactRoutingNumber}"
            routingInfo.bankPrefix != null ->
                if (isBangla) "কোড: ${BanglaFormatters.toLocalizedDigits(routingInfo.bankPrefix, true)}"
                else "Code: ${routingInfo.bankPrefix}"
            else -> ""
        }
        val col1Text = buildString {
            append("${acc.bankName} ($typeLabel)\n")
            append("${acc.nickname} • •••• ${BanglaFormatters.toLocalizedDigits(acc.maskedLast4(), isBangla)}")
            if (acc.branch.isNotBlank()) append("\n${acc.branch}")
            if (routingTag.isNotBlank()) append(" • $routingTag")
        }

        val nominee = acc.nomineeName.ifBlank { if (isBangla) "নমিনি নেই!" else "Missing!" }
        val col2Text = "$holderLabel\n${if (isBangla) "নমিনি" else "Nom"}: $nominee"

        val col3Text = buildString {
            append(BanglaFormatters.formatTaka(bal, isBangla))
            append("\n+${BanglaFormatters.formatTaka(profit, isBangla)}")
            append("\n${BanglaFormatters.formatPercent(acc.interestRate, isBangla)}%")
        }

        val matDate = if (acc.maturityDateMillis > 0L) {
            BanglaFormatters.formatShortDate(acc.maturityDateMillis, isBangla)
        } else {
            "—"
        }
        val annualExcise = FinancialCalculator.calculateBangladeshExciseDuty(bal.coerceAtLeast(0.0))
        val col4Text = buildString {
            append(if (isBangla) "মেয়াদ: $matDate" else "Mat: $matDate")
            append("\n")
            append(
                if (isBangla) "শুল্ক: ${BanglaFormatters.formatTaka(annualExcise, true)}/ব."
                else "Duty: ${BanglaFormatters.formatTaka(annualExcise, false)}/yr"
            )
            append("\n")
            append(
                if (isBangla) "কর: ${BanglaFormatters.formatPercent(acc.taxExciseRate, true)}%"
                else "Tax: ${BanglaFormatters.formatPercent(acc.taxExciseRate, false)}%"
            )
        }

        val l1 = buildStaticLayout(col1Text, styles.smallBody, colWidths[0])
        val l2 = buildStaticLayout(col2Text, if (acc.nomineeName.isBlank()) styles.warnBody else styles.smallBody, colWidths[1])
        val l3 = buildStaticLayout(col3Text, styles.smallBoldBody, colWidths[2])
        val l4 = buildStaticLayout(col4Text, styles.smallBody, colWidths[3])
        val maxH = maxOf(l1.height, l2.height, l3.height, l4.height) + 12f
        return PreparedAccountRow(l1, l2, l3, l4, maxH)
    }

    private fun drawTableRow(
        canvas: Canvas,
        row: PreparedAccountRow,
        y: Float,
        colWidths: IntArray,
        bgPaint: Paint?,
        styles: PdfReportStyles
    ): Float {
        if (bgPaint != null) {
            canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + row.rowHeight, bgPaint)
        }
        var x = MARGIN + 4f
        val layouts = listOf(row.col1, row.col2, row.col3, row.col4)
        layouts.forEachIndexed { idx, layout ->
            drawLayout(canvas, layout, x, y + 6f)
            x += colWidths[idx] + 3f
        }
        val bottomY = y + row.rowHeight
        canvas.drawLine(MARGIN, bottomY, MARGIN + CONTENT_WIDTH, bottomY, styles.dividerPaint)
        return bottomY
    }

    private fun drawFooter(
        canvas: Canvas,
        styles: PdfReportStyles,
        pageNumber: Int,
        totalPages: Int,
        isBangla: Boolean
    ) {
        val footerY = PAGE_HEIGHT - 22f
        canvas.drawLine(MARGIN, footerY - 6f, PAGE_WIDTH - MARGIN, footerY - 6f, styles.dividerPaint)
        val privacyText = if (isBangla) {
            "নিরাপত্তার স্বার্থে অ্যাকাউন্ট নম্বর আংশিক মাস্ক করা • পৃষ্ঠা ${
                BanglaFormatters.formatInt(pageNumber, true)
            } / ${BanglaFormatters.formatInt(totalPages, true)}"
        } else {
            "Account numbers masked for privacy • Page $pageNumber of $totalPages"
        }
        drawStaticText(canvas, privacyText, styles.kpiHint, MARGIN, footerY, CONTENT_WIDTH)
    }

    private fun holderLabel(
        context: Context,
        holder: AccountHolder?,
        isBangla: Boolean
    ): String = when (holder) {
        null -> if (isBangla) "সকল সদস্য" else "All Members"
        AccountHolder.SELF -> context.getString(R.string.holder_self)
        AccountHolder.SPOUSE -> context.getString(R.string.holder_spouse)
        AccountHolder.CHILD -> context.getString(R.string.holder_child)
        AccountHolder.OTHER -> context.getString(R.string.holder_other)
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.05f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float): Float {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Float {
        val layout = buildStaticLayout(text, paint, width)
        return drawLayout(canvas, layout, x, y)
    }
}
