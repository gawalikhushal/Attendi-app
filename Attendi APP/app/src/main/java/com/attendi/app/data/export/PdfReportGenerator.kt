package com.attendi.app.data.export

import android.content.Context
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.Student
import java.io.File

/**
 * Standard PDF Report Generator for Attendi.
 * Uses OfficialCollegePdfTemplate to ensure authentic Zeal Education Society / Zeal Polytechnic
 * formatting, logos, document control, and signature footers.
 */
object PdfReportGenerator {

    fun generateStudentAttendancePdf(
        context: Context,
        student: Student,
        studentRecords: List<AttendanceRecord>,
        sessions: List<AttendanceSession>
    ): File {
        return OfficialCollegePdfTemplate.generateStudentOfficialReportPdf(
            context = context,
            student = student,
            studentRecords = studentRecords,
            sessions = sessions
        )
    }

    fun sharePdfFile(
        context: Context,
        file: File,
        title: String = "Share Official Student Attendance PDF Report"
    ) {
        OfficialCollegePdfTemplate.shareOfficialPdf(context, file, title)
    }
}
