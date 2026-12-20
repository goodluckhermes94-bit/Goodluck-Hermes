package com.example.reports

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.core.TzsFormatter
import com.example.data.Contribution
import com.example.data.Fine
import com.example.data.GroupSummary
import com.example.data.Loan
import com.example.data.Member
import com.example.data.PeerLoan
import java.io.File
import java.io.FileOutputStream

enum class ReportType {
    WEEKLY_CONTRIBUTIONS,
    MONTHLY_FINANCIAL,
    MEMBER_STATEMENT,
    LOANS,
    FINES,
    COMPLETE_STATEMENT,
}

data class ReportContent(
    val fileBaseName: String,
    val title: String,
    val subtitle: String,
    val kpis: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>,
)

object ReportExporter {

    fun buildReport(
        type: ReportType,
        summary: GroupSummary,
        members: List<Member>,
        contributions: List<Contribution>,
        fines: List<Fine>,
        loans: List<Loan>,
        peerLoans: List<PeerLoan>,
        selectedCycleWeek: String,
        selectedMember: Member? = null,
    ): ReportContent {
        val nowStr = TzsFormatter.formatDateTime(System.currentTimeMillis())
        return when (type) {
            ReportType.WEEKLY_CONTRIBUTIONS -> {
                val weekItems = contributions.filter { it.cycleWeek == selectedCycleWeek }
                ReportContent(
                    fileBaseName = "kikoba_weekly_${selectedCycleWeek}",
                    title = "Weekly Contribution Report — $selectedCycleWeek",
                    subtitle = "Generated $nowStr EAT • Currency: TZS",
                    kpis = listOf(
                        "Collected" to TzsFormatter.format(weekItems.filter { it.status == "CONFIRMED" }.sumOf { it.amountPaidTzs }),
                        "Paid Count" to "${weekItems.count { it.status == "CONFIRMED" }} / ${members.size}",
                        "Late Fines" to TzsFormatter.format(weekItems.filter { it.status == "CONFIRMED" }.sumOf { it.autoFineTzs }),
                    ),
                    headers = listOf("Member", "Status", "Paid (TZS)", "Late Days", "Auto Fine", "Method"),
                    rows = weekItems.map {
                        listOf(it.memberName, it.status, TzsFormatter.format(it.amountPaidTzs, false), it.lateDays.toString(), TzsFormatter.format(it.autoFineTzs, false), it.paymentMethod)
                    },
                )
            }
            ReportType.MONTHLY_FINANCIAL -> ReportContent(
                fileBaseName = "kikoba_monthly_financial",
                title = "Monthly Financial Summary Report",
                subtitle = "Generated $nowStr EAT • Currency: TZS",
                kpis = listOf(
                    "Contributions" to TzsFormatter.format(summary.totalContributionsTzs),
                    "Fines Collected" to TzsFormatter.format(summary.totalFinesCollectedTzs),
                    "Available Cash" to TzsFormatter.format(summary.availableCashBalanceTzs),
                ),
                headers = listOf("Member", "Contrib.", "Paid Fines", "Unpaid Fines", "Loans Bal."),
                rows = members.map {
                    listOf(
                        it.fullName,
                        TzsFormatter.format(it.totalContributionsTzs, false),
                        TzsFormatter.format(it.paidFinesTzs, false),
                        TzsFormatter.format(it.outstandingFinesTzs, false),
                        TzsFormatter.format(it.outstandingLoanBalanceTzs, false),
                    )
                },
            )
            ReportType.MEMBER_STATEMENT -> {
                val m = selectedMember ?: members.firstOrNull()
                val mName = m?.fullName ?: "Member"
                val mId = m?.id ?: ""
                val rows = mutableListOf<List<String>>()
                contributions.filter { it.memberId == mId }.forEach {
                    rows.add(listOf(TzsFormatter.formatDate(it.paidAtMs), "CONTRIBUTION", it.cycleWeek, TzsFormatter.format(it.amountPaidTzs, false), it.status))
                }
                fines.filter { it.memberId == mId }.forEach {
                    rows.add(listOf(TzsFormatter.formatDate(it.paidAtMs.takeIf { ms -> ms > 0 } ?: 0L), "FINE", it.reason.take(28), TzsFormatter.format(it.amountTzs, false), it.status))
                }
                loans.filter { it.memberId == mId }.forEach {
                    rows.add(listOf(TzsFormatter.formatDate(it.issuedDateMs), "LOAN", it.purpose.take(28), TzsFormatter.format(it.principalTzs, false), it.status))
                }
                ReportContent(
                    fileBaseName = "kikoba_statement_${mName.lowercase().replace(" ", "_")}",
                    title = "Member Statement — $mName",
                    subtitle = "Generated $nowStr EAT • Currency: TZS",
                    kpis = listOf(
                        "Contributions" to TzsFormatter.format(m?.totalContributionsTzs ?: 0L),
                        "Unpaid Fines" to TzsFormatter.format(m?.outstandingFinesTzs ?: 0L),
                        "Loan Balance" to TzsFormatter.format(m?.outstandingLoanBalanceTzs ?: 0L),
                    ),
                    headers = listOf("Date", "Type", "Detail", "Amount (TZS)", "Status"),
                    rows = rows,
                )
            }
            ReportType.LOANS -> {
                val rows = loans.map {
                    listOf("GROUP", it.memberName, TzsFormatter.format(it.principalTzs, false), TzsFormatter.format(it.amountRepaidTzs, false), TzsFormatter.format(it.outstandingBalanceTzs, false), it.status)
                } + peerLoans.map {
                    listOf("PEER", "${it.lenderName}→${it.borrowerName}", TzsFormatter.format(it.amountTzs, false), TzsFormatter.format(it.amountRepaidTzs, false), TzsFormatter.format(it.outstandingTzs, false), it.status)
                }
                ReportContent(
                    fileBaseName = "kikoba_loans_report",
                    title = "Loans Report (Group & Member-to-Member)",
                    subtitle = "Generated $nowStr EAT • Currency: TZS",
                    kpis = listOf(
                        "Group Issued" to TzsFormatter.format(summary.totalLoansIssuedTzs),
                        "Repaid" to TzsFormatter.format(summary.totalLoansRepaidTzs),
                        "Outstanding" to TzsFormatter.format(summary.outstandingLoanBalanceTzs),
                    ),
                    headers = listOf("Type", "Parties", "Principal", "Repaid", "Balance", "Status"),
                    rows = rows,
                )
            }
            ReportType.FINES -> ReportContent(
                fileBaseName = "kikoba_fines_report",
                title = "Fines Ledger Report",
                subtitle = "Generated $nowStr EAT • Currency: TZS",
                kpis = listOf(
                    "Collected" to TzsFormatter.format(summary.totalFinesCollectedTzs),
                    "Unpaid" to TzsFormatter.format(summary.outstandingFinesTzs),
                    "Total Entries" to fines.size.toString(),
                ),
                headers = listOf("Member", "Cycle", "Days Late", "Amount", "Paid", "Status"),
                rows = fines.map {
                    listOf(it.memberName, it.cycleWeek, it.daysLate.toString(), TzsFormatter.format(it.amountTzs, false), TzsFormatter.format(it.amountPaidTzs, false), it.status)
                },
            )
            ReportType.COMPLETE_STATEMENT -> ReportContent(
                fileBaseName = "kikoba_complete_statement",
                title = "Complete Group Financial Statement",
                subtitle = "Generated $nowStr EAT • Currency: TZS",
                kpis = listOf(
                    "Total Collected" to TzsFormatter.format(summary.totalMoneyCollectedTzs),
                    "Loans Out" to TzsFormatter.format(summary.outstandingLoanBalanceTzs),
                    "Cash Available" to TzsFormatter.format(summary.availableCashBalanceTzs),
                ),
                headers = listOf("Code", "Member", "Contrib.", "Unpaid Fines", "Loan Bal.", "Status"),
                rows = members.map {
                    listOf(
                        it.memberCode,
                        it.fullName,
                        TzsFormatter.format(it.totalContributionsTzs, false),
                        TzsFormatter.format(it.outstandingFinesTzs, false),
                        TzsFormatter.format(it.outstandingLoanBalanceTzs, false),
                        it.status,
                    )
                },
            )
        }
    }

    fun exportAndSharePdf(context: Context, content: ReportContent): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${content.fileBaseName}.pdf")
        val pdf = PdfDocument()

        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 32f
        val navyPaint = Paint().apply { color = Color.parseColor("#0B192C") }
        val emeraldPaint = Paint().apply { color = Color.parseColor("#10B981") }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10f
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
        }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B192C")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 8.5f
        }
        val zebraPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val cardPaint = Paint().apply { color = Color.parseColor("#ECFDF5") }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas

        // Header Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, navyPaint)
        canvas.drawRect(0f, 82f, pageWidth.toFloat(), 86f, emeraldPaint)
        canvas.drawText("KIKOBA MANAGER", margin, 32f, subTextPaint)
        canvas.drawText(content.title.take(54), margin, 54f, headerTextPaint)
        canvas.drawText(content.subtitle, margin, 72f, subTextPaint)

        // KPI Strip
        var y = 102f
        val kpiCount = content.kpis.size.coerceAtLeast(1)
        val kpiWidth = (pageWidth - margin * 2 - (kpiCount - 1) * 10f) / kpiCount
        content.kpis.forEachIndexed { idx, (label, value) ->
            val x = margin + idx * (kpiWidth + 10f)
            canvas.drawRoundRect(x, y, x + kpiWidth, y + 48f, 8f, 8f, cardPaint)
            canvas.drawText(label, x + 10f, y + 18f, kpiLabelPaint)
            canvas.drawText(value.take(22), x + 10f, y + 36f, kpiValuePaint)
        }

        y += 66f
        val colCount = content.headers.size.coerceAtLeast(1)
        val colWidth = (pageWidth - margin * 2) / colCount

        fun drawTableHeader(c: Canvas, topY: Float) {
            c.drawRect(margin, topY, pageWidth - margin, topY + 24f, navyPaint)
            content.headers.forEachIndexed { i, h ->
                c.drawText(h.take(18), margin + i * colWidth + 6f, topY + 15f, tableHeaderPaint)
            }
        }

        drawTableHeader(canvas, y)
        y += 24f

        if (content.rows.isEmpty()) {
            canvas.drawText("No data records available for this report.", margin + 8f, y + 20f, cellPaint)
        } else {
            content.rows.forEachIndexed { rowIdx, row ->
                if (y > pageHeight - 52f) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 40f
                    drawTableHeader(canvas, y)
                    y += 24f
                }
                if (rowIdx % 2 == 1) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + 20f, zebraPaint)
                }
                row.forEachIndexed { i, cell ->
                    canvas.drawText(cell.take(20), margin + i * colWidth + 6f, y + 13f, cellPaint)
                }
                y += 20f
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        shareFile(context, file, "application/pdf", content.title)
    }

    fun exportAndShareCsv(context: Context, content: ReportContent): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${content.fileBaseName}.csv")
        val sb = StringBuilder()
        // UTF-8 BOM for clean Excel compatibility
        sb.append('\uFEFF')
        sb.appendLine(csvRow(listOf(content.title)))
        sb.appendLine(csvRow(listOf(content.subtitle)))
        sb.appendLine()
        content.kpis.forEach { (k, v) -> sb.appendLine(csvRow(listOf(k, v))) }
        sb.appendLine()
        sb.appendLine(csvRow(content.headers))
        content.rows.forEach { row -> sb.appendLine(csvRow(row)) }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", content.title)
    }

    private fun csvRow(values: List<String>): String =
        values.joinToString(",") { v -> "\"${v.replace("\"", "\"\"")}\"" }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
