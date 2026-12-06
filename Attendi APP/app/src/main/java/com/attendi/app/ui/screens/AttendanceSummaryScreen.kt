package com.attendi.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Send
import com.attendi.app.data.export.PdfReportGenerator
import com.attendi.app.data.export.WhatsAppDispatcher
import com.attendi.app.ui.components.StudentAvatar
import com.attendi.app.ui.theme.AbsentRed
import com.attendi.app.ui.theme.AbsentRedContainer
import com.attendi.app.ui.theme.AbsentRedDark
import com.attendi.app.ui.theme.IndigoPrimary
import com.attendi.app.ui.theme.PresentGreen
import com.attendi.app.ui.theme.PresentGreenContainer
import com.attendi.app.ui.theme.PresentGreenDark
import com.attendi.app.ui.viewmodel.AttendanceViewModel

enum class SummaryFilter {
    ALL, PRESENT, ABSENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceSummaryScreen(
    viewModel: AttendanceViewModel,
    onNavigateBack: () -> Unit,
    onFinishAndGoHome: () -> Unit
) {
    val context = LocalContext.current
    val students by viewModel.currentClassStudents.collectAsState()
    val attendanceMap by viewModel.attendanceMap.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedDivision by viewModel.selectedDivision.collectAsState()
    val selectedSubject by viewModel.selectedSubject.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val selectedTimeSlot by viewModel.selectedTimeSlot.collectAsState()
    val currentRole by viewModel.currentRole.collectAsState()

    var activeFilter by remember { mutableStateOf(SummaryFilter.ALL) }
    var isSaving by remember { mutableStateOf(false) }

    val total = students.size
    val presentStudents = students.filter { attendanceMap[it.id] == true }
    val absentStudents = students.filter { attendanceMap[it.id] != true }
    val presentCount = presentStudents.size
    val absentCount = absentStudents.size
    val percentage = if (total > 0) (presentCount.toFloat() / total * 100f) else 0f

    val displayedStudents = when (activeFilter) {
        SummaryFilter.ALL -> students
        SummaryFilter.PRESENT -> presentStudents
        SummaryFilter.ABSENT -> absentStudents
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Attendance Summary",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to marking"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val absentRolls = absentStudents.joinToString(", ") { "#${it.rollNumber}" }
                                .ifEmpty { "None" }
                            val summaryText = buildString {
                                appendLine("📋 *Attendi Attendance Report*")
                                appendLine("Class: $selectedYear - Div $selectedDivision")
                                appendLine("Subject: $selectedSubject")
                                appendLine("Date: $selectedDate")
                                appendLine("Total Students: $total")
                                appendLine("Present: $presentCount (${String.format("%.1f", percentage)}%)")
                                appendLine("Absent: $absentCount")
                                appendLine("Absent Roll Numbers: $absentRolls")
                            }

                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, summaryText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Attendance Report"))
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Report"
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
        ) {
            // Metrics Overview Cards
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "$selectedYear - Division $selectedDivision • $selectedSubject",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Date: $selectedDate  |  Time Slot: $selectedTimeSlot",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Total
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$total",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Total",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Present
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = PresentGreenContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$presentCount",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PresentGreenDark
                                )
                                Text(
                                    text = "${String.format("%.0f", percentage)}% Present",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PresentGreenDark
                                )
                            }
                        }

                        // Absent
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = AbsentRedContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$absentCount",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AbsentRedDark
                                )
                                Text(
                                    text = "Absent",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AbsentRedDark
                                )
                            }
                        }
                    }
                }
            }

            // 1-Click WhatsApp Parents Group Broadcaster (Class Teacher & Admin)
            if (currentRole.canShareToWhatsAppGroup) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFDCF8C6)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = null,
                                tint = Color(0xFF075E54),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Share to Parents WhatsApp Group",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = Color(0xFF075E54)
                                )
                                Text(
                                    text = "1-Click broadcast: lecture summary & absentees",
                                    fontSize = 11.sp,
                                    color = Color(0xFF128C7E)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val session = com.attendi.app.data.model.AttendanceSession(
                                    year = selectedYear,
                                    division = selectedDivision,
                                    subject = selectedSubject,
                                    date = selectedDate,
                                    timeSlot = selectedTimeSlot,
                                    totalStudents = total,
                                    presentCount = presentCount,
                                    absentCount = absentCount
                                )
                                val records = students.map { student ->
                                    com.attendi.app.data.model.AttendanceRecord(
                                        sessionId = 0L,
                                        studentId = student.id,
                                        studentRollNumber = student.rollNumber,
                                        studentName = student.name,
                                        isPresent = attendanceMap[student.id] == true
                                    )
                                }
                                WhatsAppDispatcher.shareClassAttendanceToWhatsApp(context, session, records)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Share 📢", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeFilter == SummaryFilter.ALL,
                    onClick = { activeFilter = SummaryFilter.ALL },
                    label = { Text("All ($total)") }
                )
                FilterChip(
                    selected = activeFilter == SummaryFilter.PRESENT,
                    onClick = { activeFilter = SummaryFilter.PRESENT },
                    label = { Text("Present ($presentCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PresentGreenContainer,
                        selectedLabelColor = PresentGreenDark
                    )
                )
                FilterChip(
                    selected = activeFilter == SummaryFilter.ABSENT,
                    onClick = { activeFilter = SummaryFilter.ABSENT },
                    label = { Text("Absent ($absentCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AbsentRedContainer,
                        selectedLabelColor = AbsentRedDark
                    )
                )
            }

            // Instruction Note
            Text(
                text = "Tap on any student below to toggle Present / Absent status",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Student Review List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayedStudents, key = { it.id }) { student ->
                    val isPresent = attendanceMap[student.id] == true
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleStudentStatus(student.id) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                StudentAvatar(
                                    name = student.name,
                                    photoUri = student.photoUri,
                                    size = 48.dp,
                                    borderWidth = 2.dp,
                                    borderColor = if (isPresent) PresentGreen else AbsentRed
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = IndigoPrimary.copy(alpha = 0.1f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "#${student.rollNumber}",
                                                color = IndigoPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = student.name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                            maxLines = 1
                                        )
                                    }

                                    val zprnDisplay = student.zprn.ifBlank { student.enrollmentNo ?: "" }
                                    if (zprnDisplay.isNotBlank()) {
                                        Text(
                                            text = "ZPRN: $zprnDisplay",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Interactive Toggle Chip
                                Surface(
                                    onClick = { viewModel.toggleStudentStatus(student.id) },
                                    color = if (isPresent) PresentGreenContainer else AbsentRedContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isPresent) Icons.Default.Check else Icons.Default.Close,
                                            contentDescription = null,
                                            tint = if (isPresent) PresentGreenDark else AbsentRedDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isPresent) "Present" else "Absent",
                                            color = if (isPresent) PresentGreenDark else AbsentRedDark,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }

                                if (currentRole.canShareToWhatsAppIndividual) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            val dummySession = com.attendi.app.data.model.AttendanceSession(
                                                year = selectedYear,
                                                division = selectedDivision,
                                                subject = selectedSubject,
                                                date = selectedDate,
                                                timeSlot = selectedTimeSlot,
                                                totalStudents = total,
                                                presentCount = presentCount,
                                                absentCount = absentCount
                                            )
                                            WhatsAppDispatcher.shareIndividualAttendanceToParent(
                                                context = context,
                                                studentName = student.name,
                                                rollNumber = student.rollNumber,
                                                contact = student.contact ?: "",
                                                year = selectedYear,
                                                division = selectedDivision,
                                                session = dummySession,
                                                isPresent = isPresent
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Chat,
                                            contentDescription = "WhatsApp Parent",
                                            tint = if (isPresent) Color(0xFF25D366) else Color(0xFFDC2626),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Row: Export Excel & Confirm/Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Export Excel CSV Button
                OutlinedButton(
                    onClick = {
                        try {
                            val dummySession = com.attendi.app.data.model.AttendanceSession(
                                year = selectedYear,
                                division = selectedDivision,
                                subject = selectedSubject,
                                date = selectedDate,
                                totalStudents = total,
                                presentCount = presentCount,
                                absentCount = absentCount
                            )
                            val dummyRecords = students.map { student ->
                                com.attendi.app.data.model.AttendanceRecord(
                                    sessionId = 0L,
                                    studentId = student.id,
                                    studentRollNumber = student.rollNumber,
                                    studentName = student.name,
                                    isPresent = attendanceMap[student.id] == true
                                )
                            }
                            val csvFile = com.attendi.app.data.export.ExcelExporter.exportToCsv(
                                context,
                                dummySession,
                                dummyRecords
                            )
                            com.attendi.app.data.export.ExcelExporter.shareCsvFile(
                                context,
                                csvFile,
                                "Attendance Excel Sheet - $selectedYear Div $selectedDivision ($selectedDate)"
                            )
                        } catch (e: Exception) {
                            Toast.makeText(context, "Error exporting Excel: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Export Excel",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                // Confirm & Save Attendance Button (Immediate Local + Background Cloud Sync)
                Button(
                    onClick = {
                        if (isSaving) return@Button
                        if (students.isEmpty()) {
                            Toast.makeText(context, "No students enrolled to save attendance.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isSaving = true
                        viewModel.saveAttendanceSession { sessionId, isCloudSynced ->
                            isSaving = false
                            Toast.makeText(context, "Attendance saved successfully.", Toast.LENGTH_SHORT).show()
                            onFinishAndGoHome()
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1.5f)
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoPrimary
                    )
                ) {
                    if (isSaving) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save Attendance",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
