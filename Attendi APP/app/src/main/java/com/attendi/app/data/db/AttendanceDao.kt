package com.attendi.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.ClassSubject
import com.attendi.app.data.model.MisbehaviorIncident
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {

    // --- Students ---
    @Query("SELECT * FROM students WHERE year = :year AND division = :division ORDER BY rollNumber ASC")
    fun getStudentsByClass(year: String, division: String): Flow<List<Student>>

    @Query("SELECT * FROM students ORDER BY year ASC, division ASC, rollNumber ASC")
    fun getAllStudents(): Flow<List<Student>>

    @Query("SELECT * FROM students WHERE (name LIKE '%' || :query || '%' OR CAST(rollNumber AS TEXT) LIKE '%' || :query || '%') AND year = :year AND division = :division ORDER BY rollNumber ASC")
    fun searchStudentsInClass(year: String, division: String, query: String): Flow<List<Student>>

    @Query("SELECT * FROM students WHERE name LIKE '%' || :query || '%' OR CAST(rollNumber AS TEXT) LIKE '%' || :query || '%' ORDER BY year ASC, division ASC, rollNumber ASC")
    fun searchAllStudents(query: String): Flow<List<Student>>

    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    suspend fun getStudentById(studentId: Long): Student?

    @Query("SELECT COUNT(*) FROM students WHERE year = :year AND division = :division")
    suspend fun getStudentCount(year: String, division: String): Int

    @Query("SELECT * FROM students WHERE year = :year AND division = :division AND (rollNumber = :rollNumber OR (enrollmentNo IS NOT NULL AND enrollmentNo != '' AND enrollmentNo = :zprn)) LIMIT 1")
    suspend fun findDuplicateStudent(year: String, division: String, rollNumber: Int, zprn: String): Student?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: Student): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<Student>)

    @Update
    suspend fun updateStudent(student: Student)

    @Delete
    suspend fun deleteStudent(student: Student)

    @Query("DELETE FROM students WHERE year = :year AND division = :division")
    suspend fun clearStudentsInClass(year: String, division: String)

    // --- Teachers & User Management ---
    @Query("SELECT * FROM teachers ORDER BY name ASC")
    fun getAllTeachers(): Flow<List<Teacher>>

    @Query("SELECT * FROM teachers WHERE email = :email LIMIT 1")
    suspend fun getTeacherByEmail(email: String): Teacher?

    @Query("SELECT * FROM teachers WHERE id = :id LIMIT 1")
    suspend fun getTeacherById(id: Long): Teacher?

    @Query("SELECT COUNT(*) FROM teachers")
    suspend fun getTeacherCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeacher(teacher: Teacher): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeachers(teachers: List<Teacher>)

    @Update
    suspend fun updateTeacher(teacher: Teacher)

    @Delete
    suspend fun deleteTeacher(teacher: Teacher)

    @Query("UPDATE teachers SET isAccessGranted = :isGranted WHERE id = :id")
    suspend fun updateTeacherAccess(id: Long, isGranted: Boolean)

    @Query("UPDATE teachers SET isClassTeacher = :isClassTeacher, assignedClassYear = :year, assignedClassDivision = :div WHERE id = :id")
    suspend fun updateClassTeacherAssignment(id: Long, isClassTeacher: Boolean, year: String?, div: String?)

    @Query("UPDATE teachers SET assignedSubjectsRaw = :subjectsRaw WHERE id = :id")
    suspend fun updateTeacherSubjects(id: Long, subjectsRaw: String)

    // --- Attendance Sessions & Records ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: AttendanceSession): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<AttendanceSession>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<AttendanceRecord>)

    @Query("SELECT * FROM attendance_sessions WHERE syncUuid = :syncUuid LIMIT 1")
    suspend fun findSessionBySyncUuid(syncUuid: String): AttendanceSession?

    @Query("SELECT * FROM attendance_sessions WHERE date = :date AND timeSlot = :timeSlot AND subject = :subject AND year = :year AND division = :division LIMIT 1")
    suspend fun findMatchingSession(year: String, division: String, subject: String, date: String, timeSlot: String): AttendanceSession?

    @Query("UPDATE students SET remoteId = :remoteId WHERE id = :localId")
    suspend fun updateStudentRemoteId(localId: Long, remoteId: Long)

    @Query("UPDATE teachers SET remoteId = :remoteId WHERE id = :localId")
    suspend fun updateTeacherRemoteId(localId: Long, remoteId: Long)

    @Query("UPDATE attendance_sessions SET remoteId = :remoteId WHERE id = :localId")
    suspend fun updateSessionRemoteId(localId: Long, remoteId: Long)

    @Query("DELETE FROM attendance_records WHERE sessionId = :sessionId")
    suspend fun deleteRecordsForSession(sessionId: Long)

    @Query("SELECT * FROM attendance_sessions ORDER BY timestamp DESC")
    fun getAllSessions(): Flow<List<AttendanceSession>>

    @Query("SELECT * FROM attendance_sessions WHERE year = :year AND division = :division ORDER BY timestamp DESC")
    fun getSessionsByClass(year: String, division: String): Flow<List<AttendanceSession>>

    @Query("SELECT * FROM attendance_sessions WHERE date = :date ORDER BY timestamp DESC")
    fun getTodaySessions(date: String): Flow<List<AttendanceSession>>

    @Query("SELECT * FROM attendance_records WHERE sessionId = :sessionId ORDER BY studentRollNumber ASC")
    fun getSessionRecords(sessionId: Long): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records WHERE sessionId = :sessionId ORDER BY studentRollNumber ASC")
    suspend fun getSessionRecordsList(sessionId: Long): List<AttendanceRecord>

    @Update
    suspend fun updateAttendanceSession(session: AttendanceSession)

    @Update
    suspend fun updateAttendanceRecords(records: List<AttendanceRecord>)

    @Query("SELECT * FROM attendance_records WHERE studentId = :studentId")
    fun getRecordsByStudent(studentId: Long): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records")
    fun getAllRecords(): Flow<List<AttendanceRecord>>

    @Query("UPDATE attendance_sessions SET isSynced = :isSynced WHERE id = :sessionId")
    suspend fun updateSessionSyncStatus(sessionId: Long, isSynced: Boolean)

    @Query("SELECT * FROM attendance_sessions WHERE isSynced = 0 ORDER BY timestamp ASC")
    suspend fun getUnsyncedSessions(): List<AttendanceSession>

    @Query("DELETE FROM attendance_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    // --- Misbehavior & Disciplinary Warnings ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMisbehavior(incident: MisbehaviorIncident): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMisbehaviors(incidents: List<MisbehaviorIncident>)

    @Update
    suspend fun updateMisbehavior(incident: MisbehaviorIncident)

    @Query("DELETE FROM misbehavior_incidents WHERE id = :id")
    suspend fun deleteMisbehaviorById(id: Long)

    @Query("SELECT * FROM misbehavior_incidents WHERE studentId = :studentId LIMIT 1")
    suspend fun getIncidentByStudentId(studentId: Long): MisbehaviorIncident?

    @Query("SELECT * FROM misbehavior_incidents ORDER BY timestamp DESC")
    fun getAllMisbehaviors(): Flow<List<MisbehaviorIncident>>

    @Query("SELECT * FROM misbehavior_incidents WHERE year = :year AND division = :division ORDER BY timestamp DESC")
    fun getMisbehaviorsByClass(year: String, division: String): Flow<List<MisbehaviorIncident>>

    @Query("SELECT * FROM misbehavior_incidents WHERE studentId = :studentId ORDER BY timestamp DESC")
    fun getMisbehaviorsByStudent(studentId: Long): Flow<List<MisbehaviorIncident>>

    @Delete
    suspend fun deleteMisbehavior(incident: MisbehaviorIncident)

    // --- Class Subjects (HoD Management) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: ClassSubject): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(subjects: List<ClassSubject>)

    @Query("SELECT * FROM class_subjects WHERE year = :year AND division = :division ORDER BY subjectName ASC")
    fun getSubjectsByClass(year: String, division: String): Flow<List<ClassSubject>>

    @Query("SELECT * FROM class_subjects ORDER BY year ASC, division ASC, subjectName ASC")
    fun getAllSubjects(): Flow<List<ClassSubject>>

    @Delete
    suspend fun deleteSubject(subject: ClassSubject)
}
