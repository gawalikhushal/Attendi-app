package com.attendi.app.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import java.io.File
import java.io.FileWriter

object ExcelExporter {

    fun exportToCsv(
        context: Context,
        session: AttendanceSession,
        records: List<AttendanceRecord>
    ): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }

        val cleanClass = "${session.year}_Div_${session.division}".replace(" ", "_")
        val cleanSubject = session.subject.replace(" ", "_").replace("&", "and")
        val fileName = "Attendance_${cleanClass}_${cleanSubject}_${session.date}.csv"
        val file = File(exportDir, fileName)

        FileWriter(file).use { writer ->
            // Excel CSV Header
            writer.append("Date,Year,Division,Subject,Roll Number,Student Name,Attendance Status\n")

            records.forEach { record ->
                val status = if (record.isPresent) "Present" else "Absent"
                val safeName = "\"${record.studentName.replace("\"", "\"\"")}\""
                writer.append("${session.date},${session.year},${session.division},\"${session.subject}\",${record.studentRollNumber},$safeName,$status\n")
            }

            // Summary Footer rows
            writer.append("\n")
            writer.append("SUMMARY\n")
            writer.append("Total Students,${session.totalStudents}\n")
            writer.append("Present,${session.presentCount}\n")
            writer.append("Absent,${session.absentCount}\n")
            writer.append("Attendance Percentage,${String.format("%.1f", session.attendancePercentage)}%\n")
        }

        return file
    }

    fun shareCsvFile(
        context: Context,
        file: File,
        title: String = "Share Attendance Excel Sheet"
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
