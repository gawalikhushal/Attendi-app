package com.attendi.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.ClassSubject
import com.attendi.app.data.model.MisbehaviorIncident
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import com.attendi.app.data.model.UserRole
import com.attendi.app.data.network.AttendanceApiClient
import com.attendi.app.data.preferences.AppPreferences
import com.attendi.app.data.repository.AttendanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudentAttendanceStat(
    val student: Student,
    val totalLectures: Int,
    val attendedLectures: Int,
    val percentage: Double,
    val isDefaulter: Boolean
)

data class SubjectAttendanceStat(
    val subjectName: String,
    val totalLectures: Int,
    val averagePercentage: Double
)

data class SlotAbsenceStat(
    val timeSlot: String,
    val absentCount: Int
)

data class TodayLectureStat(
    val session: AttendanceSession,
    val absentStudents: List<AttendanceRecord>
)

data class PeriodAttendanceItem(
    val student: Student,
    val attendedLectures: Int,
    val totalLectures: Int,
    val percentage: Double,
    val statusText: String,
    val isDefaulter: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    // Diploma Academic Structure: FY, SY, TY (No Final Year)
    val availableYears = listOf("FY", "SY", "TY")
    val availableDivisions = listOf("A", "B", "C", "D", "E", "F")

    // --- Authentication & Session State ---
    private val _loggedInUserType = MutableStateFlow(preferences.currentUserType) // "NONE", "ADMIN", "TEACHER"
    val loggedInUserType: StateFlow<String> = _loggedInUserType.asStateFlow()

    private val _currentTeacher = MutableStateFlow<Teacher?>(null)
    val currentTeacher: StateFlow<Teacher?> = _currentTeacher.asStateFlow()

    val allTeachers: StateFlow<List<Teacher>> = repository.getAllTeachers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Role-based Access Control (RBAC)
    private val _currentRole = MutableStateFlow(UserRole.CLASS_TEACHER)
    val currentRole: StateFlow<UserRole> = _currentRole.asStateFlow()

    fun setRole(role: UserRole) {
        _currentRole.value = role
    }

    private val _selectedYear = MutableStateFlow("SY")
    val selectedYear: StateFlow<String> = _selectedYear.asStateFlow()

    private val _selectedDivision = MutableStateFlow("A")
    val selectedDivision: StateFlow<String> = _selectedDivision.asStateFlow()

    private val _selectedSubject = MutableStateFlow("Data Structures & Algorithms")
    val selectedSubject: StateFlow<String> = _selectedSubject.asStateFlow()

    // Pre-loaded Date locked to Current Day (Non-editable)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val todayDate: String = dateFormat.format(Date())
    private val _selectedDate = MutableStateFlow(todayDate)
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    // Dynamic Time Slots based on Year
    fun getTimeSlotsForYear(year: String): List<String> {
        return when (year) {
            "SY" -> listOf(
                "08:00 AM - 09:00 AM",
                "09:00 AM - 10:00 AM",
                "10:15 AM - 11:15 AM",
                "11:15 AM - 12:15 PM",
                "01:00 PM - 02:00 PM",
                "02:00 PM - 03:00 PM"
            )
            "TY" -> listOf(
                "01:00 PM - 02:00 PM",
                "02:00 PM - 03:00 PM",
                "03:15 PM - 04:15 PM",
                "04:15 PM - 05:15 PM"
            )
            else -> listOf( // FY
                "08:00 AM - 09:00 AM",
                "09:00 AM - 10:00 AM",
                "10:15 AM - 11:15 AM",
                "11:15 AM - 12:15 PM",
                "01:00 PM - 02:00 PM",
                "02:00 PM - 03:00 PM"
            )
        }
    }

    private val _selectedTimeSlot = MutableStateFlow("08:00 AM - 09:00 AM")
    val selectedTimeSlot: StateFlow<String> = _selectedTimeSlot.asStateFlow()

    fun setTimeSlot(slot: String) {
        _selectedTimeSlot.value = slot
    }

    // Student search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Cloud & Google Spreadsheet settings state
    private val _serverUrl = MutableStateFlow(preferences.serverUrl)
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _googleSheetWebhookUrl = MutableStateFlow(preferences.googleSheetWebhookUrl)
    val googleSheetWebhookUrl: StateFlow<String> = _googleSheetWebhookUrl.asStateFlow()

    private val _masterSpreadsheetUrl = MutableStateFlow(preferences.masterSpreadsheetUrl)
    val masterSpreadsheetUrl: StateFlow<String> = _masterSpreadsheetUrl.asStateFlow()

    private val _autoSyncEnabled = MutableStateFlow(preferences.autoSyncEnabled)
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun saveMasterSpreadsheetUrl(url: String) {
        preferences.masterSpreadsheetUrl = url
        _masterSpreadsheetUrl.value = url
        viewModelScope.launch {
            if (preferences.serverUrl.isNotBlank()) {
                AttendanceApiClient.pushRemoteSettings(preferences.serverUrl, null, url)
            }
        }
    }

    fun saveCloudSettings(server: String, webhook: String, autoSync: Boolean) {
        preferences.serverUrl = server
        preferences.googleSheetWebhookUrl = webhook
        preferences.autoSyncEnabled = autoSync
        _serverUrl.value = server
        _googleSheetWebhookUrl.value = webhook
        _autoSyncEnabled.value = autoSync
        viewModelScope.launch {
            if (server.isNotBlank()) {
                AttendanceApiClient.pushRemoteSettings(server, webhook, preferences.masterSpreadsheetUrl)
            }
            syncWithCentralServer()
        }
    }

    fun forceFullSync() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = "Performing full cloud synchronization..."
            val result = repository.syncAllWithCentralServer(preferences.serverUrl, forceFull = true)
            _isSyncing.value = false
            _syncMessage.value = if (result.isSuccess) result.getOrNull() else "Sync error: ${result.exceptionOrNull()?.localizedMessage}"
        }
    }

    // Class Subjects managed by HoD / Admin
    val currentClassSubjects: StateFlow<List<ClassSubject>> = combine(
        _selectedYear,
        _selectedDivision
    ) { year, div ->
        Pair(year, div)
    }.flatMapLatest { (year, div) ->
        repository.getSubjectsByClass(year, div)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Students for currently selected year and division
    val currentClassStudents: StateFlow<List<Student>> = combine(
        _selectedYear,
        _selectedDivision
    ) { year, div ->
        Pair(year, div)
    }.flatMapLatest { (year, div) ->
        repository.getStudentsByClass(year, div)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered students by search query
    val filteredStudents: StateFlow<List<Student>> = combine(
        currentClassStudents,
        _searchQuery
    ) { students, query ->
        if (query.isBlank()) {
            students
        } else {
            students.filter {
                it.name.contains(query, ignoreCase = true) ||
                        it.rollNumber.toString().contains(query) ||
                        (it.enrollmentNo?.contains(query, ignoreCase = true) == true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All past sessions
    val pastSessions: StateFlow<List<AttendanceSession>> = repository.getAllSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Unsynced sessions pending upload
    val unsyncedSessions: StateFlow<List<AttendanceSession>> = pastSessions
        .map { list -> list.filter { !it.isSynced } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All attendance records
    val allRecords: StateFlow<List<AttendanceRecord>> = repository.getAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All students across all classes
    val allStudents: StateFlow<List<Student>> = repository.getAllStudents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Misbehavior incidents
    val allMisbehaviors: StateFlow<List<MisbehaviorIncident>> = repository.getAllMisbehaviors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active attendance marking state
    private val _currentStudentIndex = MutableStateFlow(0)
    val currentStudentIndex: StateFlow<Int> = _currentStudentIndex.asStateFlow()

    // Map of Student ID -> isPresent
    private val _attendanceMap = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val attendanceMap: StateFlow<Map<Long, Boolean>> = _attendanceMap.asStateFlow()

    // Central Real-time Sync States
    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _accessRevokedMessage = MutableStateFlow<String?>(null)
    val accessRevokedMessage: StateFlow<String?> = _accessRevokedMessage.asStateFlow()

    fun dismissAccessRevokedMessage() {
        _accessRevokedMessage.value = null
    }

    fun syncWithCentralServer() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = "Synchronizing with central cloud..."
            val result = repository.syncAllWithCentralServer(preferences.serverUrl)
            _isSyncing.value = false
            _syncMessage.value = if (result.isSuccess) {
                result.getOrNull()
            } else {
                "Offline: ${result.exceptionOrNull()?.localizedMessage ?: "Could not connect to central server"}"
            }
        }
    }

    init {
        // Restore saved login & perform initial central sync
        viewModelScope.launch {
            restoreSavedSession()
            if (preferences.serverUrl.isNotBlank()) {
                repository.syncAllWithCentralServer(preferences.serverUrl)
            }
        }

        // Fast Real-Time Background Sync & Active Teacher Permission Heartbeat (4s polling)
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(4000)
                if (preferences.autoSyncEnabled && preferences.serverUrl.isNotBlank()) {
                    try {
                        if (_loggedInUserType.value == "TEACHER") {
                            val rId = if (preferences.currentTeacherRemoteId > 0) preferences.currentTeacherRemoteId else preferences.currentTeacherId
                            if (rId > 0) {
                                val statusRes = AttendanceApiClient.checkTeacherStatusRemote(
                                    preferences.serverUrl,
                                    rId
                                )
                                if (statusRes.isSuccess) {
                                    val (granted, _) = statusRes.getOrThrow()
                                    if (!granted) {
                                        _accessRevokedMessage.value = "Access Revoked: Your account access has been revoked by the Administrator."
                                        logout()
                                    } else {
                                        repository.updateTeacherAccess(preferences.currentTeacherId, true)
                                    }
                                }
                            }
                        }
                        repository.syncAllWithCentralServer(preferences.serverUrl)
                        // Refresh in-memory teacher object if updated remotely (e.g. photo, subjects, class assignment)
                        if (_loggedInUserType.value == "TEACHER" && preferences.currentTeacherEmail.isNotBlank()) {
                            repository.getTeacherByEmail(preferences.currentTeacherEmail)?.let { refreshed ->
                                _currentTeacher.value = refreshed
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    private suspend fun restoreSavedSession() {
        if (preferences.currentUserType == "TEACHER" && preferences.currentTeacherId > 0) {
            val teacher = repository.getTeacherById(preferences.currentTeacherId)
                ?: preferences.currentTeacherEmail.takeIf { it.isNotBlank() }?.let { repository.getTeacherByEmail(it) }
            if (teacher != null && teacher.isAccessGranted) {
                _currentTeacher.value = teacher
                _loggedInUserType.value = "TEACHER"
                applyTeacherDefaults(teacher)
            } else {
                logout()
            }
        } else if (preferences.currentUserType == "ADMIN") {
            _loggedInUserType.value = "ADMIN"
            _currentRole.value = UserRole.ADMIN
        }
    }

    private fun applyTeacherDefaults(teacher: Teacher) {
        if (teacher.isClassTeacher) {
            _currentRole.value = UserRole.CLASS_TEACHER
            _selectedYear.value = teacher.assignedClassYear ?: "SY"
            _selectedDivision.value = teacher.assignedClassDivision ?: "A"
        } else {
            _currentRole.value = UserRole.SUBJECT_TEACHER
            val assigned = teacher.getAssignedSubjects().firstOrNull()
            if (assigned != null) {
                _selectedYear.value = assigned.year
                _selectedDivision.value = assigned.division
                _selectedSubject.value = assigned.subjectName
            }
        }
        val slots = getTimeSlotsForYear(_selectedYear.value)
        _selectedTimeSlot.value = slots.firstOrNull() ?: "08:00 AM - 09:00 AM"
    }

    // --- Authentication Methods (Central Server Hashed Verification) ---
    suspend fun loginAsAdmin(username: String, password: String): Result<Unit> {
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        if (cleanUser.isBlank() || cleanPass.isBlank()) {
            return Result.failure(Exception("Please enter administrator username and password."))
        }

        val authRes = AttendanceApiClient.loginRemote(
            serverUrl = preferences.serverUrl,
            role = "ADMIN",
            username = cleanUser,
            password = cleanPass
        )

        return if (authRes.isSuccess) {
            val resp = authRes.getOrThrow()
            preferences.currentUserType = "ADMIN"
            preferences.adminUsername = resp.username
            _loggedInUserType.value = "ADMIN"
            _currentTeacher.value = null
            _currentRole.value = UserRole.ADMIN
            Result.success(Unit)
        } else {
            Result.failure(authRes.exceptionOrNull() ?: Exception("Invalid administrator credentials."))
        }
    }

    suspend fun loginAsTeacher(email: String, pass: String): Result<Teacher> {
        val cleanEmail = email.trim().lowercase()
        val cleanPass = pass.trim()
        if (cleanEmail.isBlank() || cleanPass.isBlank()) {
            return Result.failure(Exception("Please enter your registered faculty email and password."))
        }

        val authRes = AttendanceApiClient.loginRemote(
            serverUrl = preferences.serverUrl,
            role = "TEACHER",
            username = cleanEmail,
            password = cleanPass
        )

        if (authRes.isFailure) {
            return Result.failure(authRes.exceptionOrNull() ?: Exception("Authentication failed"))
        }

        val remoteTeacher = authRes.getOrThrow().teacher
            ?: return Result.failure(Exception("Faculty record not returned by server."))

        val localTeacher = repository.upsertSyncedTeacher(remoteTeacher)
        preferences.currentUserType = "TEACHER"
        preferences.currentTeacherId = localTeacher.id
        preferences.currentTeacherRemoteId = localTeacher.remoteId
        preferences.currentTeacherEmail = localTeacher.email
        _loggedInUserType.value = "TEACHER"
        _currentTeacher.value = localTeacher
        applyTeacherDefaults(localTeacher)

        return Result.success(localTeacher)
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<String> {
        val role = if (_loggedInUserType.value == "ADMIN") "ADMIN" else "TEACHER"
        val username = if (role == "ADMIN") {
            preferences.adminUsername.ifBlank { "ZealPoly@2026" }
        } else {
            _currentTeacher.value?.email ?: preferences.currentTeacherEmail
        }
        return AttendanceApiClient.changePasswordRemote(
            serverUrl = preferences.serverUrl,
            role = role,
            username = username,
            currentPassword = currentPassword,
            newPassword = newPassword
        )
    }

    fun logout() {
        preferences.logout()
        _loggedInUserType.value = "NONE"
        _currentTeacher.value = null
        _currentRole.value = UserRole.CLASS_TEACHER
    }

    // --- Admin Teacher Access Control Methods ---
    fun addTeacher(
        name: String,
        email: String,
        password: String,
        phone: String = "",
        facultyId: String = "",
        department: String = "Artificial Intelligence & Machine Learning",
        designation: String = "Assistant Professor",
        photoUri: String? = null,
        isClassTeacher: Boolean = false,
        assignedYear: String? = null,
        assignedDiv: String? = null,
        assignedSubjectsRaw: String = ""
    ) {
        viewModelScope.launch {
            val teacher = Teacher(
                name = name.trim(),
                facultyId = facultyId.trim(),
                email = email.trim().lowercase(),
                password = password.trim(),
                phone = phone.trim(),
                department = department.trim().ifBlank { "Artificial Intelligence & Machine Learning" },
                designation = designation.trim().ifBlank { "Assistant Professor" },
                photoUri = photoUri?.trim()?.takeIf { it.isNotBlank() },
                isAccessGranted = true,
                isClassTeacher = isClassTeacher,
                assignedClassYear = if (isClassTeacher) assignedYear else null,
                assignedClassDivision = if (isClassTeacher) assignedDiv else null,
                assignedSubjectsRaw = assignedSubjectsRaw.trim()
            )
            repository.insertTeacherWithCloud(teacher, preferences.serverUrl)
        }
    }

    fun toggleTeacherAccess(teacher: Teacher) {
        viewModelScope.launch {
            repository.updateTeacherAccessWithCloud(teacher, !teacher.isAccessGranted, preferences.serverUrl)
        }
    }

    fun updateClassTeacherAssignment(teacherId: Long, isClassTeacher: Boolean, year: String?, div: String?) {
        viewModelScope.launch {
            repository.updateClassTeacherAssignment(teacherId, isClassTeacher, year, div)
            val teacher = repository.getTeacherById(teacherId)
            if (teacher != null && preferences.serverUrl.isNotBlank()) {
                AttendanceApiClient.pushTeacher(preferences.serverUrl, teacher)
            }
        }
    }

    fun updateTeacherSubjects(teacherId: Long, subjectsRaw: String) {
        viewModelScope.launch {
            repository.updateTeacherSubjects(teacherId, subjectsRaw)
            val teacher = repository.getTeacherById(teacherId)
            if (teacher != null && preferences.serverUrl.isNotBlank()) {
                AttendanceApiClient.pushTeacher(preferences.serverUrl, teacher)
            }
        }
    }

    fun updateTeacher(teacher: Teacher) {
        viewModelScope.launch {
            repository.updateTeacher(teacher)
            if (preferences.serverUrl.isNotBlank()) {
                AttendanceApiClient.pushTeacher(preferences.serverUrl, teacher)
            }
        }
    }

    fun deleteTeacher(teacher: Teacher) {
        viewModelScope.launch {
            repository.deleteTeacherWithCloud(teacher, preferences.serverUrl)
        }
    }

    // --- Student Info Management (Class Teacher & Admin) ---
    suspend fun checkStudentDuplicate(year: String, division: String, rollNumber: Int, zprn: String, excludeId: Long = 0L): String? {
        val dup = repository.findDuplicateStudent(year, division, rollNumber, zprn.trim())
        if (dup != null && dup.id != excludeId) {
            return when {
                dup.rollNumber == rollNumber -> "Roll Number $rollNumber already exists in $year Division $division (${dup.name})"
                !dup.enrollmentNo.isNullOrBlank() && dup.enrollmentNo.equals(zprn.trim(), ignoreCase = true) -> "ZPRN ${zprn.trim()} is already registered to ${dup.name}"
                else -> "A student with this Roll No or ZPRN already exists in $year Division $division"
            }
        }
        return null
    }

    fun addStudent(student: Student) {
        viewModelScope.launch {
            repository.insertStudentWithCloud(student, preferences.serverUrl)
        }
    }

    fun updateStudent(student: Student) {
        viewModelScope.launch {
            repository.updateStudentWithCloud(student, preferences.serverUrl)
        }
    }

    fun deleteStudent(student: Student) {
        viewModelScope.launch {
            repository.deleteStudentWithCloud(student, preferences.serverUrl)
        }
    }

    fun setYear(year: String) {
        _selectedYear.value = year
        val availableSlots = getTimeSlotsForYear(year)
        if (_selectedTimeSlot.value !in availableSlots) {
            _selectedTimeSlot.value = availableSlots.firstOrNull() ?: "08:00 AM - 09:00 AM"
        }
        resetActiveSession()
    }

    fun setDivision(division: String) {
        _selectedDivision.value = division
        resetActiveSession()
    }

    fun setSubject(subject: String) {
        _selectedSubject.value = subject
    }

    fun updateServerUrl(url: String) {
        preferences.serverUrl = url
        _serverUrl.value = url
        syncWithCentralServer()
    }

    fun updateGoogleSheetWebhookUrl(url: String) {
        preferences.googleSheetWebhookUrl = url
        _googleSheetWebhookUrl.value = url
    }

    fun updateAutoSync(enabled: Boolean) {
        preferences.autoSyncEnabled = enabled
        _autoSyncEnabled.value = enabled
    }

    fun testServerConnection(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = AttendanceApiClient.testConnection(_serverUrl.value)
            _isSyncing.value = false
            if (res.isSuccess) {
                onResult(true, res.getOrNull() ?: "Connection successful")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Connection failed")
            }
        }
    }

    fun resetActiveSession() {
        _currentStudentIndex.value = 0
        _attendanceMap.value = emptyMap()
    }

    fun markCurrentStudent(student: Student, isPresent: Boolean, onFinished: () -> Unit) {
        val updated = _attendanceMap.value.toMutableMap()
        updated[student.id] = isPresent
        _attendanceMap.value = updated

        val students = currentClassStudents.value
        if (_currentStudentIndex.value < students.size - 1) {
            _currentStudentIndex.value += 1
        } else {
            onFinished()
        }
    }

    fun previousStudent() {
        if (_currentStudentIndex.value > 0) {
            _currentStudentIndex.value -= 1
        }
    }

    fun nextStudent() {
        val students = currentClassStudents.value
        if (_currentStudentIndex.value < students.size - 1) {
            _currentStudentIndex.value += 1
        }
    }

    fun setStudentIndex(index: Int) {
        val students = currentClassStudents.value
        if (index in students.indices) {
            _currentStudentIndex.value = index
        }
    }

    fun toggleStudentStatus(studentId: Long) {
        val current = _attendanceMap.value[studentId] ?: true
        val updated = _attendanceMap.value.toMutableMap()
        updated[studentId] = !current
        _attendanceMap.value = updated
    }

    // HoD & Admin Subject Management
    fun addSubject(subject: ClassSubject) {
        viewModelScope.launch {
            repository.insertSubject(subject)
        }
    }

    fun deleteSubject(subject: ClassSubject) {
        viewModelScope.launch {
            repository.deleteSubject(subject)
        }
    }

    // Misbehavior Tracking
    fun logMisbehavior(incident: MisbehaviorIncident) {
        viewModelScope.launch {
            repository.recordOrIncrementWarningWithCloud(incident, preferences.serverUrl)
        }
    }

    fun deleteMisbehavior(incident: MisbehaviorIncident) {
        viewModelScope.launch {
            repository.deleteMisbehaviorWithCloud(incident, preferences.serverUrl)
        }
    }

    private var isSavingInProgress = false

    fun saveAttendanceSession(onSuccess: (sessionId: Long, isCloudSynced: Boolean) -> Unit) {
        if (isSavingInProgress) return
        val students = currentClassStudents.value
        val map = _attendanceMap.value
        val total = students.size
        val presentCount = students.count { map[it.id] == true }
        val absentCount = total - presentCount

        val session = AttendanceSession(
            year = _selectedYear.value,
            division = _selectedDivision.value,
            subject = _selectedSubject.value,
            date = todayDate,
            timeSlot = _selectedTimeSlot.value,
            totalStudents = total,
            presentCount = presentCount,
            absentCount = absentCount,
            isSynced = false
        )

        val records = students.map { student ->
            AttendanceRecord(
                sessionId = 0L,
                studentId = student.id,
                studentRollNumber = student.rollNumber,
                studentName = student.name,
                isPresent = map[student.id] ?: false
            )
        }

        isSavingInProgress = true
        viewModelScope.launch {
            try {
                // Step 1: Fast local persistence (<10ms)
                val sessionId = repository.saveAttendanceSession(session, records)

                // Step 2: Persist to Central DB immediately (backend queues Google Sheets asynchronously!)
                var synced = false
                if (_autoSyncEnabled.value && _serverUrl.value.isNotBlank()) {
                    val syncResult = repository.syncSessionToCloud(
                        sessionId = sessionId,
                        serverUrl = _serverUrl.value,
                        sheetsWebhookUrl = _googleSheetWebhookUrl.value.ifBlank { null },
                        teacherName = _currentTeacher.value?.name ?: ""
                    )
                    synced = syncResult.isSuccess
                }
                resetActiveSession()
                onSuccess(sessionId, synced)
            } finally {
                isSavingInProgress = false
            }
        }
    }

    fun syncSingleSession(sessionId: Long, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.syncSessionToCloud(
                sessionId = sessionId,
                serverUrl = _serverUrl.value,
                sheetsWebhookUrl = _googleSheetWebhookUrl.value.ifBlank { null },
                teacherName = _currentTeacher.value?.name ?: ""
            )
            _isSyncing.value = false
            if (res.isSuccess) {
                onResult(true, res.getOrNull() ?: "Synced successfully!")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Sync failed")
            }
        }
    }

    fun syncAllPendingSessions(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val count = repository.syncAllPendingSessions(
                serverUrl = _serverUrl.value,
                sheetsWebhookUrl = _googleSheetWebhookUrl.value.ifBlank { null },
                teacherName = _currentTeacher.value?.name ?: ""
            )
            _isSyncing.value = false
            onResult(count)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun bulkImportStudents(
        year: String,
        division: String,
        students: List<Student>,
        replaceExisting: Boolean,
        onComplete: (Int) -> Unit
    ) {
        viewModelScope.launch {
            if (replaceExisting) {
                repository.clearStudentsInClass(year, division)
            }
            repository.insertStudents(students)
            if (preferences.serverUrl.isNotBlank()) {
                students.forEach { st ->
                    AttendanceApiClient.pushStudent(preferences.serverUrl, st)
                }
            }
            onComplete(students.size)
        }
    }

    suspend fun getSessionRecordsList(sessionId: Long): List<AttendanceRecord> {
        return repository.getSessionRecordsList(sessionId)
    }

    fun updateSessionAttendance(
        session: AttendanceSession,
        records: List<AttendanceRecord>,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateSessionRecords(session, records)
            onComplete()
        }
    }

    // --- Analytics Engine Helpers ---

    fun getStudentStats(year: String, division: String): List<StudentAttendanceStat> {
        val classStudents = allStudents.value.filter { it.year == year && it.division == division }
        val classSessions = pastSessions.value.filter { it.year == year && it.division == division }
        val sessionIds = classSessions.map { it.id }.toSet()
        val classRecords = allRecords.value.filter { it.sessionId in sessionIds }

        return classStudents.map { student ->
            val studentRecs = classRecords.filter { it.studentId == student.id || it.studentRollNumber == student.rollNumber }
            val attended = studentRecs.count { it.isPresent }
            val total = studentRecs.size
            val pct = if (total > 0) (attended.toDouble() / total * 100.0) else 100.0
            StudentAttendanceStat(
                student = student,
                totalLectures = total,
                attendedLectures = attended,
                percentage = pct,
                isDefaulter = total > 0 && pct < 75.0
            )
        }.sortedBy { it.percentage }
    }

    fun getSubjectStats(year: String, division: String): List<SubjectAttendanceStat> {
        val classSessions = pastSessions.value.filter { it.year == year && it.division == division }
        val grouped = classSessions.groupBy { it.subject }

        return grouped.map { (subjectName, sessions) ->
            val avgPct = if (sessions.isNotEmpty()) sessions.map { it.attendancePercentage }.average() else 0.0
            SubjectAttendanceStat(
                subjectName = subjectName,
                totalLectures = sessions.size,
                averagePercentage = avgPct
            )
        }.sortedBy { it.averagePercentage }
    }

    fun getAbsenceBySlotPattern(year: String, division: String): List<SlotAbsenceStat> {
        val classSessions = pastSessions.value.filter { it.year == year && it.division == division }
        val slotMap = mutableMapOf<String, Int>()

        for (session in classSessions) {
            val current = slotMap.getOrDefault(session.timeSlot, 0)
            slotMap[session.timeSlot] = current + session.absentCount
        }

        return slotMap.map { (slot, count) ->
            SlotAbsenceStat(timeSlot = slot, absentCount = count)
        }.sortedByDescending { it.absentCount }
    }

    fun getTodayLectureStats(): List<TodayLectureStat> {
        val todaySessions = pastSessions.value.filter { it.date == todayDate }
        val records = allRecords.value

        return todaySessions.map { session ->
            val absentees = records.filter { it.sessionId == session.id && !it.isPresent }
            TodayLectureStat(session = session, absentStudents = absentees)
        }
    }

    fun getPeriodAttendance(
        year: String,
        division: String,
        period: String // "DAILY", "WEEKLY", "MONTHLY"
    ): List<PeriodAttendanceItem> {
        val classStudents = allStudents.value.filter { it.year == year && it.division == division }
        val classSessions = pastSessions.value.filter { it.year == year && it.division == division }

        val filteredSessions = when (period) {
            "DAILY" -> classSessions.filter { it.date == todayDate }
            "WEEKLY" -> {
                val sevenDaysAgo = System.currentTimeMillis() - (7L * 24 * 60 * 60 * 1000)
                classSessions.filter { it.timestamp >= sevenDaysAgo }
            }
            else -> { // "MONTHLY"
                val thirtyDaysAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
                classSessions.filter { it.timestamp >= thirtyDaysAgo }
            }
        }

        val sessionIds = filteredSessions.map { it.id }.toSet()
        val classRecords = allRecords.value.filter { it.sessionId in sessionIds }
        val totalSessions = filteredSessions.size

        return classStudents.map { student ->
            val studentRecs = classRecords.filter { it.studentId == student.id || it.studentRollNumber == student.rollNumber }
            val attended = studentRecs.count { it.isPresent }
            val pct = if (totalSessions > 0) (attended.toDouble() / totalSessions * 100.0) else 100.0

            val status = when (period) {
                "DAILY" -> {
                    if (totalSessions == 0) "No Lectures Today"
                    else if (attended == totalSessions) "Present All ($attended/$totalSessions)"
                    else "${totalSessions - attended} Absent ($attended/$totalSessions)"
                }
                else -> {
                    if (totalSessions == 0) "No Lectures"
                    else "$attended/$totalSessions (${String.format("%.1f", pct)}%)"
                }
            }

            PeriodAttendanceItem(
                student = student,
                attendedLectures = attended,
                totalLectures = totalSessions,
                percentage = pct,
                statusText = status,
                isDefaulter = totalSessions > 0 && pct < 75.0
            )
        }.sortedBy { it.student.rollNumber }
    }

    fun buildOfficialPeriodReport(
        year: String,
        division: String,
        periodType: String, // "DAILY", "WEEKLY", "MONTHLY"
        referenceDateIso: String = todayDate,
        classTeacherName: String = ""
    ): com.attendi.app.data.export.OfficialPeriodReportData {
        return com.attendi.app.data.export.PeriodReportBuilder.buildReport(
            year = year,
            division = division,
            periodType = periodType,
            referenceDateIso = referenceDateIso,
            students = allStudents.value,
            allSessions = pastSessions.value,
            allRecords = allRecords.value,
            allTeachers = allTeachers.value,
            classSubjects = currentClassSubjects.value,
            classTeacherName = classTeacherName
        )
    }
}

class AttendanceViewModelFactory(
    private val repository: AttendanceRepository,
    private val preferences: AppPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
            return AttendanceViewModel(repository, preferences) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
