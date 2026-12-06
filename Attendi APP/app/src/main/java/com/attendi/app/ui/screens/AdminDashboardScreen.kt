package com.attendi.app.ui.screens

import android.content.Context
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import com.attendi.app.data.export.ClassTeacherReportExporter
import com.attendi.app.data.export.CollegeExcelExporter
import com.attendi.app.data.export.OfficialCollegePdfTemplate
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import com.attendi.app.ui.components.AddStudentDialog
import com.attendi.app.ui.components.BulkImportStudentsDialog
import com.attendi.app.ui.components.ChangePasswordDialog
import com.attendi.app.ui.components.EditStudentDialog
import com.attendi.app.ui.components.FacultyAvatar
import com.attendi.app.ui.components.StudentAvatar
import com.attendi.app.ui.theme.AbsentRed
import com.attendi.app.ui.theme.AbsentRedContainer
import com.attendi.app.ui.theme.AbsentRedDark
import com.attendi.app.ui.theme.IndigoPrimary
import com.attendi.app.ui.theme.PresentGreen
import com.attendi.app.ui.theme.PresentGreenContainer
import com.attendi.app.ui.theme.PresentGreenDark
import com.attendi.app.ui.viewmodel.AttendanceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AttendanceViewModel,
    onLogout: () -> Unit,
    onViewAnalytics: () -> Unit,
    onViewMisbehaviors: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val teachers by viewModel.allTeachers.collectAsState()
    val allStudents by viewModel.allStudents.collectAsState()
    val pastSessions by viewModel.pastSessions.collectAsState()
    val allRecords by viewModel.allRecords.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var showAddTeacherDialog by remember { mutableStateOf(false) }
    var teacherToEdit by remember { mutableStateOf<Teacher?>(null) }
    var teacherToAssignClass by remember { mutableStateOf<Teacher?>(null) }
    var teacherToAssignSubjects by remember { mutableStateOf<Teacher?>(null) }

    // Roster management dialogs
    var showBulkImportDialog by remember { mutableStateOf(false) }
    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var studentToEdit by remember { mutableStateOf<Student?>(null) }
    var selectedRosterYear by remember { mutableStateOf("SY") }
    var selectedRosterDivision by remember { mutableStateOf("A") }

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

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E3A8A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Admin Control Desk",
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
                    IconButton(onClick = { showChangePasswordDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Change Admin Password",
                            tint = Color(0xFF1E3A8A)
                        )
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
        ) {
            // Scrollable Tab Row for All Admin Sections
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = Color(0xFF1E3A8A),
                edgePadding = 12.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Teacher Access", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Student Roster (>400+)", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Master Sheets & Cloud", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("College Excel Format", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Disciplinary & Radar", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
            }

            when (selectedTab) {
                0 -> TeacherAccessTab(
                    teachers = teachers,
                    onAddNewTeacher = { showAddTeacherDialog = true },
                    onEditTeacher = { teacher -> teacherToEdit = teacher },
                    onToggleAccess = { teacher ->
                        viewModel.toggleTeacherAccess(teacher)
                        val status = if (!teacher.isAccessGranted) "granted" else "revoked"
                        Toast.makeText(context, "Access $status for ${teacher.name}", Toast.LENGTH_SHORT).show()
                    },
                    onAssignClass = { teacher -> teacherToAssignClass = teacher },
                    onAssignSubjects = { teacher -> teacherToAssignSubjects = teacher },
                    onDeleteTeacher = { teacher -> viewModel.deleteTeacher(teacher) }
                )

                1 -> AdminStudentRosterTab(
                    viewModel = viewModel,
                    allStudents = allStudents,
                    selectedYear = selectedRosterYear,
                    selectedDivision = selectedRosterDivision,
                    onSelectYear = { selectedRosterYear = it },
                    onSelectDivision = { selectedRosterDivision = it },
                    onOpenBulkImport = { showBulkImportDialog = true },
                    onOpenAddSingle = { showAddStudentDialog = true },
                    onEditStudent = { studentToEdit = it },
                    onDeleteStudent = { st -> viewModel.deleteStudent(st) }
                )

                2 -> AdminMasterSheetsTab(
                    viewModel = viewModel,
                    context = context
                )

                3 -> CollegeExcelFormatTab(
                    viewModel = viewModel,
                    allStudents = allStudents,
                    pastSessions = pastSessions,
                    allRecords = allRecords,
                    context = context
                )

                4 -> AdminDisciplinaryRadarTab(
                    onViewAnalytics = onViewAnalytics,
                    onViewMisbehaviors = onViewMisbehaviors
                )
            }
        }
    }

    // Dialogs
    if (showAddTeacherDialog) {
        AddTeacherDialog(
            availableYears = viewModel.availableYears,
            availableDivisions = viewModel.availableDivisions,
            onDismiss = { showAddTeacherDialog = false },
            onAddTeacher = { name, email, pass, phone, facultyId, dept, desig, photoUri, isClassTeacher, year, div, subjects ->
                viewModel.addTeacher(
                    name = name,
                    email = email,
                    password = pass,
                    phone = phone,
                    facultyId = facultyId,
                    department = dept,
                    designation = desig,
                    photoUri = photoUri,
                    isClassTeacher = isClassTeacher,
                    assignedYear = year,
                    assignedDiv = div,
                    assignedSubjectsRaw = subjects
                )
                showAddTeacherDialog = false
                Toast.makeText(context, "Faculty $name added successfully!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (teacherToEdit != null) {
        EditTeacherDialog(
            teacher = teacherToEdit!!,
            availableYears = viewModel.availableYears,
            availableDivisions = viewModel.availableDivisions,
            onDismiss = { teacherToEdit = null },
            onUpdateTeacher = { updated ->
                viewModel.updateTeacher(updated)
                teacherToEdit = null
                Toast.makeText(context, "Faculty ${updated.name} updated successfully!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (teacherToAssignClass != null) {
        AssignClassTeacherDialog(
            teacher = teacherToAssignClass!!,
            availableYears = viewModel.availableYears,
            availableDivisions = viewModel.availableDivisions,
            onDismiss = { teacherToAssignClass = null },
            onSaveAssignment = { isClassTeacher, year, div ->
                viewModel.updateClassTeacherAssignment(teacherToAssignClass!!.id, isClassTeacher, year, div)
                teacherToAssignClass = null
                Toast.makeText(context, "Class Teacher assignment updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (teacherToAssignSubjects != null) {
        AssignSubjectsDialog(
            teacher = teacherToAssignSubjects!!,
            availableYears = viewModel.availableYears,
            availableDivisions = viewModel.availableDivisions,
            onDismiss = { teacherToAssignSubjects = null },
            onSaveSubjects = { subjectsRaw ->
                viewModel.updateTeacherSubjects(teacherToAssignSubjects!!.id, subjectsRaw)
                teacherToAssignSubjects = null
                Toast.makeText(context, "Assigned subjects updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showBulkImportDialog) {
        BulkImportStudentsDialog(
            initialYear = selectedRosterYear,
            initialDivision = selectedRosterDivision,
            availableYears = viewModel.availableYears,
            availableDivisions = viewModel.availableDivisions,
            onDismiss = { showBulkImportDialog = false },
            onImport = { yr, div, list, replace ->
                viewModel.bulkImportStudents(yr, div, list, replace) { count ->
                    Toast.makeText(context, "Successfully imported $count students into $yr-Div $div!", Toast.LENGTH_LONG).show()
                    showBulkImportDialog = false
                }
            }
        )
    }

    if (showAddStudentDialog) {
        AddStudentDialog(
            defaultYear = selectedRosterYear,
            defaultDivision = selectedRosterDivision,
            onDismiss = { showAddStudentDialog = false },
            onCheckDuplicate = { roll, zprn ->
                viewModel.checkStudentDuplicate(selectedRosterYear, selectedRosterDivision, roll, zprn)
            },
            onStudentAdded = { st ->
                viewModel.addStudent(st)
                showAddStudentDialog = false
                Toast.makeText(context, "Student #${st.rollNumber} added to $selectedRosterYear-Div $selectedRosterDivision!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (studentToEdit != null) {
        EditStudentDialog(
            student = studentToEdit!!,
            onDismiss = { studentToEdit = null },
            onCheckDuplicate = { roll, zprn, excludeId ->
                viewModel.checkStudentDuplicate(studentToEdit!!.year, studentToEdit!!.division, roll, zprn, excludeId)
            },
            onSaveStudent = { updated ->
                viewModel.updateStudent(updated)
                studentToEdit = null
                Toast.makeText(context, "Student profile updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

// ==========================================
// Tab 0: Teacher Access & Assignment Desk
// ==========================================
@Composable
private fun TeacherAccessTab(
    teachers: List<Teacher>,
    onAddNewTeacher: () -> Unit,
    onEditTeacher: (Teacher) -> Unit,
    onToggleAccess: (Teacher) -> Unit,
    onAssignClass: (Teacher) -> Unit,
    onAssignSubjects: (Teacher) -> Unit,
    onDeleteTeacher: (Teacher) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Top Info & Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Faculty Access Control",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Grant/revoke login, faculty profiles & assignments",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onAddNewTeacher,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Faculty", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (teachers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No faculty accounts created yet.")
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(teachers, key = { it.id }) { teacher ->
                    TeacherAccessCard(
                        teacher = teacher,
                        onEdit = { onEditTeacher(teacher) },
                        onToggleAccess = { onToggleAccess(teacher) },
                        onAssignClass = { onAssignClass(teacher) },
                        onAssignSubjects = { onAssignSubjects(teacher) },
                        onDelete = { onDeleteTeacher(teacher) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherAccessCard(
    teacher: Teacher,
    onEdit: () -> Unit,
    onToggleAccess: () -> Unit,
    onAssignClass: () -> Unit,
    onAssignSubjects: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    FacultyAvatar(
                        name = teacher.name,
                        photoUri = teacher.photoUri,
                        initials = teacher.initials,
                        size = 46.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = teacher.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        val roleInfo = listOfNotNull(
                            teacher.designation.takeIf { it.isNotBlank() },
                            teacher.department.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (roleInfo.isNotBlank()) {
                            Text(
                                text = roleInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                        }
                        Text(
                            text = teacher.email + if (teacher.phone.isNotBlank()) " | ${teacher.phone}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            fontSize = 11.sp
                        )
                    }
                }

                // Grant/Revoke Switch
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (teacher.isAccessGranted) "ACTIVE" else "REVOKED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (teacher.isAccessGranted) PresentGreenDark else Color(0xFFDC2626)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = teacher.isAccessGranted,
                        onCheckedChange = { onToggleAccess() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            // Assignments row (Responsive Column + FlowRow so buttons never clip on small screens)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (teacher.isClassTeacher) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Class Teacher: ${teacher.assignedClassYear} - Div ${teacher.assignedClassDivision}",
                                fontWeight = FontWeight.Bold,
                                color = IndigoPrimary,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        Text(
                            text = "Subject Teacher Only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    val subjects = teacher.getAssignedSubjects()
                    if (subjects.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Taught Subjects: " + subjects.joinToString(", ") { "${it.year}-${it.division} (${it.subjectName})" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Edit", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = onAssignClass,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Class", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = onAssignSubjects,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Subjects", fontSize = 11.sp)
                    }

                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// Tab 1: Student Roster & Bulk Import (>400+)
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminStudentRosterTab(
    viewModel: AttendanceViewModel,
    allStudents: List<Student>,
    selectedYear: String,
    selectedDivision: String,
    onSelectYear: (String) -> Unit,
    onSelectDivision: (String) -> Unit,
    onOpenBulkImport: () -> Unit,
    onOpenAddSingle: () -> Unit,
    onEditStudent: (Student) -> Unit,
    onDeleteStudent: (Student) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val classStudents = remember(allStudents, selectedYear, selectedDivision, searchQuery) {
        val filteredByClass = allStudents.filter { it.year == selectedYear && it.division == selectedDivision }
        if (searchQuery.isBlank()) {
            filteredByClass
        } else {
            filteredByClass.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.rollNumber.toString().contains(searchQuery) ||
                        (it.enrollmentNo?.contains(searchQuery, ignoreCase = true) == true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header & Quick Action Buttons
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Student Roster & Bulk Import (>400+)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Easily import hundreds of students from Excel/Sheets or manage individual profiles.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenBulkImport,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bulk Import (>400+)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onOpenAddSingle,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Single", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Class & Division Selector
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Year:", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
            viewModel.availableYears.forEach { yr ->
                FilterChip(
                    selected = yr == selectedYear,
                    onClick = { onSelectYear(yr) },
                    label = { Text(yr) },
                    modifier = Modifier.padding(end = 6.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Div:", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                viewModel.availableDivisions.forEach { div ->
                    FilterChip(
                        selected = div == selectedDivision,
                        onClick = { onSelectDivision(div) },
                        label = { Text(div) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by name, roll no, PRN...", fontSize = 13.sp) },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Summary bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${classStudents.size} Students in $selectedYear - Div $selectedDivision",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Total College: ${allStudents.size}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Students List
        if (classStudents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No students in $selectedYear - Div $selectedDivision.\nTap 'Bulk Import' above to paste rows from Excel!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(classStudents, key = { it.id }) { st ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                StudentAvatar(
                                    name = st.name,
                                    photoUri = st.photoUri,
                                    size = 36.dp,
                                    borderWidth = 1.5.dp,
                                    borderColor = IndigoPrimary.copy(alpha = 0.4f)
                                )

                                Spacer(modifier = Modifier.width(10.dp))

                                Column {
                                    Text(
                                        text = "#${st.rollNumber}  ${st.name}",
                                        fontWeight = FontWeight.Bold,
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
                                IconButton(onClick = { onEditStudent(st) }, modifier = Modifier.size(28.dp)) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = IndigoPrimary, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onDeleteStudent(st) }, modifier = Modifier.size(28.dp)) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// Tab 2: Master Google Sheets & Cloud Settings
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminMasterSheetsTab(
    viewModel: AttendanceViewModel,
    context: Context
) {
    val masterSpreadsheetUrl by viewModel.masterSpreadsheetUrl.collectAsState()
    val googleSheetWebhookUrl by viewModel.googleSheetWebhookUrl.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()
    val autoSyncEnabled by viewModel.autoSyncEnabled.collectAsState()

    var localMasterUrl by remember(masterSpreadsheetUrl) { mutableStateOf(masterSpreadsheetUrl) }
    var localWebhookUrl by remember(googleSheetWebhookUrl) { mutableStateOf(googleSheetWebhookUrl) }
    var localServerUrl by remember(serverUrl) { mutableStateOf(serverUrl) }
    var localAutoSync by remember(autoSyncEnabled) { mutableStateOf(autoSyncEnabled) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Master Spreadsheet Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PresentGreenContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.TableChart, contentDescription = null, tint = PresentGreenDark, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Master Google Spreadsheet",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Central workbook containing all class & division sheets",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = localMasterUrl,
                    onValueChange = { localMasterUrl = it },
                    label = { Text("Master Google Spreadsheet URL") },
                    placeholder = { Text("https://docs.google.com/spreadsheets/d/.../edit") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(imageVector = Icons.Default.Link, contentDescription = null) },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveMasterSpreadsheetUrl(localMasterUrl.trim())
                            Toast.makeText(context, "Master Spreadsheet URL saved!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save URL")
                    }

                    Button(
                        onClick = {
                            val url = localMasterUrl.trim()
                            if (url.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not open URL: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Please enter a valid Google Spreadsheet URL starting with https://", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PresentGreenDark)
                    ) {
                        Icon(imageVector = Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Master Sheet", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Direct Quick Division Sheets Grid
                Text(
                    text = "Quick Class & Division Sheet Tabs:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                listOf("SY", "TY", "FY").forEach { yr ->
                    Text(
                        text = "$yr Divisions:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        viewModel.availableDivisions.forEach { div ->
                            OutlinedButton(
                                onClick = {
                                    val url = localMasterUrl.trim()
                                    if (url.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Could not open: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "Enter Master Spreadsheet URL above first", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("$yr AIML-$div", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Google Sheet Webhook Sync (Apps Script) Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(IndigoPrimary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Live Google Sheet Sync (Webhook)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Auto-posts attendance rows directly into Google Sheet tabs",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = localWebhookUrl,
                    onValueChange = { localWebhookUrl = it },
                    label = { Text("Google Apps Script Webhook URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(imageVector = Icons.Default.Link, contentDescription = null) },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Auto-Sync on Attendance Save", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(text = "Uploads to Sheet automatically when teacher submits", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = localAutoSync,
                        onCheckedChange = { localAutoSync = it }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = localServerUrl,
                    onValueChange = { localServerUrl = it },
                    label = { Text("Optional Central API Server URL") },
                    placeholder = { Text("http://10.0.2.2:8000") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        viewModel.saveCloudSettings(
                            server = localServerUrl.trim(),
                            webhook = localWebhookUrl.trim(),
                            autoSync = localAutoSync
                        )
                        Toast.makeText(context, "Cloud & Sync Settings saved successfully!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                ) {
                    Icon(imageVector = Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Cloud Settings", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==========================================
// Tab 3: College Excel Format Tab
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollegeExcelFormatTab(
    viewModel: AttendanceViewModel,
    allStudents: List<Student>,
    pastSessions: List<com.attendi.app.data.model.AttendanceSession>,
    allRecords: List<com.attendi.app.data.model.AttendanceRecord>,
    context: Context
) {
    var selectedYear by remember { mutableStateOf("SY") }
    var selectedDivision by remember { mutableStateOf("A") }

    val classStudents = allStudents.filter { it.year == selectedYear && it.division == selectedDivision }
    val classSessions = pastSessions.filter { it.year == selectedYear && it.division == selectedDivision }
    val sessionIds = classSessions.map { it.id }.toSet()
    val classRecords = allRecords.filter { it.sessionId in sessionIds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // College Format Banner Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Official College Attendance Matrix Format",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Matches the official polytechnic register format (Row 1: Dates, Row 2: Slot times, Row 3: Subjects, Row 4+: Roll No, Enrollment, Name, Student contact, Parents contact, Mother's Contact, followed by '1' for Present and '0' for Absent).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Class Filter Selection
        Text(text = "Select Class to Generate / Export Report:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            viewModel.availableYears.forEach { yr ->
                FilterChip(
                    selected = yr == selectedYear,
                    onClick = { selectedYear = yr },
                    label = { Text(yr) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            viewModel.availableDivisions.forEach { div ->
                FilterChip(
                    selected = div == selectedDivision,
                    onClick = { selectedDivision = div },
                    label = { Text("Div $div") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Metrics for Selected Class
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "${classStudents.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = IndigoPrimary)
                    Text(text = "Enrolled", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "${classSessions.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = PresentGreenDark)
                    Text(text = "Sessions Held", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "${classRecords.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFFD97706))
                    Text(text = "Matrix Cells", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Export Action Buttons & Period Selector (Daily / Weekly / Monthly Official Reports)
        var reportPeriodType by remember { mutableStateOf("WEEKLY") }
        var reportRefDateIso by remember { mutableStateOf(viewModel.todayDate) }
        val officialReport = remember(selectedYear, selectedDivision, reportPeriodType, reportRefDateIso, allStudents, pastSessions, allRecords) {
            viewModel.buildOfficialPeriodReport(
                year = selectedYear,
                division = selectedDivision,
                periodType = reportPeriodType,
                referenceDateIso = reportRefDateIso
            )
        }

        fun shiftAdminReportDate(direction: Int) {
            try {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                val d = sdf.parse(reportRefDateIso) ?: java.util.Date()
                val cal = java.util.Calendar.getInstance().apply { time = d }
                when (reportPeriodType) {
                    "DAILY" -> cal.add(java.util.Calendar.DAY_OF_YEAR, direction)
                    "WEEKLY" -> cal.add(java.util.Calendar.DAY_OF_YEAR, direction * 7)
                    else -> cal.add(java.util.Calendar.MONTH, direction)
                }
                reportRefDateIso = sdf.format(cal.time)
            } catch (_: Exception) {}
        }

        Text(text = "Official Attendance Reports ($selectedYear - Div $selectedDivision):", fontWeight = FontWeight.Bold, fontSize = 13.sp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (key, label) ->
                FilterChip(
                    selected = reportPeriodType == key,
                    onClick = { reportPeriodType = key },
                    label = { Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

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
                IconButton(onClick = { shiftAdminReportDate(-1) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous", tint = IndigoPrimary)
                }
                Text(
                    text = officialReport.periodSubtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndigoPrimary
                )
                IconButton(onClick = { shiftAdminReportDate(1) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = IndigoPrimary)
                }
            }
        }

        // 1. Official College PDF Register (Zeal Polytechnic Format)
        Button(
            onClick = {
                if (classStudents.isEmpty()) {
                    Toast.makeText(context, "No students enrolled in $selectedYear Div $selectedDivision", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                try {
                    val file = OfficialCollegePdfTemplate.generateOfficialPeriodReportPdf(
                        context = context,
                        report = officialReport
                    )
                    OfficialCollegePdfTemplate.shareOfficialPdf(
                        context = context,
                        file = file,
                        title = "Official ${officialReport.periodType} Attendance Report - $selectedYear Div $selectedDivision"
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, "PDF Generation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A))
        ) {
            Icon(imageVector = Icons.Default.Print, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Official $reportPeriodType PDF Report", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = {
                if (classStudents.isEmpty()) {
                    Toast.makeText(context, "No students enrolled in $selectedYear Div $selectedDivision", Toast.LENGTH_SHORT).show()
                    return@OutlinedButton
                }
                try {
                    val file = ClassTeacherReportExporter.exportOfficialPeriodReportToCsv(
                        context = context,
                        report = officialReport
                    )
                    ClassTeacherReportExporter.sharePeriodReport(
                        context = context,
                        file = file,
                        title = "Official ${officialReport.periodType} Attendance CSV - $selectedYear Div $selectedDivision"
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, "CSV Export error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(imageVector = Icons.Default.FileDownload, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Official $reportPeriodType CSV", fontWeight = FontWeight.Bold)
        }

        // 2. Full Semester Register Matrix (.csv)
        Button(
            onClick = {
                if (classStudents.isEmpty()) {
                    Toast.makeText(context, "No students enrolled in $selectedYear Div $selectedDivision", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                try {
                    val file = CollegeExcelExporter.exportCollegeMatrix(
                        context = context,
                        year = selectedYear,
                        division = selectedDivision,
                        students = classStudents,
                        sessions = classSessions,
                        allRecords = classRecords
                    )
                    CollegeExcelExporter.shareCollegeMatrixFile(
                        context = context,
                        file = file,
                        title = "Official Attendance Register - $selectedYear Div $selectedDivision"
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, "Export error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
        ) {
            Icon(imageVector = Icons.Default.FileDownload, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Full Semester Register Matrix (.csv)", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = {
                if (classStudents.isEmpty()) {
                    Toast.makeText(context, "No students enrolled in $selectedYear Div $selectedDivision", Toast.LENGTH_SHORT).show()
                    return@OutlinedButton
                }
                try {
                    val file = CollegeExcelExporter.exportCollegeMatrix(
                        context = context,
                        year = selectedYear,
                        division = selectedDivision,
                        students = classStudents,
                        sessions = classSessions.takeLast(6),
                        allRecords = classRecords
                    )
                    CollegeExcelExporter.shareCollegeMatrixFile(
                        context = context,
                        file = file,
                        title = "Weekly Attendance Register - $selectedYear Div $selectedDivision"
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, "Export error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(imageVector = Icons.Default.FileDownload, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Weekly Register Matrix (Last 6 Slots)")
        }
    }
}

// ==========================================
// Tab 4: Disciplinary & Radar Shortcuts
// ==========================================
@Composable
private fun AdminDisciplinaryRadarTab(
    onViewAnalytics: () -> Unit,
    onViewMisbehaviors: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onViewAnalytics() },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFEF2F2)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Attendance Detective & Defaulter Radar (<75%)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Identify chronic absentees, bunking hours, and subject dips",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onViewMisbehaviors() },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFEF3C7)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "College Disciplinary & Misbehavior Log",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Review warnings, cautions, and student misconduct notices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ==========================================
// Dialogs for Admin Management
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTeacherDialog(
    availableYears: List<String>,
    availableDivisions: List<String>,
    onDismiss: () -> Unit,
    onAddTeacher: (
        name: String,
        email: String,
        pass: String,
        phone: String,
        facultyId: String,
        department: String,
        designation: String,
        photoUri: String?,
        isClassTeacher: Boolean,
        year: String?,
        div: String?,
        subjectsRaw: String
    ) -> Unit
) {
    // Section 1: Personal Info
    var name by remember { mutableStateOf("") }
    var facultyId by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf("") }

    // Section 2: Professional Info
    var department by remember { mutableStateOf("Artificial Intelligence & Machine Learning") }
    var designation by remember { mutableStateOf("Assistant Professor") }
    var isClassTeacher by remember { mutableStateOf(false) }
    var year by remember { mutableStateOf("SY") }
    var division by remember { mutableStateOf("A") }
    var subjectName by remember { mutableStateOf("") }

    // Section 3: Login & Access Info (Blank defaults to ZPRN on server)
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isAccessGranted by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .clip(RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Dialog Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Add New Faculty",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        Text(
                            text = "Fill in faculty details and account credentials",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider()

                // ==========================================
                // SECTION 1: FACULTY PERSONAL INFORMATION
                // ==========================================
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "1. Faculty Personal Information",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = IndigoPrimary
                        )
                    }
                }

                // Profile Photo Preview & Path Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    FacultyAvatar(
                        name = name.ifBlank { "Faculty" },
                        photoUri = photoUri.takeIf { it.isNotBlank() },
                        size = 72.dp,
                        borderWidth = 2.5.dp,
                        borderColor = IndigoPrimary
                    )
                }

                OutlinedTextField(
                    value = photoUri,
                    onValueChange = { photoUri = it },
                    label = { Text("Profile Photo URL or Path") },
                    placeholder = { Text("https://... or file path") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        if (photoUri.isNotBlank()) {
                            IconButton(onClick = { photoUri = "" }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    }
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Faculty Full Name *") },
                    placeholder = { Text("e.g. Prof. R. S. Patil") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = name.isBlank()
                )

                OutlinedTextField(
                    value = facultyId,
                    onValueChange = { facultyId = it },
                    label = { Text("Faculty ZPRN / ID *") },
                    placeholder = { Text("e.g. 11299 (also initial login password)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Contact Number") },
                    placeholder = { Text("10-digit mobile number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("College Email Address *") },
                    placeholder = { Text("faculty@zeal.edu.in") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = email.isBlank()
                )

                // ==========================================
                // SECTION 2: PROFESSIONAL INFORMATION
                // ==========================================
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "2. Professional Information",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF0D9488)
                        )
                    }
                }

                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("Department") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Designation") },
                    placeholder = { Text("Assistant Professor, HOD, Lecturer") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Class Teacher Assignment
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isClassTeacher, onCheckedChange = { isClassTeacher = it })
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Assign as Class Teacher", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        if (isClassTeacher) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Year:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                                availableYears.forEach { yr ->
                                    FilterChip(
                                        selected = yr == year,
                                        onClick = { year = yr },
                                        label = { Text(yr) },
                                        modifier = Modifier.padding(end = 4.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = IndigoPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Div:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    availableDivisions.forEach { d ->
                                        FilterChip(
                                            selected = d == division,
                                            onClick = { division = d },
                                            label = { Text(d) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = IndigoPrimary,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it },
                    label = { Text("Assigned Subjects") },
                    placeholder = { Text("e.g. RIS -SML, STP, DSP") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // ==========================================
                // SECTION 3: LOGIN AND ACCESS INFORMATION
                // ==========================================
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "3. Login and Access Information",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFFD97706)
                        )
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Login Username / Email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Initial Password (Optional)") },
                    placeholder = { Text("Leave blank to use ZPRN as initial password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Close else Icons.Default.Key,
                                contentDescription = "Toggle Password"
                            )
                        }
                    }
                )

                // Access Permission Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(text = "Application Access Permission", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = if (isAccessGranted) "Account Active (Access Granted)" else "Account Suspended (Access Revoked)",
                            fontSize = 11.sp,
                            color = if (isAccessGranted) PresentGreenDark else AbsentRedDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Switch(checked = isAccessGranted, onCheckedChange = { isAccessGranted = it })
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Footer Actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank() && email.isNotBlank()) {
                                val subjectsRaw = if (subjectName.isNotBlank()) "$year|$division|$subjectName" else ""
                                onAddTeacher(
                                    name.trim(),
                                    email.trim().lowercase(),
                                    password.trim(),
                                    phone.trim(),
                                    facultyId.trim(),
                                    department.trim(),
                                    designation.trim(),
                                    photoUri.trim().takeIf { it.isNotBlank() },
                                    isClassTeacher,
                                    year,
                                    division,
                                    subjectsRaw
                                )
                            }
                        },
                        enabled = name.isNotBlank() && email.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Faculty Profile", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTeacherDialog(
    teacher: Teacher,
    availableYears: List<String>,
    availableDivisions: List<String>,
    onDismiss: () -> Unit,
    onUpdateTeacher: (Teacher) -> Unit
) {
    // Section 1: Personal Info
    var name by remember { mutableStateOf(teacher.name) }
    var facultyId by remember { mutableStateOf(teacher.facultyId) }
    var phone by remember { mutableStateOf(teacher.phone) }
    var email by remember { mutableStateOf(teacher.email) }
    var photoUri by remember { mutableStateOf(teacher.photoUri ?: "") }

    // Section 2: Professional Info
    var department by remember { mutableStateOf(teacher.department) }
    var designation by remember { mutableStateOf(teacher.designation) }
    var isClassTeacher by remember { mutableStateOf(teacher.isClassTeacher) }
    var year by remember { mutableStateOf(teacher.assignedClassYear ?: "SY") }
    var division by remember { mutableStateOf(teacher.assignedClassDivision ?: "A") }
    var subjectsRaw by remember { mutableStateOf(teacher.assignedSubjectsRaw) }

    // Section 3: Login & Access Info (Never prefill stored passwords)
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isAccessGranted by remember { mutableStateOf(teacher.isAccessGranted) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .clip(RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Edit Faculty Profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        Text(
                            text = "Update profile, roles, and access settings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider()

                // ==========================================
                // SECTION 1: FACULTY PERSONAL INFORMATION
                // ==========================================
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "1. Faculty Personal Information",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = IndigoPrimary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    FacultyAvatar(
                        name = name.ifBlank { "Faculty" },
                        photoUri = photoUri.takeIf { it.isNotBlank() },
                        initials = teacher.initials,
                        size = 72.dp,
                        borderWidth = 2.5.dp,
                        borderColor = IndigoPrimary
                    )
                }

                OutlinedTextField(
                    value = photoUri,
                    onValueChange = { photoUri = it },
                    label = { Text("Profile Photo URL or Path") },
                    placeholder = { Text("https://... or file path") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        if (photoUri.isNotBlank()) {
                            IconButton(onClick = { photoUri = "" }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    }
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Faculty Full Name *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = name.isBlank()
                )

                OutlinedTextField(
                    value = facultyId,
                    onValueChange = { facultyId = it },
                    label = { Text("Faculty ID") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Contact Number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("College Email Address *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = email.isBlank()
                )

                // ==========================================
                // SECTION 2: PROFESSIONAL INFORMATION
                // ==========================================
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "2. Professional Information",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF0D9488)
                        )
                    }
                }

                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("Department") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Designation") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isClassTeacher, onCheckedChange = { isClassTeacher = it })
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Assign as Class Teacher", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        if (isClassTeacher) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Year:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                                availableYears.forEach { yr ->
                                    FilterChip(
                                        selected = yr == year,
                                        onClick = { year = yr },
                                        label = { Text(yr) },
                                        modifier = Modifier.padding(end = 4.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = IndigoPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Div:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    availableDivisions.forEach { d ->
                                        FilterChip(
                                            selected = d == division,
                                            onClick = { division = d },
                                            label = { Text(d) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = IndigoPrimary,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = subjectsRaw,
                    onValueChange = { subjectsRaw = it },
                    label = { Text("Assigned Subjects Raw String") },
                    placeholder = { Text("SY|D|RIS -SML;SY|D|STP") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // ==========================================
                // SECTION 3: LOGIN AND ACCESS INFORMATION
                // ==========================================
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "3. Login and Access Information",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFFD97706)
                        )
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Login Username / Email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Reset Password (Optional)") },
                    placeholder = { Text("Leave blank to keep current password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Close else Icons.Default.Key,
                                contentDescription = "Toggle Password"
                            )
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(text = "Application Access Permission", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = if (isAccessGranted) "Account Active (Access Granted)" else "Account Suspended (Access Revoked)",
                            fontSize = 11.sp,
                            color = if (isAccessGranted) PresentGreenDark else AbsentRedDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Switch(checked = isAccessGranted, onCheckedChange = { isAccessGranted = it })
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Footer Actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank() && email.isNotBlank()) {
                                onUpdateTeacher(
                                    teacher.copy(
                                        name = name.trim(),
                                        facultyId = facultyId.trim(),
                                        email = email.trim().lowercase(),
                                        password = password.trim(),
                                        phone = phone.trim(),
                                        department = department.trim(),
                                        designation = designation.trim(),
                                        photoUri = photoUri.trim().takeIf { it.isNotBlank() },
                                        isClassTeacher = isClassTeacher,
                                        assignedClassYear = if (isClassTeacher) year else null,
                                        assignedClassDivision = if (isClassTeacher) division else null,
                                        assignedSubjectsRaw = subjectsRaw.trim(),
                                        isAccessGranted = isAccessGranted
                                    )
                                )
                            }
                        },
                        enabled = name.isNotBlank() && email.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Update Faculty Profile", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignClassTeacherDialog(
    teacher: Teacher,
    availableYears: List<String>,
    availableDivisions: List<String>,
    onDismiss: () -> Unit,
    onSaveAssignment: (isClassTeacher: Boolean, year: String?, div: String?) -> Unit
) {
    var isClassTeacher by remember { mutableStateOf(teacher.isClassTeacher) }
    var year by remember { mutableStateOf(teacher.assignedClassYear ?: "SY") }
    var division by remember { mutableStateOf(teacher.assignedClassDivision ?: "A") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Assign Class Teacher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(text = "Faculty: ${teacher.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isClassTeacher, onCheckedChange = { isClassTeacher = it })
                    Text(text = "Appoint as Class Teacher", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                if (isClassTeacher) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Year:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                            availableYears.forEach { yr ->
                                FilterChip(
                                    selected = yr == year,
                                    onClick = { year = yr },
                                    label = { Text(yr) },
                                    modifier = Modifier.padding(end = 4.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = IndigoPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Div:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                availableDivisions.forEach { d ->
                                    FilterChip(
                                        selected = d == division,
                                        onClick = { division = d },
                                        label = { Text(d) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = IndigoPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveAssignment(isClassTeacher, year, division) },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Assignment", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignSubjectsDialog(
    teacher: Teacher,
    availableYears: List<String>,
    availableDivisions: List<String>,
    onDismiss: () -> Unit,
    onSaveSubjects: (subjectsRaw: String) -> Unit
) {
    var year by remember { mutableStateOf("SY") }
    var division by remember { mutableStateOf("A") }
    var subjectName by remember { mutableStateOf("") }

    val currentList = remember { teacher.getAssignedSubjects().toMutableList() }
    var subjectsListState by remember { mutableStateOf(currentList) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "Assign Subjects to Faculty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(text = "Faculty: ${teacher.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                // Add New Subject input
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Year:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                            availableYears.forEach { yr ->
                                FilterChip(
                                    selected = yr == year,
                                    onClick = { year = yr },
                                    label = { Text(yr) },
                                    modifier = Modifier.padding(end = 4.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = IndigoPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Div:", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(45.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                availableDivisions.forEach { d ->
                                    FilterChip(
                                        selected = d == division,
                                        onClick = { division = d },
                                        label = { Text(d) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = IndigoPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = subjectName,
                            onValueChange = { subjectName = it },
                            label = { Text("Subject Name (e.g. Java Programming)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                if (subjectName.isNotBlank()) {
                                    subjectsListState = (subjectsListState + com.attendi.app.data.model.AssignedSubjectItem(year, division, subjectName.trim())).toMutableList()
                                    subjectName = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("+ Add Subject to Faculty")
                        }
                    }
                }

                // Currently assigned
                Text(text = "Current Assigned Subjects (${subjectsListState.size}):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    subjectsListState.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "• ${item.year}-${item.division}: ${item.subjectName}", fontSize = 13.sp)
                            IconButton(
                                onClick = {
                                    val updated = subjectsListState.toMutableList()
                                    updated.removeAt(index)
                                    subjectsListState = updated
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Remove", tint = Color.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val raw = subjectsListState.joinToString(";") { "${it.year}|${it.division}|${it.subjectName}" }
                            onSaveSubjects(raw)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
