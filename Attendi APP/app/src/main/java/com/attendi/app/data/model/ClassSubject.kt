package com.attendi.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "class_subjects")
data class ClassSubject(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val year: String,
    val division: String,
    val subjectName: String,
    val subjectCode: String = "",
    val teacherName: String = ""
)
