package com.attendi.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendi.app.data.model.Student
import com.attendi.app.ui.theme.IndigoPrimary
import kotlinx.coroutines.launch

fun isValidIndianPhoneNumber(phone: String): Boolean {
    if (phone.isBlank()) return true // Optional fields
    val clean = phone.replace(Regex("[^0-9]"), "")
    return clean.length == 10 || (clean.length == 12 && clean.startsWith("91")) || (clean.length == 11 && clean.startsWith("0"))
}

@Composable
fun AddStudentDialog(
    defaultYear: String,
    defaultDivision: String,
    onDismiss: () -> Unit,
    onCheckDuplicate: (suspend (roll: Int, zprn: String) -> String?)? = null,
    onStudentAdded: (Student) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    // 6 Official Fields
    var rollNoText by remember { mutableStateOf("") }
    var zprnText by remember { mutableStateOf("") }
    var nameText by remember { mutableStateOf("") }
    var studentPhoneText by remember { mutableStateOf("") }
    var fatherPhoneText by remember { mutableStateOf("") }
    var motherPhoneText by remember { mutableStateOf("") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Student ($defaultYear - Div $defaultDivision)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Roll No.
                OutlinedTextField(
                    value = rollNoText,
                    onValueChange = {
                        if (it.all { char -> char.isDigit() }) rollNoText = it
                    },
                    label = { Text("Roll No. *") },
                    placeholder = { Text("e.g. 15") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 2. ZPRN (University / Registration Number)
                OutlinedTextField(
                    value = zprnText,
                    onValueChange = { zprnText = it },
                    label = { Text("ZPRN * (Registration / Enrollment No.)") },
                    placeholder = { Text("e.g. 25252270526") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 3. Student Name
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Student Name (Full Name) *") },
                    placeholder = { Text("e.g. ALHAT SANKALPA SANDEEP") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 4. Student Phone
                OutlinedTextField(
                    value = studentPhoneText,
                    onValueChange = { studentPhoneText = it },
                    label = { Text("Student Phone (10 Digits)") },
                    placeholder = { Text("e.g. 9850665310") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 5. Father Phone
                OutlinedTextField(
                    value = fatherPhoneText,
                    onValueChange = { fatherPhoneText = it },
                    label = { Text("Father Phone (10 Digits)") },
                    placeholder = { Text("e.g. 9850665310") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // 6. Mother Phone
                OutlinedTextField(
                    value = motherPhoneText,
                    onValueChange = { motherPhoneText = it },
                    label = { Text("Mother Phone (10 Digits)") },
                    placeholder = { Text("e.g. 7263812282") },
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val roll = rollNoText.toIntOrNull()
                    if (roll == null || roll <= 0) {
                        errorMessage = "Please enter a valid Roll Number"
                        return@Button
                    }
                    if (zprnText.trim().isBlank()) {
                        errorMessage = "Please enter the student's ZPRN"
                        return@Button
                    }
                    if (nameText.trim().isBlank()) {
                        errorMessage = "Please enter student's Full Name"
                        return@Button
                    }

                    // Phone Validations
                    if (studentPhoneText.isNotBlank() && !isValidIndianPhoneNumber(studentPhoneText)) {
                        errorMessage = "Student Phone must be a valid 10-digit Indian mobile number"
                        return@Button
                    }
                    if (fatherPhoneText.isNotBlank() && !isValidIndianPhoneNumber(fatherPhoneText)) {
                        errorMessage = "Father Phone must be a valid 10-digit Indian mobile number"
                        return@Button
                    }
                    if (motherPhoneText.isNotBlank() && !isValidIndianPhoneNumber(motherPhoneText)) {
                        errorMessage = "Mother Phone must be a valid 10-digit Indian mobile number"
                        return@Button
                    }

                    coroutineScope.launch {
                        isChecking = true
                        if (onCheckDuplicate != null) {
                            val dupError = onCheckDuplicate(roll, zprnText.trim())
                            if (dupError != null) {
                                errorMessage = dupError
                                isChecking = false
                                return@launch
                            }
                        }
                        isChecking = false

                        val student = Student(
                            rollNumber = roll,
                            name = nameText.trim().uppercase(),
                            enrollmentNo = zprnText.trim(),
                            year = defaultYear,
                            division = defaultDivision,
                            contact = studentPhoneText.trim().ifBlank { null },
                            parentContact = fatherPhoneText.trim().ifBlank { null },
                            motherContact = motherPhoneText.trim().ifBlank { null }
                        )
                        onStudentAdded(student)
                    }
                },
                enabled = !isChecking,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isChecking) "Checking..." else "Add Student", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
