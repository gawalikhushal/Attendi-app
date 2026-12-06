package com.attendi.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendi.app.data.export.ClassTeacherReportExporter
import com.attendi.app.data.export.CollegeExcelExporter
import com.attendi.app.data.export.OfficialCollegePdfTemplate
import com.attendi.app.data.export.WhatsAppDispatcher
import com.attendi.app.data.model.Student
import com.attendi.app.ui.components.AddStudentDialog
import com.attendi.app.ui.components.ChangePasswordDialog
import com.attendi.app.ui.components.CloudSettingsDialog
import com.attendi.app.ui.components.EditStudentDialog
import com.attendi.app.ui.components.FacultyAvatar
import com.attendi.app.ui.components.StudentAvatar
import com.attendi.app.ui.theme.IndigoPrimary
import com.attendi.app.ui.theme.PresentGreenDark
import com.attendi.app.ui.viewmodel.AttendanceViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TeacherDashboardScreen(
    viewModel: AttendanceViewModel,
    onStartAttendance: () -> Unit,
    onViewHistory: () -> Unit,
    onViewAnalytics: () -> Unit,
    onViewMisbehavior: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current

    val currentTeacher by viewModel.currentTeacher.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedDivision by viewModel.selectedDivision.collectAsState()
    val selectedSubject by viewModel.selectedSubject.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val selectedTimeSlot by viewModel.selectedTimeSlot.collectAsState()

    val currentStudents by viewModel.currentClassStudents.collectAsState()
    val pastSessions by viewModel.pastSessions.collectAsState()
    val allRecords by viewModel.allRecords.collectAsState()
    val unsyncedSessions by viewModel.unsyncedSessions.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val accessRevokedMessage by viewModel.accessRevokedMessage.collectAsState()

    // Access Revoked Alert Dialog
    if (accessRevokedMessage != null) {
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text("Access Revoked", fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
            },
            text = {
                Text(accessRevokedMessage ?: "Your faculty account access has been revoked by the administrator.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissAccessRevokedMessage()
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("OK, Exit to Login")
                }
            }
        )
    }

    val availableSlots = viewModel.getTimeSlotsForYear(selectedYear)

    var showAddStudentDialog by remember { mutableStateOf(false) }
    var studentToEdit by remember { mutableStateOf<Student?>(null) }
    var showManageRoster by remember { mutableStateOf(false) }
    var showParentActionDesk by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var selectedAttendancePeriod by remember { mutableStateOf("DAILY") } // "DAILY", "WEEKLY", "MONTHLY"
    var reportRefDateIso by remember { mutableStateOf(viewModel.todayDate) }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onSubmitChange = { cur, newPw -> viewModel.changePassword(cur, newPw) },
            onSuccess = { msg ->
                showChangePasswordDialog = false
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        )
    }

    val isClassTeacher = currentTeacher?.isClassTeacher == true
    val assignedClassYear = currentTeacher?.assignedClassYear ?: "SY"
    val assignedClassDiv = currentTeacher?.assignedClassDivision ?: "A"
    val assignedSubjects = currentTeacher?.getAssignedSubjects() ?: emptyList()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(IndigoPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Faculty Desk",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                },
                actions = {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    if (unsyncedSessions.isNotEmpty()) {
                        IconButton(onClick = onViewHistory) {
                            Box {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = "Pending Sync",
                                    tint = Color(0xFFD97706)
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showChangePasswordDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Change Password",
                            tint = IndigoPrimary
                        )
                    }
                    IconButton(onClick = onViewHistory) {
                        Icon(imageVector = Icons.Default.History, contentDescription = "History")
                    }
                    IconButton(
                        onClick = {
                            viewModel.logout()
                            onLogout()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Logout",
                            tint = Color(0xFFDC2626)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(2.dp))

            // Offline Pending Sync Alert Banner
            if (unsyncedSessions.isNotEmpty()) {
                var isSyncingAll by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFDE68A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = Color(0xFF92400E),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${unsyncedSessions.size} Session(s) Pending Sync",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    text = "Saved offline locally. Tap Sync when online.",
                                    fontSize = 11.sp,
                                    color = Color(0xFFB45309)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                isSyncingAll = true
                                viewModel.syncAllPendingSessions { count ->
                                    isSyncingAll = false
                                    Toast.makeText(context, "Synced $count sessions to Cloud & Sheet!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            if (isSyncingAll) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sync Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Teacher Profile & Role Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FacultyAvatar(
                        name = currentTeacher?.name ?: "Faculty Member",
                        photoUri = currentTeacher?.photoUri,
                        initials = currentTeacher?.initials ?: "",
                        size = 50.dp,
                        borderWidth = 2.dp,
                        borderColor = IndigoPrimary.copy(alpha = 0.5f)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTeacher?.name ?: "Faculty Member",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )

                        val roleAndDept = listOfNotNull(
                            currentTeacher?.designation?.takeIf { it.isNotBlank() },
                            currentTeacher?.department?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (roleAndDept.isNotBlank()) {
                            Text(
                                text = roleAndDept,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                        }

                        Text(
                            text = currentTeacher?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Role Badges
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isClassTeacher) {
                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Class Teacher: $assignedClassYear-$assignedClassDiv",
                                        color = Color(0xFF1D4ED8),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Subject Faculty",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ==========================================
            // SECTION 1: CLASS TEACHER DESK
            // ==========================================
            if (isClassTeacher) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Class Teacher Desk ($assignedClassYear - Div $assignedClassDiv)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = IndigoPrimary
                            )
                        }

                        Text(
                            text = "You are assigned as Class Teacher for $assignedClassYear Division $assignedClassDiv. Manage students, send parent WhatsApp updates & export college sheets:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // 1-Click WhatsApp Daily Attendance to Parents Group
                        Button(
                            onClick = {
                                val todaySessions = pastSessions.filter {
                                    it.year == assignedClassYear && it.division == assignedClassDiv && it.date == selectedDate
                                }
                                val latest = todaySessions.firstOrNull()
                                if (latest != null) {
                                    val sessionRecs = allRecords.filter { it.sessionId == latest.id }
                                    WhatsAppDispatcher.shareClassAttendanceToWhatsApp(context, latest, sessionRecs)
                                } else {
                                    // Generate from current class attendance map or current sessions
                                    val dummySession = com.attendi.app.data.model.AttendanceSession(
                                        year = assignedClassYear,
                                        division = assignedClassDiv,
                                        subject = selectedSubject,
                                        date = selectedDate,
                                        timeSlot = selectedTimeSlot,
                                        totalStudents = currentStudents.size,
                                        presentCount = currentStudents.count { viewModel.attendanceMap.value[it.id] == true },
                                        absentCount = currentStudents.size - currentStudents.count { viewModel.attendanceMap.value[it.id] == true }
                                    )
                                    val dummyRecs = currentStudents.map {
                                        com.attendi.app.data.model.AttendanceRecord(
                                            sessionId = 0,
                                            studentId = it.id,
                                            studentRollNumber = it.rollNumber,
                                            studentName = it.name,
                                            isPresent = viewModel.attendanceMap.value[it.id] == true
                                        )
                                    }
                                    WhatsAppDispatcher.shareClassAttendanceToWhatsApp(context, dummySession, dummyRecs)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1-Click Daily Absentees to Parents Group 📢", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }

                        // 1-Click Export Official College Attendance Sheet (Matching Photo!)
                        Button(
                            onClick = {
                                val classStudents = currentStudents
                                val classSessions = pastSessions.filter { it.year == assignedClassYear && it.division == assignedClassDiv }
                                val sessionIds = classSessions.map { it.id }.toSet()
                                val classRecords = allRecords.filter { it.sessionId in sessionIds }

                                if (classStudents.isEmpty()) {
                                    Toast.makeText(context, "No students enrolled in $assignedClassYear Div $assignedClassDiv", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                try {
                                    val file = CollegeExcelExporter.exportCollegeMatrix(
                                        context = context,
                                        year = assignedClassYear,
                                        division = assignedClassDiv,
                                        students = classStudents,
                                        sessions = classSessions,
                                        allRecords = classRecords
                                    )
                                    CollegeExcelExporter.shareCollegeMatrixFile(
                                        context = context,
                                        file = file,
                                        title = "Official College Attendance Matrix - $assignedClassYear Div $assignedClassDiv"
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Export Error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export College Excel Format (Matrix) 📊", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }

                        // Action Row: Student Roster & Parent Action Desk (Daily/Weekly/Monthly)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showManageRoster = !showManageRoster },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (showManageRoster) "Hide Roster" else "Edit Roster (${currentStudents.size})", fontSize = 11.5.sp)
                            }

                            Button(
                                onClick = { showParentActionDesk = !showParentActionDesk },
                                modifier = Modifier.weight(1.2f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                            ) {
                                Icon(imageVector = Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (showParentActionDesk) "Hide Action Desk" else "Parent Action Desk 📞", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // ==========================================
                        // DEDICATED PARENT ACTION & ATTENDANCE DESK (Daily, Weekly, Monthly)
                        // ==========================================
                        if (showParentActionDesk) {
                            val reportData = remember(
                                assignedClassYear,
                                assignedClassDiv,
                                selectedAttendancePeriod,
                                reportRefDateIso,
                                currentStudents,
                                pastSessions,
                                allRecords
                            ) {
                                viewModel.buildOfficialPeriodReport(
                                    year = assignedClassYear,
                                    division = assignedClassDiv,
                                    periodType = selectedAttendancePeriod,
                                    referenceDateIso = reportRefDateIso,
                                    classTeacherName = currentTeacher?.name ?: ""
                                )
                            }
                            val periodItems = remember(assignedClassYear, assignedClassDiv, selectedAttendancePeriod, reportData) {
                                currentStudents.sortedBy { it.rollNumber }.mapIndexed { idx, st ->
                                    val row = reportData.rows.getOrNull(idx)
                                    val attended = row?.totalAttended ?: 0
                                    val conducted = row?.totalConducted ?: 0
                                    val pct = row?.overallPercentage ?: if (conducted == 0) 100.0 else 0.0
                                    com.attendi.app.ui.viewmodel.PeriodAttendanceItem(
                                        student = st,
                                        attendedLectures = attended,
                                        totalLectures = conducted,
                                        percentage = pct,
                                        statusText = if (conducted == 0) "No Lectures" else "$attended/$conducted (${String.format("%.1f", pct)}%)",
                                        isDefaulter = conducted > 0 && pct < 75.0
                                    )
                                }
                            }
                            val totalClassStudents = periodItems.size
                            val conductedLectures = reportData.subjects.sumOf { it.conductedLectures }
                            val classAvg = if (reportData.overallSummary.hasConductedLectures) reportData.overallSummary.averagePct else 0.0
                            val defaultersCount = periodItems.count { it.isDefaulter }

                            fun shiftReportDate(direction: Int) {
                                try {
                                    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                                    val d = sdf.parse(reportRefDateIso) ?: java.util.Date()
                                    val cal = java.util.Calendar.getInstance().apply { time = d }
                                    when (selectedAttendancePeriod) {
                                        "DAILY" -> cal.add(java.util.Calendar.DAY_OF_YEAR, direction)
                                        "WEEKLY" -> cal.add(java.util.Calendar.DAY_OF_YEAR, direction * 7)
                                        else -> cal.add(java.util.Calendar.MONTH, direction)
                                    }
                                    reportRefDateIso = sdf.format(cal.time)
                                } catch (_: Exception) {}
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Parent Action & Attendance Desk",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = IndigoPrimary
                                            )
                                            Text(
                                                text = "Daily, Weekly, Monthly official reports with 1-click Call & WhatsApp",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    // Time Period Filter Chips: Daily | Weekly | Monthly
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (key, label) ->
                                            FilterChip(
                                                selected = selectedAttendancePeriod == key,
                                                onClick = { selectedAttendancePeriod = key },
                                                label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = IndigoPrimary,
                                                    selectedLabelColor = Color.White
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    // Period Date / Week / Month Navigator
                                    Surface(
                                        color = IndigoPrimary.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = { shiftReportDate(-1) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous", tint = IndigoPrimary)
                                            }
                                            Text(
                                                text = reportData.periodSubtitle,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IndigoPrimary
                                            )
                                            IconButton(onClick = { shiftReportDate(1) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = IndigoPrimary)
                                            }
                                        }
                                    }

                                    // Summary Metric Row
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(text = "Lectures Held: $conductedLectures", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                Text(text = "Class Avg: ${String.format("%.1f", classAvg)}%", fontSize = 11.5.sp, color = IndigoPrimary, fontWeight = FontWeight.Bold)
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(text = "Defaulters (<75%): $defaultersCount", fontSize = 11.5.sp, color = if (defaultersCount > 0) Color(0xFFDC2626) else PresentGreenDark, fontWeight = FontWeight.Bold)
                                                Text(text = "Total: $totalClassStudents Students", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }

                                    // Action Buttons: Official College PDF & CSV
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (periodItems.isEmpty()) {
                                                    Toast.makeText(context, "No students enrolled in class", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                try {
                                                    val pdfFile = OfficialCollegePdfTemplate.generateOfficialPeriodReportPdf(
                                                        context = context,
                                                        report = reportData
                                                    )
                                                    OfficialCollegePdfTemplate.shareOfficialPdf(
                                                        context = context,
                                                        file = pdfFile,
                                                        title = "Official Attendance Report (${reportData.periodType}) - $assignedClassYear Div $assignedClassDiv"
                                                    )
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "PDF Generation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A)),
                                            modifier = Modifier.weight(1.2f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Official PDF ($selectedAttendancePeriod)", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (periodItems.isEmpty()) {
                                                    Toast.makeText(context, "No students enrolled in class", Toast.LENGTH_SHORT).show()
                                                    return@OutlinedButton
                                                }
                                                try {
                                                    val file = ClassTeacherReportExporter.exportOfficialPeriodReportToCsv(
                                                        context = context,
                                                        report = reportData
                                                    )
                                                    ClassTeacherReportExporter.sharePeriodReport(
                                                        context = context,
                                                        file = file,
                                                        title = "MSBTE Attendance Report (${reportData.periodType}) - $assignedClassYear Div $assignedClassDiv"
                                                    )
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Export error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(0.8f)
                                        ) {
                                            Text("CSV Export", fontSize = 11.5.sp)
                                        }
                                    }

                                    HorizontalDivider()

                                    // Student Rows
                                    Text(
                                        text = "Student Attendance & Direct Parent Action:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (periodItems.isEmpty()) {
                                        Text(text = "No students in this division roster.", fontSize = 12.sp)
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            periodItems.forEach { item ->
                                                val st = item.student
                                                Surface(
                                                    color = if (item.isDefaulter) Color(0xFFFEF2F2) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        // Top row: Roll, Name & Status
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                                StudentAvatar(
                                                                    name = st.name,
                                                                    photoUri = st.photoUri,
                                                                    size = 34.dp,
                                                                    borderWidth = 1.5.dp,
                                                                    borderColor = if (item.isDefaulter) Color(0xFFDC2626) else IndigoPrimary
                                                                )

                                                                Spacer(modifier = Modifier.width(8.dp))

                                                                Column {
                                                                    Text(
                                                                        text = "#${st.rollNumber} ${st.name}",
                                                                        fontSize = 13.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 1
                                                                    )
                                                                    val zprnDisplay = st.zprn.ifBlank { st.enrollmentNo ?: "N/A" }
                                                                    Text(
                                                                        text = "ZPRN: $zprnDisplay",
                                                                        fontSize = 11.sp,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }

                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Text(
                                                                    text = item.statusText,
                                                                    fontSize = 11.5.sp,
                                                                    color = if (item.isDefaulter) Color(0xFFDC2626) else PresentGreenDark,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                                if (item.isDefaulter) {
                                                                    Spacer(modifier = Modifier.width(4.dp))
                                                                    Surface(
                                                                        color = Color(0xFFFEE2E2),
                                                                        shape = RoundedCornerShape(4.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = "<75%",
                                                                            color = Color(0xFFDC2626),
                                                                            fontSize = 9.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        // Bottom Action Buttons: Responsive FlowRow preventing horizontal clipping on small phones
                                                        FlowRow(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            // Call Student Button
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val phone = st.studentPhone
                                                                    if (phone.isNotBlank()) {
                                                                        val clean = phone.filter { it.isDigit() || it == '+' }
                                                                        try {
                                                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
                                                                        } catch (e: Exception) {
                                                                            Toast.makeText(context, "Dialer error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                                        }
                                                                    } else {
                                                                        Toast.makeText(context, "No personal student contact number saved for ${st.name}", Toast.LENGTH_SHORT).show()
                                                                    }
                                                                },
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                modifier = Modifier.height(30.dp)
                                                            ) {
                                                                Icon(imageVector = Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color(0xFF2563EB))
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                val sNum = st.studentPhone
                                                                Text(
                                                                    text = if (sNum.isNotBlank()) "Call Student: $sNum" else "No Student No",
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.Medium,
                                                                    color = if (sNum.isNotBlank()) Color(0xFF1D4ED8) else MaterialTheme.colorScheme.outline
                                                                )
                                                            }

                                                            // Call Father / Parent Button
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val phone = st.fatherPhone
                                                                    if (phone.isNotBlank()) {
                                                                        val clean = phone.filter { it.isDigit() || it == '+' }
                                                                        try {
                                                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
                                                                        } catch (e: Exception) {
                                                                            Toast.makeText(context, "Dialer error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                                        }
                                                                    } else {
                                                                        Toast.makeText(context, "No father/parent contact number saved for ${st.name}", Toast.LENGTH_SHORT).show()
                                                                    }
                                                                },
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                modifier = Modifier.height(30.dp)
                                                            ) {
                                                                Icon(imageVector = Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color(0xFF059669))
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                val fNum = st.fatherPhone
                                                                Text(
                                                                    text = if (fNum.isNotBlank()) "Call Father: $fNum" else "No Father No",
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.Medium,
                                                                    color = if (fNum.isNotBlank()) Color(0xFF047857) else MaterialTheme.colorScheme.outline
                                                                )
                                                            }

                                                            // WhatsApp Button
                                                            IconButton(
                                                                onClick = {
                                                                    val phone = st.fatherPhone.ifBlank { st.studentPhone }
                                                                    if (phone.isNotBlank()) {
                                                                        val clean = phone.filter { it.isDigit() }
                                                                        val num = if (clean.length == 10) "91$clean" else clean
                                                                        val periodLabel = when (selectedAttendancePeriod) {
                                                                            "DAILY" -> "today's lectures"
                                                                            "WEEKLY" -> "this week"
                                                                            else -> "this month"
                                                                        }
                                                                        val notice = if (item.isDefaulter) {
                                                                            "CRITICAL: Attendance is below the mandatory 75% MSBTE threshold. Parents are requested to contact the Class Teacher immediately."
                                                                        } else {
                                                                            "Thank you for ensuring regular attendance."
                                                                        }
                                                                        val msg = "Respected Parent, Attendance update for your ward ${st.name} (Roll No: ${st.rollNumber}, Class: $assignedClassYear Div $assignedClassDiv): For $periodLabel, attendance is ${item.statusText}. $notice - Class Teacher (${currentTeacher?.name})"
                                                                        val url = "https://api.whatsapp.com/send?phone=$num&text=${Uri.encode(msg)}"
                                                                        try {
                                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                                        } catch (e: Exception) {
                                                                            Toast.makeText(context, "WhatsApp error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                                        }
                                                                    } else {
                                                                        Toast.makeText(context, "No contact number saved for #${st.rollNumber}", Toast.LENGTH_SHORT).show()
                                                                    }
                                                                },
                                                                modifier = Modifier.size(30.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Chat,
                                                                    contentDescription = "WhatsApp Parent",
                                                                    tint = Color(0xFF25D366),
                                                                    modifier = Modifier.size(19.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Expandable Student Roster & Edit List
                        if (showManageRoster) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(text = "Enrolled Students (${currentStudents.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        OutlinedButton(
                                            onClick = { showAddStudentDialog = true },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Add Student", fontSize = 11.sp)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    currentStudents.forEach { st ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                StudentAvatar(
                                                    name = st.name,
                                                    photoUri = st.photoUri,
                                                    size = 34.dp,
                                                    borderWidth = 1.5.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = "#${st.rollNumber} ${st.name}",
                                                        fontWeight = FontWeight.Medium,
                                                        fontSize = 13.sp
                                                    )
                                                    val zprnDisplay = st.zprn.ifBlank { st.enrollmentNo ?: "N/A" }
                                                    Text(
                                                        text = "ZPRN: $zprnDisplay",
                                                        fontSize = 11.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            Row {
                                                IconButton(onClick = { studentToEdit = st }, modifier = Modifier.size(24.dp)) {
                                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = IndigoPrimary, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(onClick = { viewModel.deleteStudent(st) }, modifier = Modifier.size(24.dp)) {
                                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp), color = MaterialTheme.colorScheme.surfaceVariant)
                                    }
                                }
                            }
                        }

                        // Class Defaulter Radar & Detective Engine Button
                        OutlinedButton(
                            onClick = onViewAnalytics,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp), tint = IndigoPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Class Analytics & Defaulter Radar (<75%)", fontWeight = FontWeight.Bold, color = IndigoPrimary)
                        }
                    }
                }
            }

            // ==========================================
            // SECTION 2: SUBJECT TEACHER ATTENDANCE DESK
            // ==========================================
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = null,
                            tint = IndigoPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Take Subject Attendance",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    // Year Selection (Diploma FY, SY, TY)
                    Text(text = "Select Academic Year:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        viewModel.availableYears.forEach { yr ->
                            FilterChip(
                                selected = yr == selectedYear,
                                onClick = { viewModel.setYear(yr) },
                                label = { Text(yr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IndigoPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Division Selection
                    Text(text = "Select Division:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        viewModel.availableDivisions.forEach { div ->
                            FilterChip(
                                selected = div == selectedDivision,
                                onClick = { viewModel.setDivision(div) },
                                label = { Text("Div $div") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IndigoPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Dynamic Time Slot Selection for Year
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Lecture Time Slot ($selectedYear):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(text = selectedDate, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableSlots.forEach { slot ->
                            FilterChip(
                                selected = slot == selectedTimeSlot,
                                onClick = { viewModel.setTimeSlot(slot) },
                                label = { Text(slot, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IndigoPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Subject Name
                    OutlinedTextField(
                        value = selectedSubject,
                        onValueChange = { viewModel.setSubject(it) },
                        label = { Text("Subject Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    // Quick Subjects from Assigned list
                    if (assignedSubjects.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            assignedSubjects.forEach { subj ->
                                FilterChip(
                                    selected = subj.subjectName == selectedSubject,
                                    onClick = {
                                        viewModel.setYear(subj.year)
                                        viewModel.setDivision(subj.division)
                                        viewModel.setSubject(subj.subjectName)
                                    },
                                    label = { Text("${subj.year}-${subj.division}: ${subj.subjectName}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    // Start Attendance Button
                    Button(
                        onClick = {
                            viewModel.resetActiveSession()
                            onStartAttendance()
                        },
                        enabled = currentStudents.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (currentStudents.isNotEmpty()) "Take Attendance (${currentStudents.size} Students)" else "No Students in $selectedYear-$selectedDivision",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    // Misbehavior Warning Button
                    OutlinedButton(
                        onClick = onViewMisbehavior,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626))
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFDC2626))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View & Report Student Misbehavior", fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (studentToEdit != null) {
        EditStudentDialog(
            student = studentToEdit!!,
            onDismiss = { studentToEdit = null },
            onCheckDuplicate = { roll, zprn, excludeId ->
                viewModel.checkStudentDuplicate(studentToEdit!!.year, studentToEdit!!.division, roll, zprn, excludeId)
            },
            onSaveStudent = { updatedStudent ->
                viewModel.updateStudent(updatedStudent)
                studentToEdit = null
                Toast.makeText(context, "Student updated successfully!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showAddStudentDialog) {
        AddStudentDialog(
            defaultYear = selectedYear,
            defaultDivision = selectedDivision,
            onDismiss = { showAddStudentDialog = false },
            onCheckDuplicate = { roll, zprn ->
                viewModel.checkStudentDuplicate(selectedYear, selectedDivision, roll, zprn)
            },
            onStudentAdded = { student ->
                viewModel.addStudent(student)
                showAddStudentDialog = false
                Toast.makeText(context, "Student added to class!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
