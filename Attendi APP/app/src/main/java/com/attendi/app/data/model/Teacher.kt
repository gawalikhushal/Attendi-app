package com.attendi.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.attendi.app.util.AvatarUtils

data class AssignedSubjectItem(
    val year: String,
    val division: String,
    val subjectName: String
)

@Entity(tableName = "teachers")
data class Teacher(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long = 0L,
    val name: String,
    val facultyId: String = "",
    val email: String,
    val password: String = "",
    val phone: String = "",
    val department: String = "Artificial Intelligence & Machine Learning",
    val designation: String = "Assistant Professor",
    val photoUri: String? = null,
    val isAccessGranted: Boolean = true,
    val isClassTeacher: Boolean = false,
    val assignedClassYear: String? = "SY",
    val assignedClassDivision: String? = "A",
    // Encoded as "Year|Division|SubjectName;Year|Division|SubjectName"
    val assignedSubjectsRaw: String = ""
) {
    fun getAssignedSubjects(): List<AssignedSubjectItem> {
        if (assignedSubjectsRaw.isBlank()) return emptyList()
        val result = mutableListOf<AssignedSubjectItem>()

        // Format 1: Pipe-delimited ("SY|D|RIS -SML;SY|D|STP")
        if (assignedSubjectsRaw.contains("|")) {
            assignedSubjectsRaw.split(";").forEach { entry ->
                val parts = entry.split("|")
                if (parts.size >= 3) {
                    result.add(
                        AssignedSubjectItem(
                            year = parts[0].trim(),
                            division = parts[1].trim(),
                            subjectName = parts[2].trim()
                        )
                    )
                }
            }
            if (result.isNotEmpty()) return result
        }

        // Format 2: College timetable string ("AAM : TYAN - A.B,C. MML : SYAN - C")
        val pattern = Regex("([A-Za-z0-9/\\s-]+?)\\s*:\\s*(FY|SY|TY)\\s*(?:AN)?\\s*[-–\\s]*([A-F.,\\s]+)", RegexOption.IGNORE_CASE)
        pattern.findAll(assignedSubjectsRaw).forEach { m ->
            val subj = m.groupValues[1].trim().trimStart('.', ',', ' ')
            val yr = m.groupValues[2].uppercase()
            val divsRaw = m.groupValues[3].uppercase()
            val divs = Regex("[A-F]").findAll(divsRaw).map { it.value }.distinct().toList()
            for (d in divs) {
                if (subj.isNotBlank()) {
                    result.add(AssignedSubjectItem(year = yr, division = d, subjectName = subj))
                }
            }
        }
        return result
    }

    val initials: String
        get() = AvatarUtils.generateInitials(name, "FA")
}
