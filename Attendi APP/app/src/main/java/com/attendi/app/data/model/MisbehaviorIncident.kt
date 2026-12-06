package com.attendi.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "misbehavior_incidents")
data class MisbehaviorIncident(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long = 0L,
    val studentId: Long,
    val studentName: String,
    val studentRollNumber: Int,
    val zprn: String = "",
    val year: String,
    val division: String,
    val subject: String,
    val date: String,
    val timeSlot: String,
    val incidentType: String, // e.g. "Lecture Bunking", "Classroom Disturbance", "Late Coming", "Phone Usage", "Insubordination"
    val severity: String,     // e.g. "Verbal Caution", "Formal Written Warning", "Critical Notice"
    val remarks: String,
    val reportedBy: String,
    val warningCount: Int = 1, // Increments per incident for the same student
    val timestamp: Long = System.currentTimeMillis()
)
