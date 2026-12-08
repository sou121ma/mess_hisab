package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.entity.ExportedPdf
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.TeamMember
import com.example.domain.PeriodFinancialSummary
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

class PdfExportService(private val context: Context) {

    companion object {
        private const val PAGE_WIDTH = 595 // A4 width in pt
        private const val PAGE_HEIGHT = 842 // A4 height in pt
        private const val MARGIN = 32f
        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

        private val COLOR_NAVY = Color.parseColor("#0D244F")
        private val COLOR_LIGHT_BLUE = Color.parseColor("#D7E9FF")
        private val COLOR_TABLE_HEADER = Color.parseColor("#E2E8F0")
        private val COLOR_ROW_ALT = Color.parseColor("#EDF3FC")
        private val COLOR_TEXT_PRIMARY = Color.parseColor("#0F172A")
        private val COLOR_TEXT_MUTED = Color.parseColor("#475569")
        private val COLOR_GREEN = Color.parseColor("#15803D")
        private val COLOR_RED = Color.parseColor("#DC2626")
        private val COLOR_DIVIDER = Color.parseColor("#CBD5E1")
    }

    fun getPdfDirectory(): File {
        val dir = File(context.filesDir, "pdfs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generatePeriodReport(
        period: MealPeriod,
        summary: PeriodFinancialSummary,
        expenses: List<MarketExpense>,
        membersMap: Map<Long, TeamMember>,
        includeMarketDetails: Boolean
    ): ExportedPdf {
        val baseTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
        }.getOrNull() ?: Typeface.DEFAULT

        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val document = PdfDocument()
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        fun startNewPage() {
            drawPageFooter(canvas, pageNumber, baseTypeface)
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            y = MARGIN
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 44f) {
                startNewPage()
            }
        }

        canvas.drawColor(Color.WHITE)

        // 1. Navy Header Banner
        val bannerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
        canvas.drawRoundRect(bannerRect, 10f, 10f, fillPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("মেসের হিসাব  •  MEAL BILL SUMMARY", PAGE_WIDTH / 2f, y + 28f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 11f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val dateRangeText = "${period.periodName}  (${DateUtils.formatPeriodRange(period.startDate, period.endDate)})"
        canvas.drawText(dateRangeText, PAGE_WIDTH / 2f, y + 50f, subtitlePaint)
        y += 78f

        // 2. Light Blue Summary Strip (4 metrics)
        val stripRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 54f)
        fillPaint.color = COLOR_LIGHT_BLUE
        canvas.drawRoundRect(stripRect, 8f, 8f, fillPaint)

        val metricLabels = listOf("Total Members", "Total Meals", "Total Expense", "Meal Rate")
        val metricValues = listOf(
            summary.totalMembers.toString(),
            summary.totalMeals.toString(),
            MoneyUtils.formatCompactRupee(summary.totalExpense),
            MoneyUtils.formatRupee(summary.mealRateDisplay)
        )
        val colW = CONTENT_WIDTH / 4f
        val metricLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9.5f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val metricValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 13.5f
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
        }
        for (i in 0 until 4) {
            val cx = MARGIN + colW * i + colW / 2f
            canvas.drawText(metricLabels[i], cx, y + 20f, metricLabelPaint)
            canvas.drawText(metricValues[i], cx, y + 40f, metricValuePaint)
        }
        y += 68f

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 13f
            typeface = boldTypeface
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 10f
            typeface = boldTypeface
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 10f
            typeface = baseTypeface
        }
        val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 10.5f
            typeface = boldTypeface
        }
        val dividerPaint = Paint().apply {
            color = COLOR_DIVIDER
            strokeWidth = 0.8f
        }

        // 3. Option A: Market Details Section
        if (includeMarketDetails) {
            ensureSpace(64f)
            canvas.drawText("বাজারের বিবরণ (Market Expense Details)", MARGIN, y + 12f, sectionPaint)
            y += 20f

            val mColWidths = floatArrayOf(82f, 235f, 120f, CONTENT_WIDTH - 437f)
            fun drawMarketTableHeader() {
                fillPaint.color = COLOR_TABLE_HEADER
                canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f), 4f, 4f, fillPaint)
                val headers = listOf("Date", "বাজার / Description", "Paid By", "Amount")
                var x = MARGIN + 8f
                headers.forEachIndexed { idx, title ->
                    headerTextPaint.textAlign = if (idx == 3) Paint.Align.RIGHT else Paint.Align.LEFT
                    val tx = if (idx == 3) PAGE_WIDTH - MARGIN - 8f else x
                    canvas.drawText(title, tx, y + 16f, headerTextPaint)
                    x += mColWidths[idx]
                }
                y += 26f
            }

            if (expenses.isEmpty()) {
                canvas.drawText("এই period-এ কোনো বাজারের হিসাব যোগ করা হয়নি।", MARGIN + 4f, y + 16f, cellPaint)
                y += 28f
            } else {
                drawMarketTableHeader()
                val sortedExpenses = expenses.sortedWith(compareBy<MarketExpense> { it.date }.thenBy { it.id })
                sortedExpenses.forEachIndexed { idx, exp ->
                    if (y + 24f > PAGE_HEIGHT - 48f) {
                        startNewPage()
                        drawMarketTableHeader()
                    }
                    if (idx % 2 == 1) {
                        fillPaint.color = COLOR_ROW_ALT
                        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, fillPaint)
                    }
                    val payerName = membersMap[exp.paidByMemberId]?.name ?: "Unknown"
                    val descText = if (exp.notes.isNotBlank()) "${exp.description} (${exp.notes})" else exp.description

                    cellPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(DateUtils.formatSlashDate(exp.date), MARGIN + 8f, y + 15f, cellPaint)
                    canvas.drawText(ellipsize(descText, cellPaint, mColWidths[1] - 12f), MARGIN + 8f + mColWidths[0], y + 15f, cellPaint)
                    canvas.drawText(ellipsize(payerName, cellPaint, mColWidths[2] - 10f), MARGIN + 8f + mColWidths[0] + mColWidths[1], y + 15f, cellPaint)
                    cellPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(MoneyUtils.formatRupee(exp.amount), PAGE_WIDTH - MARGIN - 8f, y + 15f, cellPaint)
                    canvas.drawLine(MARGIN, y + 22f, PAGE_WIDTH - MARGIN, y + 22f, dividerPaint)
                    y += 22f
                }

                // Total Market Expense Row
                ensureSpace(28f)
                fillPaint.color = COLOR_TABLE_HEADER
                canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 25f), 4f, 4f, fillPaint)
                cellBoldPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("মোট বাজার খরচ (Total Market Expense)", MARGIN + 8f, y + 16.5f, cellBoldPaint)
                cellBoldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(MoneyUtils.formatRupee(summary.totalExpense), PAGE_WIDTH - MARGIN - 8f, y + 16.5f, cellBoldPaint)
                y += 38f
            }
        }

        // 4. Meal Bill Summary Table (Both Option A & Option B)
        ensureSpace(72f)
        canvas.drawText("মিল হিসাব সারাংশ (Member Financial Table)", MARGIN, y + 12f, sectionPaint)
        y += 20f

        val colWidths = floatArrayOf(130f, 52f, 102f, 102f, CONTENT_WIDTH - 386f)
        fun drawSummaryHeader() {
            fillPaint.color = COLOR_TABLE_HEADER
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f), 5f, 5f, fillPaint)
            val headers = listOf("Name", "Meal", "Total Deposit", "Meal Cost", "জমা / বাকি")
            var x = MARGIN + 8f
            headers.forEachIndexed { idx, title ->
                headerTextPaint.textAlign = when (idx) {
                    0 -> Paint.Align.LEFT
                    1 -> Paint.Align.CENTER
                    else -> Paint.Align.RIGHT
                }
                val tx = when (idx) {
                    0 -> x
                    1 -> x + colWidths[idx] / 2f - 6f
                    else -> x + colWidths[idx] - 14f
                }
                canvas.drawText(title, tx, y + 17f, headerTextPaint)
                x += colWidths[idx]
            }
            y += 28f
        }

        drawSummaryHeader()

        val balancePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }

        summary.rows.forEachIndexed { idx, row ->
            if (y + 26f > PAGE_HEIGHT - 54f) {
                startNewPage()
                drawSummaryHeader()
            }
            if (idx % 2 == 1) {
                fillPaint.color = COLOR_ROW_ALT
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f, fillPaint)
            }
            var x = MARGIN + 8f
            cellPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(ellipsize(row.member.name, cellPaint, colWidths[0] - 10f), x, y + 16f, cellPaint)
            x += colWidths[0]

            cellPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(row.totalMeals.toString(), x + colWidths[1] / 2f - 6f, y + 16f, cellPaint)
            x += colWidths[1]

            cellPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(MoneyUtils.formatCompactRupee(row.totalDeposit), x + colWidths[2] - 14f, y + 16f, cellPaint)
            x += colWidths[2]

            canvas.drawText(MoneyUtils.formatRupee(row.displayMealCost), x + colWidths[3] - 14f, y + 16f, cellPaint)
            x += colWidths[3]

            balancePaint.color = when {
                row.isGet -> COLOR_GREEN
                row.isPay -> COLOR_RED
                else -> COLOR_TEXT_MUTED
            }
            canvas.drawText(
                MoneyUtils.formatSignedBalance(row.displayDue),
                x + colWidths[4] - 14f,
                y + 16f,
                balancePaint
            )

            canvas.drawLine(MARGIN, y + 24f, PAGE_WIDTH - MARGIN, y + 24f, dividerPaint)
            y += 24f
        }

        // Bold Total Row
        ensureSpace(54f)
        fillPaint.color = COLOR_TABLE_HEADER
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 28f), 5f, 5f, fillPaint)
        var tx = MARGIN + 8f
        cellBoldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Total", tx, y + 18f, cellBoldPaint)
        tx += colWidths[0]

        cellBoldPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(summary.totalMeals.toString(), tx + colWidths[1] / 2f - 6f, y + 18f, cellBoldPaint)
        tx += colWidths[1]

        cellBoldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(MoneyUtils.formatCompactRupee(summary.totalDeposits), tx + colWidths[2] - 14f, y + 18f, cellBoldPaint)
        tx += colWidths[2]

        canvas.drawText(MoneyUtils.formatRupee(summary.totalMealCostDisplay), tx + colWidths[3] - 14f, y + 18f, cellBoldPaint)
        tx += colWidths[3]

        canvas.drawText(MoneyUtils.formatPlainAmount(summary.netBalanceDisplay), tx + colWidths[4] - 14f, y + 18f, cellBoldPaint)
        y += 38f

        // Financial Summary Footer Box
        ensureSpace(44f)
        fillPaint.color = COLOR_ROW_ALT
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 36f), 6f, 6f, fillPaint)
        val footerText = "মোট ফেরত (Total Get): ${MoneyUtils.formatRupee(summary.totalGetBack)}   •   মোট বাকি (Total Pay): ${MoneyUtils.formatRupee(summary.totalDueToPay)}"
        cellBoldPaint.textAlign = Paint.Align.CENTER
        cellBoldPaint.textSize = 10f
        canvas.drawText(footerText, PAGE_WIDTH / 2f, y + 22f, cellBoldPaint)

        if (summary.roundingDifference.compareTo(BigDecimal.ZERO) != 0) {
            y += 42f
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_TEXT_MUTED
                textSize = 8.5f
                typeface = baseTypeface
            }
            canvas.drawText(
                "* Note: Rounding precision difference across individual rows: ${MoneyUtils.formatRupee(summary.roundingDifference)}",
                MARGIN,
                y,
                notePaint
            )
        }

        drawPageFooter(canvas, pageNumber, baseTypeface)
        document.finishPage(page)

        val safePeriodName = period.periodName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "period_${period.id}" }
        val suffix = if (includeMarketDetails) "detailed" else "summary"
        val fileName = "MesserHisab_${safePeriodName}_${suffix}_${System.currentTimeMillis()}.pdf"
        val outFile = File(getPdfDirectory(), fileName)

        try {
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            runCatching { document.close() }
        }

        return ExportedPdf(
            periodId = period.id,
            fileName = fileName,
            filePath = outFile.absolutePath,
            exportedAt = System.currentTimeMillis(),
            includesMarketDetails = includeMarketDetails
        )
    }

    private fun drawPageFooter(canvas: Canvas, pageNumber: Int, typeface: Typeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8.5f
            this.typeface = typeface
        }
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("Generated by মেসের হিসাব (Messer Hisab) • ${DateUtils.formatTimestamp(System.currentTimeMillis())}", MARGIN, PAGE_HEIGHT - 18f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 18f, paint)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
