package com.attendi.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class Student(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long = 0L,
    val rollNumber: Int,
    val name: String,
    val enrollmentNo: String? = null, // ZPRN (University / Registration Number)
    val year: String, // "FY", "SY", "TY"
    val division: String, // "A", "B", "C", "D", "E", "F"
    val photoUri: String? = null,
    val gender: String = "M", // "M", "F", or "O"
    val contact: String? = null, // Student Phone
    val parentContact: String? = null, // Father Phone / Parent Phone
    val motherContact: String? = null // Mother Phone
) {
    // Official Field Aliases
    val zprn: String
        get() = enrollmentNo ?: ""

    val studentPhone: String
        get() = contact ?: ""

    val fatherPhone: String
        get() = parentContact ?: ""

    val motherPhone: String
        get() = motherContact ?: ""
}
