package com.attendi.app.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.Student
import java.io.File
import java.io.FileWriter

object CollegeExcelExporter {

    /**
     * Exports a comprehensive attendance matrix in the exact college format matching the official register.
     *
     * Format Structure:
     * Row 1: Date Headers over conducted lecture slots
     * Row 2: Roll No. | ENROLLMENT NUMBER | student name | Student contact | Parents contact | Mother's Contact. | [Slot Times...] | Total Attended | Total Lectures | Attendance %
     * Row 3: TH / PR / TUT | | | | | | [Subject / Faculty codes...]
     * Row 4+: Student records with '1' (Present) or '0' (Absent) for each lecture slot.
     */
    fun exportCollegeMatrix(
        context: Context,
        year: String,
        division: String,
        students: List<Student>,
        sessions: List<AttendanceSession>,
        allRecords: List<AttendanceRecord>,
        reportTitle: String = "College Attendance Matrix"
    ): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }

        val sortedSessions = sessions.sortedBy { it.timestamp }
        val sortedStudents = students.sortedBy { it.rollNumber }
        val recordsBySessionAndStudent = allRecords.groupBy { Pair(it.sessionId, it.studentId) }

        val cleanClass = "${year}_Div_${division}".replace(" ", "_")
        val fileName = "College_Attendance_${cleanClass}_${System.currentTimeMillis()}.csv"
        val file = File(exportDir, fileName)

        FileWriter(file).use { writer ->
            // --- ROW 1: Date Header Row ---
            // 6 empty columns for student meta columns
            writer.append(",,,,,")
            var lastDate = ""
            sortedSessions.forEach { session ->
                val displayDate = if (session.date != lastDate) {
                    lastDate = session.date
                    session.date
                } else {
                    "" // Blank so it visually looks merged under the day's first slot
                }
                writer.append(",\"$displayDate\"")
            }
            writer.append(",,,\n")

            // --- ROW 2: Slot Times & Column Names ---
            writer.append("Roll No.,ENROLLMENT NUMBER,student name,Student contact,Parents contact,Mother's Contact.")
            sortedSessions.forEach { session ->
                val cleanSlot = session.timeSlot.replace(" - ", " TO ").replace("AM", "").replace("PM", "").trim()
                writer.append(",\"$cleanSlot\"")
            }
            writer.append(",TOTAL ATTENDED,TOTAL LECTURES,PERCENTAGE\n")

            // --- ROW 3: Subject & Faculty Row ---
            writer.append("TH / PR / TUT,,,,,")
            sortedSessions.forEach { session ->
                val cleanSubj = session.subject.replace("\"", "\"\"")
                writer.append(",\"$cleanSubj\"")
            }
            writer.append(",,,\n")

            // --- ROWS 4+: Student Data Matrix (1 for Present, 0 for Absent) ---
            sortedStudents.forEach { student ->
                val roll = student.rollNumber
                val enroll = student.enrollmentNo ?: ""
                val safeName = "\"${student.name.uppercase().replace("\"", "\"\"")}\""
                val sContact = student.contact ?: ""
                val pContact = student.parentContact ?: student.contact ?: ""
                val mContact = student.motherContact ?: ""

                writer.append("$roll,$enroll,$safeName,$sContact,$pContact,$mContact")

                var attendedCount = 0
                val totalConducted = sortedSessions.size

                sortedSessions.forEach { session ->
                    val recordList = recordsBySessionAndStudent[Pair(session.id, student.id)]
                    val isPresent = recordList?.firstOrNull()?.isPresent == true
                    if (isPresent) {
                        attendedCount++
                        writer.append(",1")
                    } else {
                        writer.append(",0")
                    }
                }

                val pct = if (totalConducted > 0) (attendedCount.toDouble() / totalConducted * 100.0) else 100.0
                writer.append(",$attendedCount,$totalConducted,${String.format("%.1f", pct)}%\n")
            }

            // Summary Footer
            writer.append("\n")
            writer.append(",,,,,TOTAL CONFLICT/ABSENT STATS")
            sortedSessions.forEach { session ->
                writer.append(",${session.absentCount} Absent")
            }
            writer.append("\n")
        }

        return file
    }

    fun shareCollegeMatrixFile(
        context: Context,
        file: File,
        title: String = "Share Official College Attendance Excel Sheet"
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
