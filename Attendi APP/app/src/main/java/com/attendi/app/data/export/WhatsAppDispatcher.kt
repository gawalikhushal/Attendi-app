package com.attendi.app.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.Student
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object WhatsAppDispatcher {

    fun shareClassAttendanceToWhatsApp(
        context: Context,
        session: AttendanceSession,
        records: List<AttendanceRecord>
    ) {
        val absentees = records.filter { !it.isPresent }
        val absenteesListText = if (absentees.isEmpty()) {
            "✅ All students were PRESENT in this lecture!"
        } else {
            absentees.joinToString("\n") { "• Roll ${it.studentRollNumber}: ${it.studentName}" }
        }

        val message = buildString {
            append("📢 *ATTENDI - DAILY ATTENDANCE REPORT*\n")
            append("🏛️ *Class:* ${session.year} - Div ${session.division}\n")
            append("📅 *Date:* ${session.date}\n")
            append("⏰ *Time Slot:* ${session.timeSlot}\n")
            append("📚 *Subject:* ${session.subject}\n")
            append("------------------------------------\n")
            append("👥 *Summary:*\n")
            append("• Total Strength: ${session.totalStudents}\n")
            append("• Present: ${session.presentCount}  |  Absent: ${session.absentCount}\n")
            append("• Attendance: ${String.format("%.1f", session.attendancePercentage)}%\n")
            append("------------------------------------\n")
            append("❌ *Absent Students (${absentees.size}):*\n")
            append(absenteesListText)
            append("\n------------------------------------\n")
            append("⚠️ *Notice:* 75% attendance is compulsory as per MSBTE / Polytechnic norms.\n")
            append("Sent via Attendi Attendance System")
        }

        shareGeneralWhatsAppText(context, message, "Share Class Attendance to Parents Group")
    }

    fun shareIndividualAttendanceToParent(
        context: Context,
        studentName: String,
        rollNumber: Int,
        contact: String?,
        year: String,
        division: String,
        session: AttendanceSession,
        isPresent: Boolean
    ) {
        val statusText = if (isPresent) "PRESENT ✅" else "ABSENT ❌"
        val warningText = if (!isPresent) {
            "⚠️ *Warning:* Regular attendance is mandatory (min 75% MSBTE criteria). Please inquire with your ward regarding their absence."
        } else {
            "✅ Thank you for ensuring regular attendance."
        }

        val message = buildString {
            append("📌 *ATTENDI - ATTENDANCE INTIMATION*\n")
            append("Dear Parent/Guardian,\n\n")
            append("Your ward *${studentName}* (Roll No: ${rollNumber}, ${year} Div ${division}) was marked *$statusText* in today's session.\n\n")
            append("📅 *Date:* ${session.date}\n")
            append("⏰ *Time Slot:* ${session.timeSlot}\n")
            append("📚 *Subject:* ${session.subject}\n\n")
            append(warningText)
            append("\n\n- Class Teacher / Attendi Academic Portal")
        }

        sendDirectOrGeneralWhatsApp(context, contact, message, "Send Notice to Parent")
    }

    fun shareWeeklyAttendanceToParent(
        context: Context,
        student: Student,
        attendedLectures: Int,
        totalLectures: Int,
        percentage: Double
    ) {
        val targetPhone = student.parentContact ?: student.contact ?: student.motherContact ?: ""
        val statusNote = if (percentage >= 75.0) {
            "✅ *Status: Good & Regular.* Maintaining required MSBTE norms."
        } else {
            "⚠️ *Warning: Below 75% threshold!* Regular attendance is mandatory to avoid external board exam detention."
        }

        val message = buildString {
            append("📅 *ATTENDI - WEEKLY ATTENDANCE SUMMARY*\n")
            append("Dear Parent of *${student.name}* (Roll No: ${student.rollNumber}, ${student.year}-Div ${student.division}),\n\n")
            append("Here is the weekly attendance summary of your ward:\n")
            append("• Lectures Attended: *$attendedLectures* out of *$totalLectures*\n")
            append("• Weekly Attendance Rate: *${String.format("%.1f", percentage)}%*\n\n")
            append(statusNote)
            append("\n\n- Class Teacher / Attendi Academic Portal")
        }

        sendDirectOrGeneralWhatsApp(context, targetPhone, message, "Send Weekly Attendance to Parent")
    }

    fun shareDefaulterWarningToParent(
        context: Context,
        student: Student,
        percentage: Double,
        attendedLectures: Int,
        totalLectures: Int
    ) {
        val targetPhone = student.parentContact ?: student.contact ?: student.motherContact ?: ""
        val message = buildString {
            append("🚨 *URGENT ATTENDANCE DEFAULTER NOTICE*\n")
            append("Dear Parent of *${student.name}* (Roll No: ${student.rollNumber}, ${student.year}-Div ${student.division}),\n\n")
            append("This is an official notice regarding critically low attendance:\n")
            append("• Overall Attendance: *${String.format("%.1f", percentage)}%* (Below 75% threshold)\n")
            append("• Lectures Attended: $attendedLectures / $totalLectures\n\n")
            append("As per MSBTE examination regulations, students with attendance below 75% are liable to be detained from appearing in upcoming semester board exams.\n\n")
            append("You are urgently requested to meet the Class Teacher / HoD.\n")
            append("- Head of Department & Class Teacher")
        }

        sendDirectOrGeneralWhatsApp(context, targetPhone, message, "Send Defaulter Notice")
    }

    private fun sendDirectOrGeneralWhatsApp(
        context: Context,
        phone: String?,
        message: String,
        chooserTitle: String
    ) {
        val cleanPhone = phone?.replace("+", "")?.replace("-", "")?.replace(" ", "")?.trim() ?: ""
        val formattedPhone = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone

        if (formattedPhone.isNotBlank() && formattedPhone.length >= 10) {
            try {
                val encodedMsg = URLEncoder.encode(message, StandardCharsets.UTF_8.toString())
                val url = "https://api.whatsapp.com/send?phone=$formattedPhone&text=$encodedMsg"
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse(url)
                    setPackage("com.whatsapp")
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // If direct WhatsApp launch fails, fallback to general chooser
            }
        }

        shareGeneralWhatsAppText(context, message, chooserTitle)
    }

    private fun shareGeneralWhatsAppText(context: Context, message: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }

        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
        }

        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent.createChooser(intent, chooserTitle))
            } catch (e: Exception) {
                Toast.makeText(context, "Could not open WhatsApp or sharing application", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
