package com.attendi.app.data.export

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.attendi.app.R
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.Student
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Official College Branding and PDF Report Template for Zeal Polytechnic, Pune.
 * Supports:
 * - Official Daily, Weekly, and Monthly Subject-Wise Attendance Reports (A4 Landscape)
 * - Official Student Individual Attendance Notice (A4 Portrait)
 * - Strict pagination with repeated table headers, zero orphan splits,
 *   and signature block rendered ONLY on the final page.
 */
object OfficialCollegePdfTemplate {

    const val SOCIETY_NAME = "ZEAL EDUCATION SOCIETY’S"
    const val INSTITUTE_NAME = "ZEAL POLYTECHNIC, PUNE"
    const val ADDRESS = "NARHE │ PUNE -41 │ INDIA"
    const val DEPARTMENT_NAME = "DEPARTMENT OF ARTIFICIAL INTELLIGENCE & MACHINE LEARNING"
    const val DOC_NO = "Doc. No.: ZEAL/POLY/ACAD/P-05/F-11"
    const val REV_NO = "Rev. No.: 00"
    const val REV_DATE = "Rev. Date: 01.09.2023"
    const val FACULTY_PREPARED_BY = "Prepared by - Prof. Khushal R. Gawali"

    val COLOR_PRIMARY_NAVY = Color.rgb(20, 45, 95)
    val COLOR_HEADER_BLUE = Color.rgb(219, 234, 254)
    val COLOR_HEADER_CYAN = Color.rgb(224, 247, 250)
    val COLOR_SUBHEADER_GRAY = Color.rgb(241, 245, 249)
    val COLOR_PEACH = Color.rgb(252, 228, 214)
    val COLOR_SUMMARY_BG = Color.rgb(248, 250, 252)
    val COLOR_BORDER_GRAY = Color.rgb(148, 163, 184)
    val COLOR_TEXT_DARK = Color.rgb(15, 23, 42)
    val COLOR_TEXT_MUTED = Color.rgb(71, 85, 105)
    val COLOR_GREEN = Color.rgb(16, 135, 84)
    val COLOR_RED = Color.rgb(210, 35, 35)

    private const val MARGIN_H = 28f
    private const val FOOTER_RESERVE = 34f

    fun drawOfficialHeader(
        canvas: Canvas,
        context: Context,
        pageWidth: Float,
        reportTitle: String,
        reportSubtitle: String? = null,
        periodLine: String? = null
    ): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val left = MARGIN_H
        val right = pageWidth - MARGIN_H

        // Left Logo (Zeal Education Society) - preserving exact aspect ratio
        try {
            val zealBmp = BitmapFactory.decodeResource(context.resources, R.drawable.college_logo_zeal)
            if (zealBmp != null) {
                val logoHeight = 50f
                val logoWidth = logoHeight * (zealBmp.width.toFloat() / zealBmp.height.toFloat())
                val destRect = RectF(left, 18f, left + logoWidth, 18f + logoHeight)
                canvas.drawBitmap(zealBmp, null, destRect, paint)
            }
        } catch (_: Exception) {}

        // Right Logo (25th Anniversary Ribbon) - preserving exact aspect ratio
        try {
            val annivBmp = BitmapFactory.decodeResource(context.resources, R.drawable.college_logo_anniversary)
            if (annivBmp != null) {
                val logoHeight = 50f
                val logoWidth = logoHeight * (annivBmp.width.toFloat() / annivBmp.height.toFloat())
                val destRect = RectF(right - logoWidth, 18f, right, 18f + logoHeight)
                canvas.drawBitmap(annivBmp, null, destRect, paint)
            }
        } catch (_: Exception) {}

        val centerX = pageWidth / 2f
        paint.textAlign = Paint.Align.CENTER

        paint.color = COLOR_PRIMARY_NAVY
        paint.textSize = 9.5f
        paint.isFakeBoldText = true
        canvas.drawText(SOCIETY_NAME, centerX, 27f, paint)

        paint.textSize = 13f
        canvas.drawText(INSTITUTE_NAME, centerX, 41f, paint)

        paint.color = COLOR_TEXT_MUTED
        paint.textSize = 8f
        paint.isFakeBoldText = false
        canvas.drawText(ADDRESS, centerX, 52f, paint)

        paint.color = Color.rgb(29, 78, 216)
        paint.textSize = 9f
        paint.isFakeBoldText = true
        canvas.drawText(DEPARTMENT_NAME, centerX, 64f, paint)

        // Document Control Box
        val boxTop = 71f
        val boxBottom = 85f
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER_GRAY
            strokeWidth = 0.7f
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(248, 250, 252)
        }
        canvas.drawRect(left, boxTop, right, boxBottom, bgPaint)
        canvas.drawRect(left, boxTop, right, boxBottom, boxPaint)

        val div1X = left + (right - left) * 0.45f
        val div2X = left + (right - left) * 0.72f
        canvas.drawLine(div1X, boxTop, div1X, boxBottom, boxPaint)
        canvas.drawLine(div2X, boxTop, div2X, boxBottom, boxPaint)

        paint.textAlign = Paint.Align.LEFT
        paint.color = COLOR_TEXT_DARK
        paint.textSize = 7.5f
        paint.isFakeBoldText = true
        canvas.drawText(DOC_NO, left + 6f, boxTop + 10f, paint)

        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(REV_NO, (div1X + div2X) / 2f, boxTop + 10f, paint)

        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(REV_DATE, right - 6f, boxTop + 10f, paint)

        // Report Title Banner
        val bannerTop = 89f
        val bannerHeight = when {
            reportSubtitle != null && periodLine != null -> 34f
            reportSubtitle != null || periodLine != null -> 26f
            else -> 18f
        }
        val bannerBottom = bannerTop + bannerHeight
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_PRIMARY_NAVY }
        canvas.drawRoundRect(RectF(left, bannerTop, right, bannerBottom), 3f, 3f, bannerPaint)

        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.WHITE
        paint.textSize = 10.5f
        paint.isFakeBoldText = true
        canvas.drawText(reportTitle.uppercase(Locale.getDefault()), centerX, bannerTop + 12.5f, paint)

        if (reportSubtitle != null) {
            paint.color = Color.rgb(224, 231, 255)
            paint.textSize = 8f
            paint.isFakeBoldText = false
            canvas.drawText(reportSubtitle, centerX, bannerTop + 23f, paint)
        }

        if (periodLine != null) {
            paint.color = Color.rgb(254, 240, 138)
            paint.textSize = 8.5f
            paint.isFakeBoldText = true
            val pY = if (reportSubtitle != null) bannerTop + 32f else bannerTop + 23f
            canvas.drawText(periodLine, centerX, pY, paint)
        }

        paint.textAlign = Paint.Align.LEFT
        return bannerBottom + 6f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        pageWidth: Float,
        reportTitle: String,
        periodLine: String
    ): Float {
        val left = MARGIN_H
        val right = pageWidth - MARGIN_H
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_PRIMARY_NAVY }
        canvas.drawRoundRect(RectF(left, 18f, right, 42f), 3f, 3f, bannerPaint)

        paint.color = Color.WHITE
        paint.textSize = 9f
        paint.isFakeBoldText = true
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("$INSTITUTE_NAME  •  $reportTitle", left + 8f, 33f, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.color = Color.rgb(254, 240, 138)
        canvas.drawText(periodLine, right - 8f, 33f, paint)

        paint.textAlign = Paint.Align.LEFT
        return 48f
    }

    /**
     * Draws clean document footer WITHOUT repeating signatures.
     */
    fun drawOfficialFooter(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        currentPage: Int,
        totalPages: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val left = MARGIN_H
        val right = pageWidth - MARGIN_H
        val footerLineY = pageHeight - 24f

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER_GRAY
            strokeWidth = 0.7f
        }
        canvas.drawLine(left, footerLineY, right, footerLineY, linePaint)

        val prepY = pageHeight - 11f
        paint.textAlign = Paint.Align.LEFT
        paint.color = COLOR_TEXT_MUTED
        paint.textSize = 7.5f
        paint.isFakeBoldText = true
        canvas.drawText("$FACULTY_PREPARED_BY  |  $DOC_NO", left + 4f, prepY, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.isFakeBoldText = false
        val currentDate = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Page $currentPage of $totalPages  |  Generated: $currentDate", right - 4f, prepY, paint)
    }

    private fun drawFinalPageSignatures(
        canvas: Canvas,
        startY: Float,
        pageWidth: Float,
        classTeacherName: String
    ) {
        val left = MARGIN_H
        val right = pageWidth - MARGIN_H
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val sigLineY = startY + 34f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            strokeWidth = 0.8f
        }

        // Three evenly spaced physical signature blocks
        val span = right - left
        val col1Center = left + span * 0.16f
        val col2Center = left + span * 0.50f
        val col3Center = left + span * 0.84f
        val halfLine = 70f

        canvas.drawLine(col1Center - halfLine, sigLineY, col1Center + halfLine, sigLineY, linePaint)
        canvas.drawLine(col2Center - halfLine, sigLineY, col2Center + halfLine, sigLineY, linePaint)
        canvas.drawLine(col3Center - halfLine, sigLineY, col3Center + halfLine, sigLineY, linePaint)

        paint.color = COLOR_TEXT_DARK
        paint.textSize = 8.5f
        paint.isFakeBoldText = true
        paint.textAlign = Paint.Align.CENTER

        canvas.drawText("Class Teacher", col1Center, sigLineY + 12f, paint)
        canvas.drawText("GFM Coordinator", col2Center, sigLineY + 12f, paint)
        canvas.drawText("HoD (AIML Dept)", col3Center, sigLineY + 12f, paint)

        paint.isFakeBoldText = false
        paint.textSize = 7.5f
        paint.color = COLOR_TEXT_MUTED
        if (classTeacherName.isNotBlank()) {
            canvas.drawText("($classTeacherName)", col1Center, sigLineY + 22f, paint)
        }
        canvas.drawText("Zeal Polytechnic, Pune", col3Center, sigLineY + 22f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    // =========================================================================
    // OFFICIAL DAILY / WEEKLY / MONTHLY CLASS ATTENDANCE REPORT (A4 LANDSCAPE)
    // =========================================================================

    fun generateOfficialPeriodReportPdf(
        context: Context,
        report: OfficialPeriodReportData
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val cleanClass = "${report.year}_Div_${report.division}".replace(" ", "_")
        val fileName = "Official_${report.periodType}_Attendance_${cleanClass}_${System.currentTimeMillis()}.pdf"
        val pdfFile = File(exportDir, fileName)

        // A4 Landscape
        val pageWidth = 842
        val pageHeight = 595
        val pageWidthF = pageWidth.toFloat()
        val pageHeightF = pageHeight.toFloat()
        val left = MARGIN_H
        val right = pageWidthF - MARGIN_H
        val usableWidth = right - left // 786f
        val maxContentBottom = pageHeightF - FOOTER_RESERVE // 561f

        val reportTitle = when (report.periodType) {
            "DAILY" -> "DAILY ATTENDANCE REPORT (${report.year} AIML - DIV ${report.division})"
            "WEEKLY" -> "WEEKLY ATTENDANCE REPORT (${report.year} AIML - DIV ${report.division})"
            else -> "MONTHLY ATTENDANCE REPORT (${report.year} AIML - DIV ${report.division})"
        }
        val subtitle = "Class: ${report.year} AIML - Division ${report.division}  |  Class Teacher: ${report.classTeacherName}  |  Total Students: ${report.rows.size}"

        // Layout column geometry
        val numSubj = report.subjects.size
        val rollW = 30f
        val nameW = when {
            numSubj <= 5 -> 168f
            numSubj <= 7 -> 144f
            else -> 124f
        }
        val totalColW = 42f
        val overallPctW = 54f
        val remainingW = usableWidth - rollW - nameW - totalColW - overallPctW
        val perSubjectW = remainingW / numSubj
        val thW = perSubjectW * 0.46f
        val pctW = perSubjectW * 0.54f

        val tableHeaderHeight = 28f
        val rowHeight = 15.5f
        val summaryTitleHeight = 16f
        val summaryRowHeight = 15.5f
        val summaryTotalHeight = summaryTitleHeight + (5 * summaryRowHeight) + 6f // ~100f
        val signatureHeight = 64f

        val page1StartAfterHeader = 129f
        val contStartAfterHeader = 48f

        // Pre-compute exact pagination (so Page X of Y and final-page-only signatures are 100% accurate)
        data class PageSpec(
            val isFirstPage: Boolean,
            val rowStartIndex: Int,
            val rowEndIndex: Int, // exclusive
            val drawSummary: Boolean,
            val drawSignatures: Boolean
        )

        val pages = mutableListOf<PageSpec>()
        var cursorRow = 0
        val totalRows = report.rows.size
        var summaryPlaced = false
        var signaturesPlaced = false
        var pageIndex = 0

        while (cursorRow < totalRows || !summaryPlaced || !signaturesPlaced) {
            val isFirst = (pageIndex == 0)
            var y = (if (isFirst) page1StartAfterHeader else contStartAfterHeader)

            val startRowIdx = cursorRow
            if (cursorRow < totalRows) {
                y += tableHeaderHeight
                while (cursorRow < totalRows && (y + rowHeight) <= maxContentBottom) {
                    y += rowHeight
                    cursorRow++
                }
            }
            val endRowIdx = cursorRow

            var placeSummaryHere = false
            if (cursorRow >= totalRows && !summaryPlaced) {
                if ((y + summaryTotalHeight) <= maxContentBottom) {
                    placeSummaryHere = true
                    summaryPlaced = true
                    y += summaryTotalHeight
                }
            }

            var placeSigHere = false
            if (summaryPlaced && !signaturesPlaced) {
                if ((y + signatureHeight) <= maxContentBottom) {
                    placeSigHere = true
                    signaturesPlaced = true
                }
            }

            pages.add(
                PageSpec(
                    isFirstPage = isFirst,
                    rowStartIndex = startRowIdx,
                    rowEndIndex = endRowIdx,
                    drawSummary = placeSummaryHere,
                    drawSignatures = placeSigHere
                )
            )
            pageIndex++
            // Safety guard
            if (pageIndex > 50) break
        }

        val totalPages = pages.size
        val pdfDocument = PdfDocument()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER_GRAY
            strokeWidth = 0.6f
        }
        val boldBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_PRIMARY_NAVY
            strokeWidth = 0.9f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val headerBg1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_HEADER_BLUE }
        val headerBg2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SUBHEADER_GRAY }
        val altRowBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val summaryBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_HEADER_CYAN }
        val summaryAvgBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_PEACH }

        fun drawCenteredCellText(
            canvas: Canvas,
            text: String,
            x: Float,
            w: Float,
            yTop: Float,
            h: Float,
            color: Int = COLOR_TEXT_DARK,
            bold: Boolean = false,
            textSize: Float = 7.5f
        ) {
            textPaint.color = color
            textPaint.textSize = textSize
            textPaint.isFakeBoldText = bold
            textPaint.textAlign = Paint.Align.CENTER
            val baseline = yTop + (h / 2f) + (textSize * 0.35f)
            canvas.drawText(text, x + w / 2f, baseline, textPaint)
        }

        fun drawLeftCellText(
            canvas: Canvas,
            text: String,
            x: Float,
            w: Float,
            yTop: Float,
            h: Float,
            color: Int = COLOR_TEXT_DARK,
            bold: Boolean = false,
            textSize: Float = 7.5f
        ) {
            textPaint.color = color
            textPaint.textSize = textSize
            textPaint.isFakeBoldText = bold
            textPaint.textAlign = Paint.Align.LEFT
            val maxTextW = w - 6f
            var display = text
            while (display.length > 3 && textPaint.measureText(display) > maxTextW) {
                display = display.dropLast(2) + "…"
            }
            val baseline = yTop + (h / 2f) + (textSize * 0.35f)
            canvas.drawText(display, x + 3f, baseline, textPaint)
        }

        fun drawTableHeader(canvas: Canvas, yStart: Float): Float {
            val r1H = 14f
            val r2H = 14f
            val totalH = r1H + r2H

            // Background
            canvas.drawRect(left, yStart, right, yStart + r1H, headerBg1)
            canvas.drawRect(left, yStart + r1H, right, yStart + totalH, headerBg2)

            var curX = left

            // Roll No (rowspan 2)
            canvas.drawRect(curX, yStart, curX + rollW, yStart + totalH, boldBorderPaint)
            drawCenteredCellText(canvas, "Roll", curX, rollW, yStart, totalH - 6f, COLOR_PRIMARY_NAVY, bold = true, textSize = 7.5f)
            drawCenteredCellText(canvas, "No.", curX, rollW, yStart + 7f, totalH - 6f, COLOR_PRIMARY_NAVY, bold = true, textSize = 7.5f)
            curX += rollW

            // Name of Student (rowspan 2)
            canvas.drawRect(curX, yStart, curX + nameW, yStart + totalH, boldBorderPaint)
            drawCenteredCellText(canvas, "Name of Student", curX, nameW, yStart, totalH, COLOR_PRIMARY_NAVY, bold = true, textSize = 8f)
            curX += nameW

            // Dynamic Subject Columns
            val headerSubjSize = if (numSubj > 7) 6.5f else 7.5f
            report.subjects.forEach { subj ->
                val subjW = thW + pctW
                // Tier 1: Subject Code
                canvas.drawRect(curX, yStart, curX + subjW, yStart + r1H, boldBorderPaint)
                drawCenteredCellText(canvas, subj.shortCode, curX, subjW, yStart, r1H, COLOR_PRIMARY_NAVY, bold = true, textSize = headerSubjSize)

                // Tier 2: TH (Conducted) & %
                canvas.drawRect(curX, yStart + r1H, curX + thW, yStart + totalH, boldBorderPaint)
                val thLabel = if (subj.conductedLectures > 0) "TH(${subj.conductedLectures})" else "TH"
                drawCenteredCellText(canvas, thLabel, curX, thW, yStart + r1H, r2H, COLOR_TEXT_DARK, bold = true, textSize = if (numSubj > 7) 5.8f else 6.5f)

                canvas.drawRect(curX + thW, yStart + r1H, curX + subjW, yStart + totalH, boldBorderPaint)
                drawCenteredCellText(canvas, "%", curX + thW, pctW, yStart + r1H, r2H, COLOR_TEXT_DARK, bold = true, textSize = 7f)

                curX += subjW
            }

            // Total Conducted
            val totalConducted = report.subjects.sumOf { it.conductedLectures }
            canvas.drawRect(curX, yStart, curX + totalColW, yStart + totalH, boldBorderPaint)
            drawCenteredCellText(canvas, "Total", curX, totalColW, yStart, totalH - 6f, COLOR_PRIMARY_NAVY, bold = true, textSize = 7.5f)
            drawCenteredCellText(canvas, "($totalConducted)", curX, totalColW, yStart + 7f, totalH - 6f, COLOR_TEXT_MUTED, bold = true, textSize = 6.5f)
            curX += totalColW

            // Overall Attendance %
            canvas.drawRect(curX, yStart, curX + overallPctW, yStart + totalH, boldBorderPaint)
            drawCenteredCellText(canvas, "Attend.", curX, overallPctW, yStart, totalH - 6f, COLOR_PRIMARY_NAVY, bold = true, textSize = 7f)
            drawCenteredCellText(canvas, "%", curX, overallPctW, yStart + 7f, totalH - 6f, COLOR_PRIMARY_NAVY, bold = true, textSize = 7.5f)

            return yStart + totalH
        }

        pages.forEachIndexed { idx, spec ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var yPos = if (spec.isFirstPage) {
                drawOfficialHeader(
                    canvas = canvas,
                    context = context,
                    pageWidth = pageWidthF,
                    reportTitle = reportTitle,
                    reportSubtitle = subtitle,
                    periodLine = report.periodSubtitle
                )
            } else {
                drawContinuationHeader(
                    canvas = canvas,
                    pageWidth = pageWidthF,
                    reportTitle = reportTitle,
                    periodLine = report.periodSubtitle
                )
            }

            // Student rows
            if (spec.rowStartIndex < spec.rowEndIndex) {
                yPos = drawTableHeader(canvas, yPos)
                val fontSizeCell = if (numSubj > 7) 6.5f else 7.2f

                for (rIdx in spec.rowStartIndex until spec.rowEndIndex) {
                    val row = report.rows[rIdx]
                    if ((rIdx - spec.rowStartIndex) % 2 == 1) {
                        canvas.drawRect(left, yPos, right, yPos + rowHeight, altRowBg)
                    }

                    var curX = left

                    // Roll No
                    canvas.drawRect(curX, yPos, curX + rollW, yPos + rowHeight, borderPaint)
                    drawCenteredCellText(canvas, "${row.rollNumber}", curX, rollW, yPos, rowHeight, COLOR_TEXT_DARK, bold = true, textSize = fontSizeCell)
                    curX += rollW

                    // Name of Student
                    canvas.drawRect(curX, yPos, curX + nameW, yPos + rowHeight, borderPaint)
                    drawLeftCellText(canvas, row.studentName.uppercase(Locale.getDefault()), curX, nameW, yPos, rowHeight, COLOR_TEXT_DARK, bold = false, textSize = fontSizeCell)
                    curX += nameW

                    // Subject-wise TH and %
                    row.subjectCells.forEach { cell ->
                        canvas.drawRect(curX, yPos, curX + thW, yPos + rowHeight, borderPaint)
                        drawCenteredCellText(canvas, "${cell.attended}", curX, thW, yPos, rowHeight, COLOR_TEXT_DARK, bold = false, textSize = fontSizeCell)

                        canvas.drawRect(curX + thW, yPos, curX + thW + pctW, yPos + rowHeight, borderPaint)
                        val pctText = if (cell.conducted > 0) "${Math.round(cell.percentage)}%" else "0%"
                        val pctColor = when {
                            cell.conducted == 0 -> COLOR_TEXT_MUTED
                            cell.percentage >= 75.0 -> COLOR_GREEN
                            else -> COLOR_RED
                        }
                        drawCenteredCellText(canvas, pctText, curX + thW, pctW, yPos, rowHeight, pctColor, bold = cell.conducted > 0 && cell.percentage < 75.0, textSize = fontSizeCell)
                        curX += thW + pctW
                    }

                    // Total Attended
                    canvas.drawRect(curX, yPos, curX + totalColW, yPos + rowHeight, borderPaint)
                    drawCenteredCellText(canvas, "${row.totalAttended}", curX, totalColW, yPos, rowHeight, COLOR_PRIMARY_NAVY, bold = true, textSize = fontSizeCell)
                    curX += totalColW

                    // Overall Attendance %
                    canvas.drawRect(curX, yPos, curX + overallPctW, yPos + rowHeight, borderPaint)
                    val ovPctText = if (row.totalConducted > 0) "${Math.round(row.overallPercentage)}%" else "0%"
                    val ovColor = when {
                        row.totalConducted == 0 -> COLOR_TEXT_MUTED
                        row.overallPercentage >= 75.0 -> COLOR_GREEN
                        else -> COLOR_RED
                    }
                    drawCenteredCellText(canvas, ovPctText, curX, overallPctW, yPos, rowHeight, ovColor, bold = true, textSize = fontSizeCell)

                    yPos += rowHeight
                }
            }

            // Bottom Attendance Summary (exact 5 categories aligned under subject & overall columns)
            if (spec.drawSummary) {
                yPos += 6f
                textPaint.color = COLOR_PRIMARY_NAVY
                textPaint.textSize = 8.5f
                textPaint.isFakeBoldText = true
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("ATTENDANCE SUMMARY", left, yPos + 11f, textPaint)
                yPos += summaryTitleHeight

                val labelW = rollW + nameW
                val summaryRows = listOf(
                    "No. of Students having attendance 100.0–75.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count75to100}" else "0" },
                    "No. of Students having attendance 74.0–50.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count50to74}" else "0" },
                    "No. of Students having attendance 49.0–25.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count25to49}" else "0" },
                    "No. of Students having attendance 24.0–0.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count0to24}" else "0" },
                    "Average Attendance" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${String.format(Locale.US, "%.1f", s.averagePct)}%" else "0.0%" }
                )

                summaryRows.forEachIndexed { sIdx, (label, valueExtractor) ->
                    val isAvgRow = (sIdx == 4)
                    val rowPaint = if (isAvgRow) summaryAvgBgPaint else if (sIdx % 2 == 0) summaryBgPaint else altRowBg
                    canvas.drawRect(left, yPos, right, yPos + summaryRowHeight, rowPaint)

                    var curX = left
                    canvas.drawRect(curX, yPos, curX + labelW, yPos + summaryRowHeight, boldBorderPaint)
                    drawLeftCellText(
                        canvas, label, curX, labelW, yPos, summaryRowHeight,
                        color = if (isAvgRow) COLOR_PRIMARY_NAVY else COLOR_TEXT_DARK,
                        bold = true,
                        textSize = 7.2f
                    )
                    curX += labelW

                    // Subject columns (spanning TH + % per subject for crisp readability)
                    report.subjectSummaries.forEach { subjSum ->
                        val subjW = thW + pctW
                        canvas.drawRect(curX, yPos, curX + subjW, yPos + summaryRowHeight, boldBorderPaint)
                        drawCenteredCellText(
                            canvas, valueExtractor(subjSum), curX, subjW, yPos, summaryRowHeight,
                            color = if (isAvgRow) COLOR_PRIMARY_NAVY else COLOR_TEXT_DARK,
                            bold = isAvgRow || sIdx == 0,
                            textSize = 7.2f
                        )
                        curX += subjW
                    }

                    // Overall Summary spanning Total + Attendance % columns
                    val overallSpanW = totalColW + overallPctW
                    canvas.drawRect(curX, yPos, curX + overallSpanW, yPos + summaryRowHeight, boldBorderPaint)
                    drawCenteredCellText(
                        canvas, valueExtractor(report.overallSummary), curX, overallSpanW, yPos, summaryRowHeight,
                        color = COLOR_PRIMARY_NAVY,
                        bold = true,
                        textSize = 7.5f
                    )

                    yPos += summaryRowHeight
                }
            }

            // Signature Section ONLY on the Final Page!
            if (spec.drawSignatures) {
                drawFinalPageSignatures(
                    canvas = canvas,
                    startY = yPos + 4f,
                    pageWidth = pageWidthF,
                    classTeacherName = report.classTeacherName
                )
            }

            // Clean Footer (Page X of Y, Doc No, Timestamp - NO Signatures)
            drawOfficialFooter(
                canvas = canvas,
                pageWidth = pageWidthF,
                pageHeight = pageHeightF,
                currentPage = idx + 1,
                totalPages = totalPages
            )

            pdfDocument.finishPage(page)
        }

        FileOutputStream(pdfFile).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return pdfFile
    }

    /**
     * Generates Official Student Performance & Attendance Card (Zeal Document Format, A4 Portrait).
     * Strictly hides contact numbers and shows signatures only at bottom of final page.
     */
    fun generateStudentOfficialReportPdf(
        context: Context,
        student: Student,
        studentRecords: List<AttendanceRecord>,
        sessions: List<AttendanceSession>
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val safeName = student.name.replace(" ", "_").replace(Regex("[^a-zA-Z0-9_]"), "")
        val fileName = "Official_Report_${student.year}_Div${student.division}_Roll${student.rollNumber}_$safeName.pdf"
        val pdfFile = File(exportDir, fileName)

        val sessionMap = sessions.associateBy { it.id }
        val totalSessions = studentRecords.size
        val attendedSessions = studentRecords.count { it.isPresent }
        val percentage = if (totalSessions > 0) (attendedSessions.toDouble() / totalSessions * 100.0) else 100.0

        val subjectStats = mutableMapOf<String, Pair<Int, Int>>()
        for (rec in studentRecords) {
            val session = sessionMap[rec.sessionId]
            val subj = session?.subject ?: "General"
            val cur = subjectStats.getOrDefault(subj, Pair(0, 0))
            subjectStats[subj] = Pair(cur.first + (if (rec.isPresent) 1 else 0), cur.second + 1)
        }

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        var yPos = drawOfficialHeader(
            canvas = canvas,
            context = context,
            pageWidth = 595f,
            reportTitle = "STUDENT ATTENDANCE & PERFORMANCE NOTICE",
            reportSubtitle = "Academic Year 2026-27 | MSBTE Diploma Curriculum"
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val left = MARGIN_H
        val right = 595f - MARGIN_H

        // Student Info Card (Strictly Roll No., ZPRN, Name, Class/Div — NO Phone Numbers)
        val cardRect = RectF(left, yPos, right, yPos + 64f)
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER_GRAY
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(cardRect, 6f, 6f, cardBg)
        canvas.drawRoundRect(cardRect, 6f, 6f, cardBorder)

        paint.color = COLOR_TEXT_DARK
        paint.textSize = 11.5f
        paint.isFakeBoldText = true
        canvas.drawText(student.name.uppercase(Locale.getDefault()), left + 12f, yPos + 19f, paint)

        paint.textSize = 9f
        paint.isFakeBoldText = false
        paint.color = COLOR_TEXT_MUTED
        canvas.drawText("Roll Number: ${student.rollNumber}", left + 12f, yPos + 36f, paint)
        canvas.drawText("ZPRN: ${student.zprn.ifBlank { "N/A" }}", left + 12f, yPos + 51f, paint)

        canvas.drawText("Class / Year: ${student.year} AIML", 320f, yPos + 36f, paint)
        canvas.drawText("Division: Division ${student.division}", 320f, yPos + 51f, paint)

        // Attendance Status Banner
        yPos += 74f
        val statRect = RectF(left, yPos, right, yPos + 42f)
        val isDefaulter = percentage < 75.0
        val statBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDefaulter) Color.rgb(254, 242, 242) else Color.rgb(240, 253, 244)
        }
        val statBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (isDefaulter) Color.rgb(248, 113, 113) else Color.rgb(74, 222, 128)
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(statRect, 6f, 6f, statBg)
        canvas.drawRoundRect(statRect, 6f, 6f, statBorder)

        paint.isFakeBoldText = true
        paint.textSize = 10f
        paint.color = if (isDefaulter) COLOR_RED else COLOR_GREEN
        val statusText = if (isDefaulter) "CRITICAL ATTENDANCE ALERT: DEFAULTER (< 75%)" else "ATTENDANCE STATUS: SATISFACTORY (MSBTE COMPLIANT)"
        canvas.drawText(statusText, left + 12f, yPos + 17f, paint)

        paint.isFakeBoldText = false
        paint.textSize = 9f
        paint.color = COLOR_TEXT_DARK
        canvas.drawText("Total Lectures: $totalSessions  |  Attended: $attendedSessions  |  Aggregate: ${String.format(Locale.US, "%.1f", percentage)}%", left + 12f, yPos + 32f, paint)

        // Subject Breakdown Table
        yPos += 56f
        paint.textSize = 10.5f
        paint.isFakeBoldText = true
        paint.color = COLOR_PRIMARY_NAVY
        canvas.drawText("Subject-wise Attendance Breakdown", left, yPos, paint)

        yPos += 8f
        val thRect = RectF(left, yPos, right, yPos + 20f)
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
        canvas.drawRect(thRect, thPaint)
        canvas.drawRect(thRect, cardBorder)

        paint.textSize = 8.5f
        paint.isFakeBoldText = true
        paint.color = COLOR_TEXT_DARK
        canvas.drawText("SUBJECT", left + 10f, yPos + 13.5f, paint)
        canvas.drawText("CONDUCTED", 295f, yPos + 13.5f, paint)
        canvas.drawText("ATTENDED", 375f, yPos + 13.5f, paint)
        canvas.drawText("PERCENTAGE (%)", 455f, yPos + 13.5f, paint)

        yPos += 20f
        paint.isFakeBoldText = false
        val rowBgAlt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }

        var rIdx = 0
        for ((subj, stat) in subjectStats) {
            val rRect = RectF(left, yPos, right, yPos + 19f)
            if (rIdx % 2 == 1) canvas.drawRect(rRect, rowBgAlt)
            canvas.drawRect(rRect, cardBorder)

            paint.color = COLOR_TEXT_DARK
            paint.textSize = 8.5f
            val cleanSubj = if (subj.length > 38) subj.substring(0, 35) + "..." else subj
            canvas.drawText(cleanSubj, left + 10f, yPos + 13f, paint)
            canvas.drawText("${stat.second}", 315f, yPos + 13f, paint)
            canvas.drawText("${stat.first}", 395f, yPos + 13f, paint)

            val sPct = if (stat.second > 0) (stat.first.toDouble() / stat.second * 100.0) else 0.0
            paint.color = if (sPct >= 75.0) COLOR_GREEN else COLOR_RED
            paint.isFakeBoldText = true
            canvas.drawText("${String.format(Locale.US, "%.1f", sPct)}%", 478f, yPos + 13f, paint)
            paint.isFakeBoldText = false

            yPos += 19f
            rIdx++
        }

        // MSBTE Regulation Notice
        yPos += 14f
        val ruleBox = RectF(left, yPos, right, yPos + 46f)
        val ruleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 251, 235) }
        val ruleBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(251, 191, 36)
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(ruleBox, 5f, 5f, ruleBg)
        canvas.drawRoundRect(ruleBox, 5f, 5f, ruleBorder)

        paint.color = Color.rgb(180, 83, 9)
        paint.textSize = 8.5f
        paint.isFakeBoldText = true
        canvas.drawText("MSBTE REGULATION REGARDING MINIMUM ATTENDANCE (75% NORMS):", left + 10f, yPos + 15f, paint)
        paint.isFakeBoldText = false
        paint.textSize = 8f
        paint.color = Color.rgb(146, 64, 14)
        canvas.drawText("Every candidate must complete 75% attendance in theory and practical sessions.", left + 10f, yPos + 28f, paint)
        canvas.drawText("Defaulters will be detained and disqualified from semester MSBTE examinations.", left + 10f, yPos + 40f, paint)

        // Parent / Faculty Signature Slip placed ONLY at bottom of final page
        yPos = Math.max(yPos + 64f, 650f)
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            strokeWidth = 0.8f
        }
        var dx = left
        while (dx < right) {
            canvas.drawLine(dx, yPos, dx + 5f, yPos, dashPaint)
            dx += 10f
        }

        yPos += 14f
        paint.color = COLOR_PRIMARY_NAVY
        paint.textSize = 9.5f
        paint.isFakeBoldText = true
        canvas.drawText("PARENT ACKNOWLEDGEMENT & SIGNATURE SLIP (Return to Class Teacher)", left, yPos, paint)

        yPos += 15f
        paint.color = COLOR_TEXT_MUTED
        paint.textSize = 8f
        paint.isFakeBoldText = false
        canvas.drawText("I have received and reviewed the attendance report of my ward ${student.name} (Roll No: ${student.rollNumber}).", left, yPos, paint)
        yPos += 12f
        canvas.drawText("I assure that regular attendance and academic discipline will be strictly maintained.", left, yPos, paint)

        yPos += 36f
        paint.color = COLOR_TEXT_DARK
        paint.textSize = 8.5f
        paint.isFakeBoldText = true
        canvas.drawText("Parent / Guardian Signature: _______________________", left, yPos, paint)
        canvas.drawText("Class Teacher Signature: _______________________", 320f, yPos, paint)

        drawOfficialFooter(
            canvas = canvas,
            pageWidth = 595f,
            pageHeight = 842f,
            currentPage = 1,
            totalPages = 1
        )

        pdfDocument.finishPage(page)
        FileOutputStream(pdfFile).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return pdfFile
    }

    fun shareOfficialPdf(context: Context, file: File, title: String = "Share Official College PDF") {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
