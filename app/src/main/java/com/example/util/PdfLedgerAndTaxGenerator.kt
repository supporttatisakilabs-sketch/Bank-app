package com.example.util

import android.content.Context
import android.graphics.Canvas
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
import com.example.data.local.TransactionType
import java.io.File
import java.io.OutputStream

object PdfLedgerAndTaxGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val FOOTER_RESERVED = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt()

    private data class Prepared4ColRow(
        val c1: StaticLayout,
        val c2: StaticLayout,
        val c3: StaticLayout,
        val c4: StaticLayout,
        val rowHeight: Float
    )

    fun writeFilteredLedgerCsv(
        outputStream: OutputStream,
        result: UnifiedLedgerResult,
        isBangla: Boolean
    ) {
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        outputStream.write(utf8Bom)
        val sb = StringBuilder()
        sb.appendLine("DATE,BANK,ACCOUNT_NICKNAME,TYPE,AMOUNT_BDT,NOTES,HAS_RECEIPT")
        for (row in result.rows) {
            val tx = row.transaction
            val acc = row.account
            val typeLabel = if (tx.txType == TransactionType.DEPOSIT) {
                if (isBangla) "জমা (DEPOSIT)" else "DEPOSIT"
            } else {
                if (isBangla) "উত্তোলন (WITHDRAWAL)" else "WITHDRAWAL"
            }
            sb.appendLine(
                listOf(
                    BanglaFormatters.formatDate(tx.transactionDateMillis, isBangla = false),
                    acc?.bankName ?: "",
                    acc?.nickname ?: "",
                    typeLabel,
                    tx.amount.toString(),
                    tx.notes,
                    if (tx.attachmentPath.isNotBlank()) "YES" else "NO"
                ).joinToString(",") { csvEscape(it) }
            )
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun writeFilteredLedgerPdf(
        context: Context,
        outputStream: OutputStream,
        result: UnifiedLedgerResult,
        isBangla: Boolean
    ) {
        val doc = PdfDocument()
        val typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
        }.getOrNull() ?: Typeface.DEFAULT
        val styles = PdfReportStyles(typeface)

        val colWidths = intArrayOf(92, 162, 108, 148)
        val header = build4ColRow(
            listOf(
                if (isBangla) "তারিখ" else "Date",
                if (isBangla) "অ্যাকাউন্ট ও ব্যাংক" else "Account & Bank",
                if (isBangla) "পরিমাণ" else "Amount",
                if (isBangla) "নোট" else "Notes"
            ),
            styles.tableHeaderText,
            colWidths
        )

        val prepared = result.rows.map { row ->
            val tx = row.transaction
            val acc = row.account
            val sign = if (tx.txType == TransactionType.DEPOSIT) "+ " else "- "
            build4ColRow(
                listOf(
                    BanglaFormatters.formatDate(tx.transactionDateMillis, isBangla),
                    if (acc != null) "${acc.nickname}\n${acc.bankName}" else "-",
                    sign + BanglaFormatters.formatTaka(tx.amount, isBangla, showDecimals = true),
                    tx.notes.ifBlank { "-" }
                ),
                styles.smallBody,
                colWidths
            )
        }

        val pages = paginateRows(prepared, firstTop = 166f, contTop = 48f, headerHeight = header.rowHeight)
        val totalPages = pages.size.coerceAtLeast(1)
        val dateStr = BanglaFormatters.formatDate(System.currentTimeMillis(), isBangla)

        pages.forEachIndexed { idx, pageRows ->
            val pageNum = idx + 1
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            val canvas = page.canvas
            var y = if (idx == 0) {
                drawHeaderBanner(
                    canvas = canvas,
                    styles = styles,
                    title = if (isBangla) "লেনদেন স্টেটমেন্ট (ইউনিফাইড লেজার)" else "Unified Transaction Ledger",
                    subtitle = "${if (isBangla) "প্রস্তুতির তারিখ" else "Generated"}: $dateStr • ${
                        BanglaFormatters.formatInt(result.rows.size, isBangla)
                    } ${if (isBangla) "টি লেনদেন" else "transactions"}",
                    kpi1 = (if (isBangla) "মোট জমা" else "Inflow") to BanglaFormatters.formatTaka(result.totalDeposit, isBangla),
                    kpi2 = (if (isBangla) "মোট উত্তোলন" else "Outflow") to BanglaFormatters.formatTaka(result.totalWithdrawal, isBangla),
                    kpi3 = (if (isBangla) "নিট প্রবাহ" else "Net Flow") to BanglaFormatters.formatTaka(result.netFlow, isBangla)
                )
            } else {
                drawSmallContinuationHeader(
                    canvas,
                    styles,
                    if (isBangla) "লেনদেন স্টেটমেন্ট (চলমান)" else "Unified Transaction Ledger (Cont.)",
                    dateStr
                )
            }

            y = draw4ColRow(canvas, header, y, colWidths, styles.tableHeaderBgPaint, styles)
            pageRows.forEachIndexed { rIdx, r ->
                val bg = if (rIdx % 2 == 1) styles.zebraBgPaint else null
                y = draw4ColRow(canvas, r, y, colWidths, bg, styles)
            }
            drawFooter(canvas, styles, pageNum, totalPages, isBangla)
            doc.finishPage(page)
        }

        doc.writeTo(outputStream)
        outputStream.flush()
        doc.close()
    }

    fun writeFiscalTaxCsv(
        outputStream: OutputStream,
        taxSummary: FiscalYearTaxSummary,
        isBangla: Boolean
    ) {
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        outputStream.write(utf8Bom)
        val sb = StringBuilder()
        sb.appendLine("FISCAL_YEAR,BANK,ACCOUNT_NICKNAME,TYPE,PEAK_OR_PRINCIPAL,EST_GROSS_PROFIT,TDS_RATE_PCT,EST_TDS,EST_EXCISE_DUTY,EST_NET_PROFIT,DPS_REBATE_ELIGIBLE_DEPOSIT")
        for (row in taxSummary.accountRows) {
            sb.appendLine(
                listOf(
                    taxSummary.fiscalYear.label(isBangla = false),
                    row.account.bankName,
                    row.account.nickname,
                    row.account.accountType.name,
                    row.peakOrPrincipalBalance.toString(),
                    row.estimatedGrossProfit.toString(),
                    row.tdsRatePercent.toString(),
                    row.estimatedTds.toString(),
                    row.estimatedExciseDuty.toString(),
                    row.netProfitAfterDeductions.toString(),
                    row.fyDpsDepositAmount.toString()
                ).joinToString(",") { csvEscape(it) }
            )
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun writeFiscalTaxPdf(
        context: Context,
        outputStream: OutputStream,
        taxSummary: FiscalYearTaxSummary,
        isBangla: Boolean
    ) {
        val doc = PdfDocument()
        val typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
        }.getOrNull() ?: Typeface.DEFAULT
        val styles = PdfReportStyles(typeface)

        val colWidths = intArrayOf(154, 118, 120, 118)
        val header = build4ColRow(
            listOf(
                if (isBangla) "ব্যাংক ও অ্যাকাউন্ট" else "Bank & Account",
                if (isBangla) "সম্ভাব্য মুনাফা" else "Est. Profit",
                if (isBangla) "উৎসে কর ও শুল্ক" else "TDS & Excise",
                if (isBangla) "নিট প্রাপ্তি" else "Net Profit"
            ),
            styles.tableHeaderText,
            colWidths
        )

        val prepared = taxSummary.accountRows.map { row ->
            val acc = row.account
            val tdsStr = BanglaFormatters.formatTaka(row.estimatedTds, isBangla)
            val exciseStr = BanglaFormatters.formatTaka(row.estimatedExciseDuty, isBangla)
            val rateStr = BanglaFormatters.formatPercent(row.tdsRatePercent, isBangla)
            build4ColRow(
                listOf(
                    "${acc.bankName}\n${acc.nickname} (${acc.accountType.name})",
                    BanglaFormatters.formatTaka(row.estimatedGrossProfit, isBangla),
                    "TDS ($rateStr): $tdsStr\n${if (isBangla) "শুল্ক" else "Excise"}: $exciseStr",
                    BanglaFormatters.formatTaka(row.netProfitAfterDeductions, isBangla)
                ),
                styles.smallBody,
                colWidths
            )
        }

        val pages = paginateRows(prepared, firstTop = 196f, contTop = 48f, headerHeight = header.rowHeight)
        val totalPages = pages.size.coerceAtLeast(1)
        val dateStr = BanglaFormatters.formatDate(System.currentTimeMillis(), isBangla)
        val etinNote = if (taxSummary.hasEtin) {
            if (isBangla) "e-TIN সক্রিয় (১০% স্ট্যান্ডার্ড TDS)" else "e-TIN Active (10% Standard TDS)"
        } else {
            if (isBangla) "e-TIN অনুপস্থিত (১৫% TDS প্রযোজ্য হতে পারে)" else "No e-TIN (15% TDS may apply)"
        }

        pages.forEachIndexed { idx, pageRows ->
            val pageNum = idx + 1
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            val canvas = page.canvas
            var y = if (idx == 0) {
                var topY = drawHeaderBanner(
                    canvas = canvas,
                    styles = styles,
                    title = if (isBangla) "আয়কর, TDS ও আবগারি শুল্ক সামারি" else "FY Income Tax, TDS & Excise Summary",
                    subtitle = "${taxSummary.fiscalYear.label(isBangla)} • $etinNote • $dateStr",
                    kpi1 = (if (isBangla) "মোট মুনাফা" else "Gross Profit") to BanglaFormatters.formatTaka(taxSummary.totalGrossProfit, isBangla),
                    kpi2 = (if (isBangla) "মোট TDS + শুল্ক" else "Total TDS + Excise") to BanglaFormatters.formatTaka(taxSummary.totalTds + taxSummary.totalExciseDuty, isBangla),
                    kpi3 = (if (isBangla) "৫+ বছর DPS রিবেট যোগ্য" else "DPS Rebate Eligible") to BanglaFormatters.formatTaka(taxSummary.rebateQualifyingCapBdt, isBangla)
                )
                topY += drawStaticText(
                    canvas,
                    if (isBangla) {
                        "* প্রাক্কলিত তথ্যগত হিসাব। চূড়ান্ত আয়কর রিটার্নের জন্য ব্যাংকের প্রদত্ত কর সার্টিফিকেট যাচাই করুন।"
                    } else {
                        "* Estimated informational summary. Verify official Bank Tax Certificates before filing NBR tax return."
                    },
                    styles.kpiHint,
                    MARGIN,
                    topY,
                    CONTENT_WIDTH
                ) + 8f
                topY
            } else {
                drawSmallContinuationHeader(canvas, styles, taxSummary.fiscalYear.label(isBangla), dateStr)
            }

            y = draw4ColRow(canvas, header, y, colWidths, styles.tableHeaderBgPaint, styles)
            pageRows.forEachIndexed { rIdx, r ->
                val bg = if (rIdx % 2 == 1) styles.zebraBgPaint else null
                y = draw4ColRow(canvas, r, y, colWidths, bg, styles)
            }
            drawFooter(canvas, styles, pageNum, totalPages, isBangla)
            doc.finishPage(page)
        }

        doc.writeTo(outputStream)
        outputStream.flush()
        doc.close()
    }

    fun generateShareableLedgerPdfUri(
        context: Context,
        result: UnifiedLedgerResult,
        isBangla: Boolean
    ): Uri {
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(dir, "ledger_statement_${System.currentTimeMillis()}.pdf")
        file.outputStream().use { out -> writeFilteredLedgerPdf(context, out, result, isBangla) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun generateShareableTaxPdfUri(
        context: Context,
        taxSummary: FiscalYearTaxSummary,
        isBangla: Boolean
    ): Uri {
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(dir, "fy_tax_summary_${taxSummary.fiscalYear.startYear}.pdf")
        file.outputStream().use { out -> writeFiscalTaxPdf(context, out, taxSummary, isBangla) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun drawHeaderBanner(
        canvas: Canvas,
        styles: PdfReportStyles,
        title: String,
        subtitle: String,
        kpi1: Pair<String, String>,
        kpi2: Pair<String, String>,
        kpi3: Pair<String, String>
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 76f, styles.emeraldHeaderPaint)
        canvas.drawLine(0f, 76f, PAGE_WIDTH.toFloat(), 76f, styles.goldAccentLinePaint)
        drawStaticText(canvas, title, styles.headerTitle, MARGIN, 18f, CONTENT_WIDTH)
        drawStaticText(canvas, subtitle, styles.headerSub, MARGIN, 44f, CONTENT_WIDTH)

        val y = 90f
        val boxW = (CONTENT_WIDTH - 16f) / 3f
        val kpis = listOf(kpi1, kpi2, kpi3)
        kpis.forEachIndexed { idx, (label, value) ->
            val left = MARGIN + idx * (boxW + 8f)
            val rect = RectF(left, y, left + boxW, y + 58f)
            canvas.drawRoundRect(rect, 8f, 8f, if (idx == 2) styles.goldBoxBgPaint else styles.kpiBoxBgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, if (idx == 2) styles.goldBorderPaint else styles.kpiBorderPaint)
            drawStaticText(canvas, label, styles.kpiLabel, left + 8f, y + 8f, (boxW - 16f).toInt())
            drawStaticText(canvas, value, styles.kpiValue, left + 8f, y + 26f, (boxW - 16f).toInt())
        }
        return y + 70f
    }

    private fun drawSmallContinuationHeader(
        canvas: Canvas,
        styles: PdfReportStyles,
        title: String,
        dateStr: String
    ): Float {
        drawStaticText(canvas, "$title • $dateStr", styles.smallBoldBody, MARGIN, 24f, CONTENT_WIDTH)
        canvas.drawLine(MARGIN, 40f, MARGIN + CONTENT_WIDTH, 40f, styles.dividerPaint)
        return 48f
    }

    private fun paginateRows(
        rows: List<Prepared4ColRow>,
        firstTop: Float,
        contTop: Float,
        headerHeight: Float
    ): List<List<Prepared4ColRow>> {
        val maxBodyY = PAGE_HEIGHT - FOOTER_RESERVED
        val pages = mutableListOf<List<Prepared4ColRow>>()
        if (rows.isEmpty()) {
            pages.add(emptyList())
            return pages
        }
        var idx = 0
        var isFirst = true
        while (idx < rows.size) {
            var y = (if (isFirst) firstTop else contTop) + headerHeight + 6f
            val pageRows = mutableListOf<Prepared4ColRow>()
            while (idx < rows.size) {
                val r = rows[idx]
                if (pageRows.isNotEmpty() && y + r.rowHeight > maxBodyY) break
                pageRows.add(r)
                y += r.rowHeight
                idx++
            }
            pages.add(pageRows)
            isFirst = false
        }
        return pages
    }

    private fun build4ColRow(
        cells: List<String>,
        paint: TextPaint,
        colWidths: IntArray
    ): Prepared4ColRow {
        val l1 = buildStaticLayout(cells[0], paint, colWidths[0])
        val l2 = buildStaticLayout(cells[1], paint, colWidths[1])
        val l3 = buildStaticLayout(cells[2], paint, colWidths[2])
        val l4 = buildStaticLayout(cells[3], paint, colWidths[3])
        val maxH = maxOf(l1.height, l2.height, l3.height, l4.height).toFloat() + 12f
        return Prepared4ColRow(l1, l2, l3, l4, maxH)
    }

    private fun draw4ColRow(
        canvas: Canvas,
        row: Prepared4ColRow,
        y: Float,
        colWidths: IntArray,
        bgPaint: Paint?,
        styles: PdfReportStyles
    ): Float {
        if (bgPaint != null) {
            canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + row.rowHeight, bgPaint)
        }
        var x = MARGIN + 4f
        listOf(row.c1, row.c2, row.c3, row.c4).forEachIndexed { idx, layout ->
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
        val text = if (isBangla) {
            "পৃষ্ঠা ${BanglaFormatters.formatInt(pageNumber, true)} / ${BanglaFormatters.formatInt(totalPages, true)}"
        } else {
            "Page $pageNumber of $totalPages"
        }
        drawStaticText(canvas, text, styles.kpiHint, MARGIN, footerY, CONTENT_WIDTH)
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
    ): Float = drawLayout(canvas, buildStaticLayout(text, paint, width), x, y)

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
