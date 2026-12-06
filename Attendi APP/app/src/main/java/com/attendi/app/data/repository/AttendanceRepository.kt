package com.attendi.app.data.repository

import com.attendi.app.data.db.AttendanceDao
import com.attendi.app.data.db.InitialData
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.ClassSubject
import com.attendi.app.data.model.MisbehaviorIncident
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import com.attendi.app.data.network.AttendanceApiClient
import com.attendi.app.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AttendanceRepository(
    private val attendanceDao: AttendanceDao,
    private val preferences: AppPreferences? = null
) {

    fun getStudentsByClass(year: String, division: String): Flow<List<Student>> {
        return attendanceDao.getStudentsByClass(year, division)
    }

    fun getAllStudents(): Flow<List<Student>> {
        return attendanceDao.getAllStudents()
    }

    suspend fun insertStudent(student: Student): Long = withContext(Dispatchers.IO) {
        attendanceDao.insertStudent(student)
    }

    suspend fun insertStudentWithCloud(student: Student, serverUrl: String): Long = withContext(Dispatchers.IO) {
        val id = attendanceDao.insertStudent(student)
        val stWithId = if (student.id == 0L) student.copy(id = id) else student
        if (serverUrl.isNotBlank()) {
            val res = AttendanceApiClient.pushStudent(serverUrl, stWithId)
            val remoteId = res.getOrNull() ?: 0L
            if (remoteId > 0L) {
                attendanceDao.updateStudentRemoteId(id, remoteId)
            }
        }
        id
    }

    suspend fun updateStudentWithCloud(student: Student, serverUrl: String) = withContext(Dispatchers.IO) {
        attendanceDao.updateStudent(student)
        if (serverUrl.isNotBlank()) {
            val res = AttendanceApiClient.pushStudent(serverUrl, student)
            val remoteId = res.getOrNull() ?: 0L
            if (remoteId > 0L && student.remoteId == 0L) {
                attendanceDao.updateStudentRemoteId(student.id, remoteId)
            }
        }
    }

    suspend fun deleteStudentWithCloud(student: Student, serverUrl: String) = withContext(Dispatchers.IO) {
        attendanceDao.deleteStudent(student)
        val rId = if (student.remoteId > 0) student.remoteId else student.id
        if (serverUrl.isNotBlank() && rId > 0) {
            AttendanceApiClient.deleteStudentRemote(serverUrl, rId)
        }
    }

    /**
     * Master Multi-Device Central Cloud Synchronization
     * - Pulls updated Students, Teachers, Attendance Sessions & Disciplinary Warnings
     * - Smart-merges data to prevent duplicate records and foreign-key corruption
     * - Automatically pushes any offline pending attendance sessions
     */
    suspend fun syncAllWithCentralServer(serverUrl: String, forceFull: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (serverUrl.isBlank()) return@withContext Result.failure(Exception("Server URL is empty"))
            val cleanUrl = serverUrl.trimEnd('/')

            // 1. Check Version Info from Central Server
            val versionsResult = AttendanceApiClient.fetchSyncVersions(cleanUrl)
            if (versionsResult.isFailure) {
                return@withContext Result.failure(versionsResult.exceptionOrNull() ?: Exception("Central server unreachable"))
            }
            val serverVersions = versionsResult.getOrNull() ?: emptyMap()

            val remoteStuVer = serverVersions["students"] ?: 1
            val remoteTchVer = serverVersions["teachers"] ?: 1
            val remoteAttVer = serverVersions["attendance"] ?: 1
            val remoteMisVer = serverVersions["misbehavior"] ?: 1
            val remoteSetVer = serverVersions["settings"] ?: 1

            val localStuVer = preferences?.studentsVersion ?: 0
            val localTchVer = preferences?.teachersVersion ?: 0
            val localAttVer = preferences?.attendanceVersion ?: 0
            val localMisVer = preferences?.misbehaviorVersion ?: 0
            val localSetVer = preferences?.settingsVersion ?: 0

            var syncedStudents = 0
            var syncedTeachers = 0
            var syncedSessions = 0
            var syncedWarnings = 0

            // 1b. Sync Centralized Settings (Master Sheet & Webhook URL)
            if (forceFull || remoteSetVer > localSetVer || localSetVer == 0) {
                val settingsResult = AttendanceApiClient.fetchRemoteSettings(cleanUrl)
                if (settingsResult.isSuccess) {
                    val map = settingsResult.getOrNull() ?: emptyMap()
                    map["google_sheets_webhook_url"]?.let { if (it.isNotBlank()) preferences?.googleSheetWebhookUrl = it }
                    map["master_spreadsheet_url"]?.let { if (it.isNotBlank()) preferences?.masterSpreadsheetUrl = it }
                    preferences?.settingsVersion = remoteSetVer
                }
            }

            // 2. Sync Students if server version has bumped or forced
            if (forceFull || remoteStuVer > localStuVer || localStuVer == 0) {
                val studentsResult = AttendanceApiClient.fetchRemoteStudents(cleanUrl)
                if (studentsResult.isSuccess) {
                    val remoteStudents = studentsResult.getOrNull() ?: emptyList()
                    val existingLocal = attendanceDao.getAllStudents().first()
                    val localMap = existingLocal.associateBy { "${it.year}_${it.division}_${it.rollNumber}" }
                    val localEnrollMap = existingLocal.filter { !it.enrollmentNo.isNullOrBlank() }.associateBy { it.enrollmentNo }

                    for (rs in remoteStudents) {
                        val key = "${rs.year}_${rs.division}_${rs.rollNumber}"
                        val match = localMap[key] ?: (if (!rs.enrollmentNo.isNullOrBlank()) localEnrollMap[rs.enrollmentNo] else null)
                        if (match != null) {
                            // Smart-update preserving local primary key
                            attendanceDao.updateStudent(
                                rs.copy(id = match.id)
                            )
                        } else {
                            // Insert new student
                            attendanceDao.insertStudent(rs.copy(id = 0L))
                        }
                    }

                    // Prune local obsolete students not present in central roster
                    val remoteKeys = remoteStudents.map { "${it.year}_${it.division}_${it.rollNumber}" }.toSet()
                    val remoteEnrolls = remoteStudents.mapNotNull { it.enrollmentNo?.ifBlank { null } }.toSet()
                    for (loc in existingLocal) {
                        val locKey = "${loc.year}_${loc.division}_${loc.rollNumber}"
                        val locEnroll = loc.enrollmentNo?.ifBlank { null }
                        if (locKey !in remoteKeys && (locEnroll == null || locEnroll !in remoteEnrolls)) {
                            attendanceDao.deleteStudent(loc)
                        }
                    }

                    syncedStudents = remoteStudents.size
                    preferences?.studentsVersion = remoteStuVer
                }
            }

            // 3. Sync Teachers if version bumped or forced
            if (forceFull || remoteTchVer > localTchVer || localTchVer == 0) {
                val teachersResult = AttendanceApiClient.fetchRemoteTeachers(cleanUrl)
                if (teachersResult.isSuccess) {
                    val remoteTeachers = teachersResult.getOrNull() ?: emptyList()
                    val existingTeachers = attendanceDao.getAllTeachers().first()
                    val teacherEmailMap = existingTeachers.associateBy { it.email.lowercase().trim() }

                    for (rt in remoteTeachers) {
                        val existing = teacherEmailMap[rt.email.lowercase().trim()]
                        if (existing != null) {
                            // Smart update preserving local primary key
                            attendanceDao.updateTeacher(
                                rt.copy(id = existing.id)
                            )
                        } else {
                            attendanceDao.insertTeacher(rt.copy(id = 0L))
                        }
                    }

                    // Prune local obsolete faculty not present in central roster
                    val remoteEmails = remoteTeachers.map { it.email.lowercase().trim() }.toSet()
                    for (loc in existingTeachers) {
                        if (loc.email.lowercase().trim() !in remoteEmails) {
                            attendanceDao.deleteTeacher(loc)
                        }
                    }

                    syncedTeachers = remoteTeachers.size
                    preferences?.teachersVersion = remoteTchVer
                }
            }

            // 4. Sync Attendance Sessions & Records if version bumped or forced
            if (forceFull || remoteAttVer > localAttVer || localAttVer == 0) {
                val attendanceResult = AttendanceApiClient.fetchRemoteAttendance(cleanUrl)
                if (attendanceResult.isSuccess) {
                    val localStudents = attendanceDao.getAllStudents().first()
                    val studentLookup = localStudents.associateBy { "${it.year}_${it.division}_${it.rollNumber}" }
                    val remoteIdLookup = localStudents.filter { it.remoteId > 0 }.associateBy { it.remoteId }

                    val remotePairs = attendanceResult.getOrNull() ?: emptyList()
                    for ((session, records) in remotePairs) {
                        val existing = (if (session.syncUuid.isNotBlank()) attendanceDao.findSessionBySyncUuid(session.syncUuid) else null)
                            ?: attendanceDao.findMatchingSession(
                                year = session.year,
                                division = session.division,
                                subject = session.subject,
                                date = session.date,
                                timeSlot = session.timeSlot
                            )
                        val sessionId = if (existing != null) {
                            attendanceDao.updateAttendanceSession(
                                session.copy(id = existing.id, isSynced = true)
                            )
                            existing.id
                        } else {
                            attendanceDao.insertSession(session.copy(id = 0L, isSynced = true))
                        }

                        if (records.isNotEmpty()) {
                            attendanceDao.deleteRecordsForSession(sessionId)
                            val recordsWithLocalIds = records.map { rec ->
                                val key = "${session.year}_${session.division}_${rec.studentRollNumber}"
                                val localStudent = remoteIdLookup[rec.studentId] ?: studentLookup[key]
                                rec.copy(
                                    id = 0L,
                                    sessionId = sessionId,
                                    studentId = localStudent?.id ?: rec.studentId
                                )
                            }
                            attendanceDao.insertRecords(recordsWithLocalIds)
                        }
                    }
                    syncedSessions = remotePairs.size
                    preferences?.attendanceVersion = remoteAttVer
                }
            }

            // 5. Sync Disciplinary Warnings / Misbehavior Incidents
            if (forceFull || remoteMisVer > localMisVer || localMisVer == 0) {
                val warningsResult = AttendanceApiClient.fetchRemoteMisbehavior(cleanUrl)
                if (warningsResult.isSuccess) {
                    val remoteWarnings = warningsResult.getOrNull() ?: emptyList()
                    for (rw in remoteWarnings) {
                        val existing = attendanceDao.getIncidentByStudentId(rw.studentId)
                        if (existing != null) {
                            attendanceDao.updateMisbehavior(rw.copy(id = existing.id))
                        } else {
                            attendanceDao.insertMisbehavior(rw.copy(id = 0L))
                        }
                    }
                    syncedWarnings = remoteWarnings.size
                    preferences?.misbehaviorVersion = remoteMisVer
                }
            }

            // 6. Push any locally unsynced attendance sessions to server
            val pendingCount = syncAllPendingSessions(cleanUrl, preferences?.googleSheetWebhookUrl)

            Result.success("Central Sync: $syncedStudents students, $syncedTeachers faculty, $syncedSessions sessions, $syncedWarnings warnings synced ($pendingCount offline uploaded)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun insertStudents(students: List<Student>) = withContext(Dispatchers.IO) {
        attendanceDao.insertStudents(students)
    }

    suspend fun clearStudentsInClass(year: String, division: String) = withContext(Dispatchers.IO) {
        attendanceDao.clearStudentsInClass(year, division)
    }

    suspend fun updateStudent(student: Student) = withContext(Dispatchers.IO) {
        attendanceDao.updateStudent(student)
    }

    suspend fun deleteStudent(student: Student) = withContext(Dispatchers.IO) {
        attendanceDao.deleteStudent(student)
    }

    suspend fun saveAttendanceSession(
        session: AttendanceSession,
        records: List<AttendanceRecord>
    ): Long = withContext(Dispatchers.IO) {
        val sessionId = attendanceDao.insertSession(session)
        val recordsWithSessionId = records.map { it.copy(sessionId = sessionId) }
        attendanceDao.insertRecords(recordsWithSessionId)
        sessionId
    }

    suspend fun updateSessionRecords(
        session: AttendanceSession,
        records: List<AttendanceRecord>
    ) = withContext(Dispatchers.IO) {
        val present = records.count { it.isPresent }
        val absent = records.size - present
        val updatedSession = session.copy(
            presentCount = present,
            absentCount = absent,
            isSynced = false
        )
        attendanceDao.updateAttendanceSession(updatedSession)
        attendanceDao.updateAttendanceRecords(records)
    }

    fun getAllSessions(): Flow<List<AttendanceSession>> {
        return attendanceDao.getAllSessions()
    }

    fun getSessionRecords(sessionId: Long): Flow<List<AttendanceRecord>> {
        return attendanceDao.getSessionRecords(sessionId)
    }

    suspend fun getSessionRecordsList(sessionId: Long): List<AttendanceRecord> = withContext(Dispatchers.IO) {
        attendanceDao.getSessionRecordsList(sessionId)
    }

    suspend fun deleteSession(sessionId: Long) = withContext(Dispatchers.IO) {
        attendanceDao.deleteSession(sessionId)
    }

    suspend fun updateSessionSyncStatus(sessionId: Long, isSynced: Boolean) = withContext(Dispatchers.IO) {
        attendanceDao.updateSessionSyncStatus(sessionId, isSynced)
    }

    suspend fun syncSessionToCloud(
        sessionId: Long,
        serverUrl: String,
        sheetsWebhookUrl: String?,
        teacherName: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val records = attendanceDao.getSessionRecordsList(sessionId)
            val sessions = attendanceDao.getAllSessions().first()
            val session = sessions.find { it.id == sessionId }
                ?: return@withContext Result.failure(Exception("Session not found"))

            val classStudents = attendanceDao.getStudentsByClass(session.year, session.division).first()

            // Primary path: Central FastAPI Server persists atomically + queues Google Sheets outbox asynchronously
            if (serverUrl.isNotBlank()) {
                val apiResult = AttendanceApiClient.syncWithFastApi(
                    serverUrl = serverUrl,
                    session = session,
                    records = records,
                    students = classStudents,
                    teacherName = teacherName,
                    sheetsWebhookUrl = sheetsWebhookUrl
                )
                if (apiResult.isSuccess) {
                    val remoteSessId = apiResult.getOrNull() ?: 0L
                    attendanceDao.updateSessionSyncStatus(sessionId, true)
                    if (remoteSessId > 0L) {
                        attendanceDao.updateSessionRemoteId(sessionId, remoteSessId)
                    }
                    return@withContext Result.success("Saved to Central DB & queued for Google Sheets!")
                }
            }

            // Offline-server fallback ONLY if no central server URL is configured
            if (serverUrl.isBlank() && !sheetsWebhookUrl.isNullOrBlank()) {
                val sheetsResult = AttendanceApiClient.syncWithGoogleSheets(sheetsWebhookUrl, session, records, classStudents)
                if (sheetsResult.isSuccess) {
                    attendanceDao.updateSessionSyncStatus(sessionId, true)
                    return@withContext sheetsResult
                }
            }

            Result.failure(Exception("Offline: Saved locally and will auto-sync when central server reconnects."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAllPendingSessions(
        serverUrl: String,
        sheetsWebhookUrl: String?,
        teacherName: String = ""
    ): Int = withContext(Dispatchers.IO) {
        val pendingSessions = attendanceDao.getUnsyncedSessions()
        var syncedCount = 0
        for (session in pendingSessions) {
            val result = syncSessionToCloud(session.id, serverUrl, sheetsWebhookUrl, teacherName)
            if (result.isSuccess) {
                syncedCount++
            }
        }
        syncedCount
    }

    // --- Student Search ---
    fun searchStudentsInClass(year: String, division: String, query: String): Flow<List<Student>> {
        return attendanceDao.searchStudentsInClass(year, division, query)
    }

    fun searchAllStudents(query: String): Flow<List<Student>> {
        return attendanceDao.searchAllStudents(query)
    }

    suspend fun getStudentById(studentId: Long): Student? = withContext(Dispatchers.IO) {
        attendanceDao.getStudentById(studentId)
    }

    // --- Teachers & User Access Management ---
    fun getAllTeachers(): Flow<List<Teacher>> {
        return attendanceDao.getAllTeachers()
    }

    suspend fun getTeacherByEmail(email: String): Teacher? = withContext(Dispatchers.IO) {
        attendanceDao.getTeacherByEmail(email)
    }

    suspend fun getTeacherById(id: Long): Teacher? = withContext(Dispatchers.IO) {
        attendanceDao.getTeacherById(id)
    }

    suspend fun insertTeacher(teacher: Teacher): Long = withContext(Dispatchers.IO) {
        attendanceDao.insertTeacher(teacher)
    }

    suspend fun updateTeacher(teacher: Teacher) = withContext(Dispatchers.IO) {
        attendanceDao.updateTeacher(teacher)
    }

    suspend fun upsertSyncedTeacher(teacher: Teacher): Teacher = withContext(Dispatchers.IO) {
        val existing = attendanceDao.getTeacherByEmail(teacher.email.lowercase().trim())
        if (existing != null) {
            val updated = teacher.copy(id = existing.id)
            attendanceDao.updateTeacher(updated)
            updated
        } else {
            val id = attendanceDao.insertTeacher(teacher.copy(id = 0L))
            teacher.copy(id = id)
        }
    }

    suspend fun insertTeacherWithCloud(teacher: Teacher, serverUrl: String): Long = withContext(Dispatchers.IO) {
        val id = attendanceDao.insertTeacher(teacher)
        val tWithId = if (teacher.id == 0L) teacher.copy(id = id) else teacher
        if (serverUrl.isNotBlank()) {
            val res = AttendanceApiClient.pushTeacher(serverUrl, tWithId)
            val remoteId = res.getOrNull() ?: 0L
            if (remoteId > 0L) {
                attendanceDao.updateTeacherRemoteId(id, remoteId)
            }
        }
        id
    }

    suspend fun updateTeacherAccessWithCloud(teacher: Teacher, isGranted: Boolean, serverUrl: String) = withContext(Dispatchers.IO) {
        attendanceDao.updateTeacherAccess(teacher.id, isGranted)
        val rId = if (teacher.remoteId > 0) teacher.remoteId else teacher.id
        if (serverUrl.isNotBlank()) {
            AttendanceApiClient.updateTeacherAccessRemote(serverUrl, rId, isGranted, teacher.email)
        }
    }

    suspend fun deleteTeacherWithCloud(teacher: Teacher, serverUrl: String) = withContext(Dispatchers.IO) {
        attendanceDao.deleteTeacher(teacher)
        val rId = if (teacher.remoteId > 0) teacher.remoteId else teacher.id
        if (serverUrl.isNotBlank() && rId > 0) {
            AttendanceApiClient.deleteTeacherRemote(serverUrl, rId)
        }
    }

    suspend fun updateTeacherAccess(id: Long, isGranted: Boolean) = withContext(Dispatchers.IO) {
        attendanceDao.updateTeacherAccess(id, isGranted)
    }

    suspend fun updateClassTeacherAssignment(id: Long, isClassTeacher: Boolean, year: String?, div: String?) = withContext(Dispatchers.IO) {
        attendanceDao.updateClassTeacherAssignment(id, isClassTeacher, year, div)
    }

    suspend fun updateTeacherSubjects(id: Long, subjectsRaw: String) = withContext(Dispatchers.IO) {
        attendanceDao.updateTeacherSubjects(id, subjectsRaw)
    }

    // --- Misbehavior Incidents & Single-Record Warning Tracking ---
    suspend fun insertMisbehavior(incident: MisbehaviorIncident): Long = withContext(Dispatchers.IO) {
        recordOrIncrementWarning(incident)
    }

    suspend fun recordOrIncrementWarning(incident: MisbehaviorIncident): Long = withContext(Dispatchers.IO) {
        val existing = attendanceDao.getIncidentByStudentId(incident.studentId)
        if (existing != null) {
            val updated = existing.copy(
                warningCount = existing.warningCount + 1,
                incidentType = incident.incidentType,
                severity = incident.severity,
                remarks = incident.remarks,
                reportedBy = incident.reportedBy,
                date = incident.date,
                timeSlot = incident.timeSlot,
                zprn = incident.zprn.ifBlank { existing.zprn },
                timestamp = System.currentTimeMillis()
            )
            attendanceDao.updateMisbehavior(updated)
            existing.id
        } else {
            attendanceDao.insertMisbehavior(incident.copy(warningCount = 1))
        }
    }

    suspend fun recordOrIncrementWarningWithCloud(incident: MisbehaviorIncident, serverUrl: String): Long = withContext(Dispatchers.IO) {
        val id = recordOrIncrementWarning(incident)
        if (serverUrl.isNotBlank()) {
            AttendanceApiClient.pushMisbehavior(serverUrl, incident)
        }
        id
    }

    suspend fun deleteMisbehaviorWithCloud(incident: MisbehaviorIncident, serverUrl: String) = withContext(Dispatchers.IO) {
        attendanceDao.deleteMisbehavior(incident)
        val rId = if (incident.remoteId > 0) incident.remoteId else incident.id
        if (serverUrl.isNotBlank() && rId > 0) {
            AttendanceApiClient.deleteMisbehaviorRemote(serverUrl, rId)
        }
    }

    suspend fun findDuplicateStudent(year: String, division: String, rollNumber: Int, zprn: String): Student? = withContext(Dispatchers.IO) {
        attendanceDao.findDuplicateStudent(year, division, rollNumber, zprn)
    }

    fun getAllMisbehaviors(): Flow<List<MisbehaviorIncident>> {
        return attendanceDao.getAllMisbehaviors()
    }

    fun getMisbehaviorsByClass(year: String, division: String): Flow<List<MisbehaviorIncident>> {
        return attendanceDao.getMisbehaviorsByClass(year, division)
    }

    fun getMisbehaviorsByStudent(studentId: Long): Flow<List<MisbehaviorIncident>> {
        return attendanceDao.getMisbehaviorsByStudent(studentId)
    }

    suspend fun deleteMisbehavior(incident: MisbehaviorIncident) = withContext(Dispatchers.IO) {
        attendanceDao.deleteMisbehavior(incident)
    }

    // --- Class Subjects (HoD Management) ---
    suspend fun insertSubject(subject: ClassSubject): Long = withContext(Dispatchers.IO) {
        attendanceDao.insertSubject(subject)
    }

    fun getSubjectsByClass(year: String, division: String): Flow<List<ClassSubject>> {
        return attendanceDao.getSubjectsByClass(year, division)
    }

    fun getAllSubjects(): Flow<List<ClassSubject>> {
        return attendanceDao.getAllSubjects()
    }

    suspend fun deleteSubject(subject: ClassSubject) = withContext(Dispatchers.IO) {
        attendanceDao.deleteSubject(subject)
    }

    // --- Analytics Retrieval ---
    fun getTodaySessions(date: String): Flow<List<AttendanceSession>> {
        return attendanceDao.getTodaySessions(date)
    }

    fun getSessionsByClass(year: String, division: String): Flow<List<AttendanceSession>> {
        return attendanceDao.getSessionsByClass(year, division)
    }

    fun getAllRecords(): Flow<List<AttendanceRecord>> {
        return attendanceDao.getAllRecords()
    }

    fun getRecordsByStudent(studentId: Long): Flow<List<AttendanceRecord>> {
        return attendanceDao.getRecordsByStudent(studentId)
    }

    suspend fun checkAndSeedInitialData() = withContext(Dispatchers.IO) {
        val count = attendanceDao.getStudentCount("SY", "A")
        if (count == 0) {
            attendanceDao.insertStudents(InitialData.sampleStudents)
            attendanceDao.insertSubjects(InitialData.sampleSubjects)
            for (incident in InitialData.sampleMisbehaviors) {
                attendanceDao.insertMisbehavior(incident)
            }
        }
        val teacherCount = attendanceDao.getTeacherCount()
        if (teacherCount == 0) {
            attendanceDao.insertTeachers(InitialData.sampleTeachers)
        }
    }
}
