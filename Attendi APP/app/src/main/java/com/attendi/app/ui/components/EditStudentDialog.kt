package com.attendi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.attendi.app.data.model.Student
import com.attendi.app.ui.theme.IndigoPrimary
import kotlinx.coroutines.launch

@Composable
fun EditStudentDialog(
    student: Student,
    onDismiss: () -> Unit,
    onCheckDuplicate: (suspend (roll: Int, zprn: String, excludeId: Long) -> String?)? = null,
    onSaveStudent: (Student) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    // 6 Official Fields
    var rollNumberStr by remember { mutableStateOf(student.rollNumber.toString()) }
    var zprn by remember { mutableStateOf(student.enrollmentNo ?: "") }
    var name by remember { mutableStateOf(student.name) }
    var studentPhone by remember { mutableStateOf(student.contact ?: "") }
    var fatherPhone by remember { mutableStateOf(student.parentContact ?: "") }
    var motherPhone by remember { mutableStateOf(student.motherContact ?: "") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }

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
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(IndigoPrimary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Edit Student Profile",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${student.year} - Div ${student.division}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // 1. Roll No.
                OutlinedTextField(
                    value = rollNumberStr,
                    onValueChange = {
                        if (it.all { char -> char.isDigit() }) rollNumberStr = it
                    },
                    label = { Text("Roll No. *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 2. ZPRN (University / Registration Number)
                OutlinedTextField(
                    value = zprn,
                    onValueChange = { zprn = it },
                    label = { Text("ZPRN * (Registration / Enrollment No.)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 3. Student Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Student Name (Full Name) *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 4. Student Phone
                OutlinedTextField(
                    value = studentPhone,
                    onValueChange = { studentPhone = it },
                    label = { Text("Student Phone (10 Digits)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 5. Father Phone
                OutlinedTextField(
                    value = fatherPhone,
                    onValueChange = { fatherPhone = it },
                    label = { Text("Father Phone (10 Digits)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 6. Mother Phone
                OutlinedTextField(
                    value = motherPhone,
                    onValueChange = { motherPhone = it },
                    label = { Text("Mother Phone (10 Digits)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Cancel")
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Button(
                        onClick = {
                            val parsedRoll = rollNumberStr.toIntOrNull()
                            if (parsedRoll == null || parsedRoll <= 0) {
                                errorMessage = "Please enter a valid Roll Number"
                                return@Button
                            }
                            if (zprn.trim().isBlank()) {
                                errorMessage = "Please enter the student's ZPRN"
                                return@Button
                            }
                            if (name.trim().isBlank()) {
                                errorMessage = "Please enter student's Full Name"
                                return@Button
                            }

                            // Phone validation
                            if (studentPhone.isNotBlank() && !isValidIndianPhoneNumber(studentPhone)) {
                                errorMessage = "Student Phone must be a valid 10-digit Indian mobile number"
                                return@Button
                            }
                            if (fatherPhone.isNotBlank() && !isValidIndianPhoneNumber(fatherPhone)) {
                                errorMessage = "Father Phone must be a valid 10-digit Indian mobile number"
                                return@Button
                            }
                            if (motherPhone.isNotBlank() && !isValidIndianPhoneNumber(motherPhone)) {
                                errorMessage = "Mother Phone must be a valid 10-digit Indian mobile number"
                                return@Button
                            }

                            coroutineScope.launch {
                                isChecking = true
                                if (onCheckDuplicate != null) {
                                    val dupError = onCheckDuplicate(parsedRoll, zprn.trim(), student.id)
                                    if (dupError != null) {
                                        errorMessage = dupError
                                        isChecking = false
                                        return@launch
                                    }
                                }
                                isChecking = false

                                val updated = student.copy(
                                    rollNumber = parsedRoll,
                                    name = name.trim().uppercase(),
                                    enrollmentNo = zprn.trim(),
                                    contact = studentPhone.trim().ifBlank { null },
                                    parentContact = fatherPhone.trim().ifBlank { null },
                                    motherContact = motherPhone.trim().ifBlank { null }
                                )
                                onSaveStudent(updated)
                                onDismiss()
                            }
                        },
                        enabled = !isChecking,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (isChecking) "Checking..." else "Save Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
