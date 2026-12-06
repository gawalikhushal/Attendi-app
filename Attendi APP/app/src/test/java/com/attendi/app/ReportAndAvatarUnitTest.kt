package com.attendi.app

import com.attendi.app.data.export.PeriodReportBuilder
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import com.attendi.app.util.AvatarUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportAndAvatarUnitTest {

    @Test
    fun avatarInitials_stripsHonorificsAndUsesFirstAndLastName() {
        assertEquals("KG", AvatarUtils.generateInitials("Prof. Khushal Gawali"))
        assertEquals("KG", AvatarUtils.generateInitials("Khushal Gawali"))
        assertEquals("PK", AvatarUtils.generateInitials("Prasad Adityaraj Kameshwar"))
        assertEquals("SK", AvatarUtils.generateInitials("Dr. Sujata S. Kumbhar"))
        assertEquals("MA", AvatarUtils.generateInitials("Mrs. Madhuri"))
        assertEquals("US", AvatarUtils.generateInitials("   "))
    }

    @Test
    fun normalizePhotoUrl_rewritesGoogleDriveLinksToThumbnails() {
        assertEquals(
            "https://drive.google.com/thumbnail?id=1ABCdef_987&sz=w400",
            AvatarUtils.normalizePhotoUrl("https://drive.google.com/file/d/1ABCdef_987/view?usp=sharing")
        )
        assertEquals(
            "https://drive.google.com/thumbnail?id=XYZ123&sz=w400",
            AvatarUtils.normalizePhotoUrl("https://drive.google.com/open?id=XYZ123")
        )
        assertNull(AvatarUtils.normalizePhotoUrl("   "))
    }

    @Test
    fun teacherAssignedSubjects_parsesOfficialCollegeFormatAndLegacyPipeFormat() {
        val officialTeacher = Teacher(
            id = 1,
            name = "Prof. Khushal Gawali",
            email = "gawalikhushal10@gmail.com",
            facultyId = "11299",
            assignedSubjectsRaw = "AAM : TYAN - A.B,C. MML : SYAN - C"
        )
        val parsed = officialTeacher.getAssignedSubjects()
        assertTrue(parsed.any { it.subjectName == "AAM" && it.year == "TY" && it.division == "A" })
        assertTrue(parsed.any { it.subjectName == "AAM" && it.year == "TY" && it.division == "B" })
        assertTrue(parsed.any { it.subjectName == "AAM" && it.year == "TY" && it.division == "C" })
        assertTrue(parsed.any { it.subjectName == "MML" && it.year == "SY" && it.division == "C" })

        val legacyTeacher = Teacher(
            id = 2,
            name = "Test Faculty",
            email = "test@zeal.edu",
            facultyId = "99999",
            assignedSubjectsRaw = "SY|D|DMS;TY|A|MAD"
        )
        val legacyParsed = legacyTeacher.getAssignedSubjects()
        assertEquals(2, legacyParsed.size)
        assertEquals("DMS", legacyParsed[0].subjectName)
        assertEquals("MAD", legacyParsed[1].subjectName)
    }

    @Test
    fun periodReportBuilder_dailyWeeklyMonthly_computesExactBucketsWithoutDoubleCounting() {
        val students = listOf(
            Student(id = 1, rollNumber = 1, enrollmentNo = "E1", name = "Student One", year = "SY", division = "D"),
            Student(id = 2, rollNumber = 2, enrollmentNo = "E2", name = "Student Two", year = "SY", division = "D"),
            Student(id = 3, rollNumber = 3, enrollmentNo = "E3", name = "Student Three", year = "SY", division = "D"),
            Student(id = 4, rollNumber = 4, enrollmentNo = "E4", name = "Student Four", year = "SY", division = "D")
        )

        // Create 4 DMS lectures on 2026-12-01 (Daily window) + 1 outside daily but inside Monthly on 2026-12-10
        val sessions = listOf(
            AttendanceSession(id = 10, date = "2026-12-01", timeSlot = "08-09", year = "SY", division = "D", subject = "DMS"),
            AttendanceSession(id = 11, date = "2026-12-01", timeSlot = "09-10", year = "SY", division = "D", subject = "DMS"),
            AttendanceSession(id = 12, date = "2026-12-01", timeSlot = "10-11", year = "SY", division = "D", subject = "DMS"),
            AttendanceSession(id = 13, date = "2026-12-01", timeSlot = "11-12", year = "SY", division = "D", subject = "DMS"),
            AttendanceSession(id = 14, date = "2026-12-10", timeSlot = "08-09", year = "SY", division = "D", subject = "MML")
        )

        // Student 1: 4/4 = 100% (75-100 bucket)
        // Student 2: 2/4 = 50% (50-74 bucket)
        // Student 3: 1/4 = 25% (25-49 bucket)
        // Student 4: 0/4 = 0% (0-24 bucket)
        val records = mutableListOf<AttendanceRecord>()
        val dailyPresentCounts = mapOf(1 to 4, 2 to 2, 3 to 1, 4 to 0)
        val dailySessionIds = listOf(10L, 11L, 12L, 13L)
        for (s in students) {
            val presentTarget = dailyPresentCounts[s.rollNumber] ?: 0
            dailySessionIds.forEachIndexed { idx, sessId ->
                records.add(
                    AttendanceRecord(
                        sessionId = sessId,
                        studentId = s.id,
                        studentRollNumber = s.rollNumber,
                        studentName = s.name,
                        isPresent = idx < presentTarget
                    )
                )
            }
            // All 4 present on 2026-12-10 MML
            records.add(
                AttendanceRecord(
                    sessionId = 14L,
                    studentId = s.id,
                    studentRollNumber = s.rollNumber,
                    studentName = s.name,
                    isPresent = true
                )
            )
        }

        // DAILY report on 2026-12-01 should only include DMS (4 lectures), NOT 2026-12-10 MML
        val daily = PeriodReportBuilder.buildReport(
            year = "SY",
            division = "D",
            periodType = "DAILY",
            referenceDateIso = "2026-12-01",
            students = students,
            allSessions = sessions,
            allRecords = records,
            allTeachers = emptyList(),
            classTeacherName = "Prof. Khushal Gawali"
        )
        assertEquals(1, daily.subjects.size)
        assertEquals("DMS", daily.subjects[0].shortCode)
        assertEquals(4, daily.subjects[0].conductedLectures)
        assertEquals(1, daily.overallSummary.count75to100)
        assertEquals(1, daily.overallSummary.count50to74)
        assertEquals(1, daily.overallSummary.count25to49)
        assertEquals(1, daily.overallSummary.count0to24)
        val bucketSum = daily.overallSummary.count75to100 +
            daily.overallSummary.count50to74 +
            daily.overallSummary.count25to49 +
            daily.overallSummary.count0to24
        assertEquals(students.size, bucketSum)

        // WEEKLY report ending 2026-12-01 (7-day window 2026-11-25..2026-12-01) excludes 2026-12-10
        val weekly = PeriodReportBuilder.buildReport(
            year = "SY",
            division = "D",
            periodType = "WEEKLY",
            referenceDateIso = "2026-12-01",
            students = students,
            allSessions = sessions,
            allRecords = records,
            allTeachers = emptyList()
        )
        assertEquals(4, weekly.subjects.first().conductedLectures)

        // MONTHLY report for 2026-12 includes BOTH DMS (4) and MML (1) -> Total = 5 lectures
        val monthly = PeriodReportBuilder.buildReport(
            year = "SY",
            division = "D",
            periodType = "MONTHLY",
            referenceDateIso = "2026-12-01",
            students = students,
            allSessions = sessions,
            allRecords = records,
            allTeachers = emptyList()
        )
        assertEquals(2, monthly.subjects.size)
        assertEquals(5, monthly.rows[0].totalConducted)
        assertEquals(5, monthly.rows[0].totalAttended)
        assertEquals(100.0, monthly.rows[0].overallPercentage, 0.01)
    }
}
