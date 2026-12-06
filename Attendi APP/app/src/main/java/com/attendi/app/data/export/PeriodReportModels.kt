package com.attendi.app.data.export

import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.ClassSubject
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SubjectColumnMeta(
    val fullName: String,
    val shortCode: String,
    val conductedLectures: Int
)

data class StudentSubjectCell(
    val attended: Int,
    val conducted: Int,
    val percentage: Double
)

data class StudentPeriodReportRow(
    val rollNumber: Int,
    val studentName: String,
    val subjectCells: List<StudentSubjectCell>,
    val totalAttended: Int,
    val totalConducted: Int,
    val overallPercentage: Double
)

data class SummaryColumnStats(
    val count75to100: Int,
    val count50to74: Int,
    val count25to49: Int,
    val count0to24: Int,
    val averagePct: Double,
    val hasConductedLectures: Boolean
)

data class OfficialPeriodReportData(
    val periodType: String, // "DAILY", "WEEKLY", "MONTHLY"
    val year: String,
    val division: String,
    val classTeacherName: String,
    val periodSubtitle: String,
    val startDateDisplay: String,
    val endDateDisplay: String,
    val subjects: List<SubjectColumnMeta>,
    val rows: List<StudentPeriodReportRow>,
    val subjectSummaries: List<SummaryColumnStats>,
    val overallSummary: SummaryColumnStats
)

object PeriodReportBuilder {

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayFormat = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    private val monthDisplayFormat = SimpleDateFormat("MMMM yyyy", Locale.US)

    fun formatShortSubjectCode(subjectName: String, existingCodes: Set<String>): String {
        val trimmed = subjectName.trim()
        // If subject contains code in parentheses like "Mobile Application Dev (MAD)" -> "MAD"
        val parenMatch = Regex("\\(([A-Za-z0-9/\\-]{2,8})\\)").find(trimmed)
        var candidate = if (parenMatch != null) {
            parenMatch.groupValues[1].uppercase(Locale.US)
        } else if (trimmed.length <= 8) {
            trimmed.uppercase(Locale.US)
        } else {
            // Take first word if it's a known code (e.g., "PIC Practical" -> "PIC-PR")
            val words = trimmed.split(Regex("[\\s&-]+")).filter { it.isNotBlank() }
            if (words.isNotEmpty() && words[0].length in 2..5 && words[0].all { it.isUpperCase() || it == '/' }) {
                if (words.size >= 2 && words[1].startsWith("Prac", ignoreCase = true)) {
                    "${words[0]}-PR"
                } else {
                    words[0]
                }
            } else {
                words.take(3).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
                    .ifBlank { trimmed.take(6).uppercase(Locale.US) }
            }
        }

        // Guarantee unique short code across columns
        var unique = candidate
        var idx = 2
        while (unique in existingCodes) {
            unique = "${candidate.take(5)}$idx"
            idx++
        }
        return unique
    }

    fun buildReport(
        year: String,
        division: String,
        periodType: String, // "DAILY", "WEEKLY", "MONTHLY"
        referenceDateIso: String, // e.g. "2026-12-01"
        students: List<Student>,
        allSessions: List<AttendanceSession>,
        allRecords: List<AttendanceRecord>,
        allTeachers: List<Teacher>,
        classSubjects: List<ClassSubject> = emptyList(),
        classTeacherName: String = ""
    ): OfficialPeriodReportData {
        val refDate = try { isoFormat.parse(referenceDateIso) ?: Date() } catch (_: Exception) { Date() }
        val cal = Calendar.getInstance().apply { time = refDate }

        val startIso: String
        val endIso: String
        val periodSubtitle: String

        when (periodType.uppercase(Locale.US)) {
            "DAILY" -> {
                startIso = isoFormat.format(refDate)
                endIso = startIso
                periodSubtitle = "Date: ${displayFormat.format(refDate)}"
            }
            "WEEKLY" -> {
                // 7-day window ending on refDate (or Mon-Sat of current week if needed; From [Start] to [End])
                val endCal = Calendar.getInstance().apply { time = refDate }
                val startCal = Calendar.getInstance().apply {
                    time = refDate
                    add(Calendar.DAY_OF_YEAR, -6)
                }
                startIso = isoFormat.format(startCal.time)
                endIso = isoFormat.format(endCal.time)
                periodSubtitle = "Week: From ${displayFormat.format(startCal.time)} to ${displayFormat.format(endCal.time)}"
            }
            else -> { // MONTHLY
                val startCal = Calendar.getInstance().apply {
                    time = refDate
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val endCal = Calendar.getInstance().apply {
                    time = refDate
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                startIso = isoFormat.format(startCal.time)
                endIso = isoFormat.format(endCal.time)
                periodSubtitle = "Month: ${monthDisplayFormat.format(refDate)}"
            }
        }

        val startDisplay = try { displayFormat.format(isoFormat.parse(startIso)!!) } catch (_: Exception) { startIso }
        val endDisplay = try { displayFormat.format(isoFormat.parse(endIso)!!) } catch (_: Exception) { endIso }

        // Filter sessions for this class & division within [startIso, endIso]
        val classStudents = students
            .filter { it.year.equals(year, ignoreCase = true) && it.division.equals(division, ignoreCase = true) }
            .sortedBy { it.rollNumber }

        val filteredSessions = allSessions.filter { s ->
            s.year.equals(year, ignoreCase = true) &&
                s.division.equals(division, ignoreCase = true) &&
                s.date >= startIso && s.date <= endIso
        }

        // Gather dynamic subjects:
        // 1. Conducted subjects in this period (preserving chronological/name order)
        // 2. Assigned subjects from central Teachers & ClassSubject registry for this class
        val subjectSessionMap = linkedMapOf<String, MutableList<AttendanceSession>>()
        val canonicalKeyMap = mutableMapOf<String, String>() // lowercase -> canonical name

        fun registerSubject(rawName: String) {
            val clean = rawName.trim()
            if (clean.isBlank()) return
            val key = clean.lowercase(Locale.US)
            if (key !in canonicalKeyMap) {
                canonicalKeyMap[key] = clean
                subjectSessionMap[clean] = mutableListOf()
            }
        }

        for (s in filteredSessions) {
            val clean = s.subject.trim()
            val key = clean.lowercase(Locale.US)
            registerSubject(clean)
            val canonical = canonicalKeyMap[key] ?: clean
            subjectSessionMap.getOrPut(canonical) { mutableListOf() }.add(s)
        }

        for (cs in classSubjects) {
            if (cs.year.equals(year, ignoreCase = true) && cs.division.equals(division, ignoreCase = true)) {
                registerSubject(cs.subjectName)
            }
        }

        for (t in allTeachers) {
            t.getAssignedSubjects()
                .filter { it.year.equals(year, ignoreCase = true) && it.division.equals(division, ignoreCase = true) }
                .forEach { registerSubject(it.subjectName) }
        }

        // If still no subjects at all, create a single "ALL" placeholder so table renders cleanly
        if (subjectSessionMap.isEmpty()) {
            subjectSessionMap["Attendance"] = mutableListOf()
        }

        val usedCodes = mutableSetOf<String>()
        val subjectsMeta = subjectSessionMap.entries.map { (fullName, sessList) ->
            val code = formatShortSubjectCode(fullName, usedCodes)
            usedCodes.add(code)
            SubjectColumnMeta(
                fullName = fullName,
                shortCode = code,
                conductedLectures = sessList.size
            )
        }

        // Index records by sessionId for O(1) lookup
        val sessionIds = filteredSessions.map { it.id }.toSet()
        val recordsBySession = allRecords
            .filter { it.sessionId in sessionIds }
            .groupBy { it.sessionId }

        val rows = classStudents.map { student ->
            var totalAttended = 0
            var totalConducted = 0

            val cells = subjectsMeta.map { subjMeta ->
                val sessionsForSubj = subjectSessionMap[subjMeta.fullName] ?: emptyList()
                val conducted = sessionsForSubj.size
                var attended = 0
                for (sess in sessionsForSubj) {
                    val sessRecs = recordsBySession[sess.id] ?: emptyList()
                    val rec = sessRecs.find { it.studentId == student.id || it.studentRollNumber == student.rollNumber }
                    if (rec != null && rec.isPresent) {
                        attended++
                    }
                }
                totalAttended += attended
                totalConducted += conducted
                val pct = if (conducted > 0) (attended.toDouble() / conducted * 100.0) else 0.0
                StudentSubjectCell(attended = attended, conducted = conducted, percentage = pct)
            }

            val overallPct = if (totalConducted > 0) (totalAttended.toDouble() / totalConducted * 100.0) else 0.0
            StudentPeriodReportRow(
                rollNumber = student.rollNumber,
                studentName = student.name,
                subjectCells = cells,
                totalAttended = totalAttended,
                totalConducted = totalConducted,
                overallPercentage = overallPct
            )
        }

        fun computeSummary(percentages: List<Double>, hasLectures: Boolean): SummaryColumnStats {
            if (!hasLectures || percentages.isEmpty()) {
                return SummaryColumnStats(0, 0, 0, 0, 0.0, hasConductedLectures = false)
            }
            var c1 = 0
            var c2 = 0
            var c3 = 0
            var c4 = 0
            for (p in percentages) {
                when {
                    p >= 75.0 -> c1++
                    p >= 50.0 -> c2++
                    p >= 25.0 -> c3++
                    else -> c4++
                }
            }
            val avg = percentages.average()
            return SummaryColumnStats(
                count75to100 = c1,
                count50to74 = c2,
                count25to49 = c3,
                count0to24 = c4,
                averagePct = avg,
                hasConductedLectures = true
            )
        }

        val subjectSummaries = subjectsMeta.mapIndexed { idx, subj ->
            val pcts = rows.map { it.subjectCells[idx].percentage }
            computeSummary(pcts, subj.conductedLectures > 0)
        }

        val totalConductedAll = subjectsMeta.sumOf { it.conductedLectures }
        val overallSummary = computeSummary(rows.map { it.overallPercentage }, totalConductedAll > 0)

        val resolvedTeacher = classTeacherName.ifBlank {
            allTeachers.find {
                it.isClassTeacher &&
                    it.assignedClassYear.equals(year, ignoreCase = true) &&
                    it.assignedClassDivision.equals(division, ignoreCase = true)
            }?.name ?: "Class Teacher"
        }

        return OfficialPeriodReportData(
            periodType = periodType.uppercase(Locale.US),
            year = year.uppercase(Locale.US),
            division = division.uppercase(Locale.US),
            classTeacherName = resolvedTeacher,
            periodSubtitle = periodSubtitle,
            startDateDisplay = startDisplay,
            endDateDisplay = endDisplay,
            subjects = subjectsMeta,
            rows = rows,
            subjectSummaries = subjectSummaries,
            overallSummary = overallSummary
        )
    }
}
