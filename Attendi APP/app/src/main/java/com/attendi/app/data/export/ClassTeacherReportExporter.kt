package com.attendi.app.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileWriter
import java.util.Locale

object ClassTeacherReportExporter {

    fun exportOfficialPeriodReportToCsv(
        context: Context,
        report: OfficialPeriodReportData
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val cleanClass = "${report.year}_Div_${report.division}".replace(" ", "_")
        val fileName = "Official_${report.periodType}_Attendance_${cleanClass}_${System.currentTimeMillis()}.csv"
        val file = File(exportDir, fileName)

        FileWriter(file).use { writer ->
            writer.append("${OfficialCollegePdfTemplate.INSTITUTE_NAME} - ${OfficialCollegePdfTemplate.DEPARTMENT_NAME}\n")
            writer.append("${report.periodType} ATTENDANCE REPORT,Class: ${report.year} AIML - Division ${report.division},Class Teacher: ${report.classTeacherName},${report.periodSubtitle}\n")
            writer.append("\n")

            // Header matching official table structure (zero duplicate columns, zero contact numbers)
            val headers = mutableListOf("Roll No.", "Name of Student")
            report.subjects.forEach { subj ->
                headers.add("${subj.shortCode} TH (${subj.conductedLectures})")
                headers.add("${subj.shortCode} %")
            }
            val totalConducted = report.subjects.sumOf { it.conductedLectures }
            headers.add("Total ($totalConducted)")
            headers.add("Attendance %")
            writer.append(headers.joinToString(",") + "\n")

            // Student Rows
            report.rows.forEach { row ->
                val safeName = "\"${row.studentName.uppercase(Locale.US).replace("\"", "\"\"")}\""
                val cols = mutableListOf(row.rollNumber.toString(), safeName)
                row.subjectCells.forEach { cell ->
                    cols.add(cell.attended.toString())
                    val pctStr = if (cell.conducted > 0) "${Math.round(cell.percentage)}%" else "0%"
                    cols.add(pctStr)
                }
                cols.add(row.totalAttended.toString())
                val ovPctStr = if (row.totalConducted > 0) "${Math.round(row.overallPercentage)}%" else "0%"
                cols.add(ovPctStr)
                writer.append(cols.joinToString(",") + "\n")
            }

            writer.append("\n")
            writer.append("ATTENDANCE SUMMARY\n")

            val summaryDefs = listOf(
                "No. of Students having attendance 100.0–75.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count75to100}" else "0" },
                "No. of Students having attendance 74.0–50.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count50to74}" else "0" },
                "No. of Students having attendance 49.0–25.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count25to49}" else "0" },
                "No. of Students having attendance 24.0–0.0%" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${s.count0to24}" else "0" },
                "Average Attendance" to { s: SummaryColumnStats -> if (s.hasConductedLectures) "${String.format(Locale.US, "%.1f", s.averagePct)}%" else "0.0%" }
            )

            summaryDefs.forEach { (label, extractor) ->
                val line = mutableListOf("", "\"$label\"")
                report.subjectSummaries.forEach { s ->
                    line.add(extractor(s))
                    line.add("")
                }
                line.add(extractor(report.overallSummary))
                line.add("")
                writer.append(line.joinToString(",") + "\n")
            }
        }

        return file
    }

    fun sharePeriodReport(
        context: Context,
        file: File,
        title: String = "Share Official Student Attendance Report"
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, title))
    }
}
