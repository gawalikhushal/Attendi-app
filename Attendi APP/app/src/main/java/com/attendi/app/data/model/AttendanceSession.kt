package com.attendi.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "attendance_sessions")
data class AttendanceSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long = 0L,
    val syncUuid: String = UUID.randomUUID().toString(),
    val year: String,
    val division: String,
    val subject: String,
    val date: String,
    val timeSlot: String = "08:00 AM - 09:00 AM",
    val timestamp: Long = System.currentTimeMillis(),
    val totalStudents: Int = 0,
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val isSynced: Boolean = false
) {
    val attendancePercentage: Float
        get() = if (totalStudents > 0) (presentCount.toFloat() / totalStudents) * 100f else 0f
}
