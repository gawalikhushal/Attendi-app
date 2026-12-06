package com.attendi.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.attendi.app.data.model.Student
import com.attendi.app.ui.theme.IndigoPrimary
import com.attendi.app.ui.theme.PresentGreenDark

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkImportStudentsDialog(
    initialYear: String = "SY",
    initialDivision: String = "A",
    availableYears: List<String> = listOf("FY", "SY", "TY"),
    availableDivisions: List<String> = listOf("A", "B", "C", "D", "E", "F"),
    onDismiss: () -> Unit,
    onImport: (year: String, division: String, students: List<Student>, replaceExisting: Boolean) -> Unit
) {
    val context = LocalContext.current
    var selectedYear by remember { mutableStateOf(initialYear) }
    var selectedDivision by remember { mutableStateOf(initialDivision) }
    var rawText by remember { mutableStateOf("") }
    var replaceExisting by remember { mutableStateOf(false) }

    // Parse students whenever rawText, year, or division changes
    val parsedStudents by remember(rawText, selectedYear, selectedDivision) {
        derivedStateOf {
            parseRawStudentData(rawText, selectedYear, selectedDivision)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IndigoPrimary.copy(alpha = 0.12f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = null,
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Bulk Student Import (>400+)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "Paste directly from Excel, Sheets, or CSV",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(14.dp))

                // Target Class Selection
                Text(
                    text = "1. Select Target Class & Division",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Year:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(50.dp))
                    availableYears.forEach { yr ->
                        FilterChip(
                            selected = yr == selectedYear,
                            onClick = { selectedYear = yr },
                            label = { Text(yr, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.padding(end = 6.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IndigoPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Div:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(50.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        availableDivisions.forEach { div ->
                            FilterChip(
                                selected = div == selectedDivision,
                                onClick = { selectedDivision = div },
                                label = { Text(div, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IndigoPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Sample Format & Instructions
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Columns: Roll No | Enrollment No | Name | Student Phone | Parent Phone | Mother Phone",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val sample = """
1	25252270526	ALHAT SANKALPA SANDEEP	9850665310	9850665310	7263812282
2	25252270357	AMALE ISHWARI GANESH	8888450605	8888450605	7499746311
3	25252270350	ATTAR ALFIYA GAFFAR	8600818341	9067331255	8766740874
4	25252270358	BANGALE SWAMINI YOGESH	7972429374	8483844516	8483844516
5	25252270534	BHAGAT SIDDHARTH SANJAY	9850792520	7741002910	9325419136
                                """.trimIndent()
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Sample Student Data", sample))
                                Toast.makeText(context, "Sample data copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy Sample", fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Input Field
                Text(
                    text = "2. Paste Student Rows Here",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = {
                        Text(
                            text = "Paste rows copied from Excel, Google Sheets, or CSV file...\n\nExample:\n1	25252270526	ALHAT SANKALPA SANDEEP	9850665310	9850665310	7263812282\n2	25252270357	AMALE ISHWARI GANESH	8888450605	8888450605	7499746311",
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Parse Status & Preview
                if (parsedStudents.isNotEmpty()) {
                    Surface(
                        color = Color(0xFFECFDF5),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = PresentGreenDark, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "✅ Validated ${parsedStudents.size} students ready to import into $selectedYear - Div $selectedDivision",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = PresentGreenDark
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Preview (First 3 students):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    parsedStudents.take(3).forEach { st ->
                        Text(
                            text = "#${st.rollNumber} • ${st.name} (ZPRN: ${st.zprn.ifBlank { "N/A" }})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (rawText.isNotBlank()) {
                    Text(
                        text = "⚠️ Could not parse student rows. Ensure format is: Roll <tab or comma> Enrollment <tab or comma> Name",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Option: Replace vs Append
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = replaceExisting,
                        onCheckedChange = { replaceExisting = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Replace existing students in $selectedYear - Div $selectedDivision (Clear old list)",
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            if (parsedStudents.isEmpty()) {
                                Toast.makeText(context, "Please paste at least one valid student row", Toast.LENGTH_SHORT).show()
                            } else {
                                onImport(selectedYear, selectedDivision, parsedStudents, replaceExisting)
                            }
                        },
                        enabled = parsedStudents.isNotEmpty(),
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                    ) {
                        Text("Import ${parsedStudents.size} Students", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Robust parser that handles tab-separated (direct Excel copy-paste),
 * comma-separated (CSV), or semicolon-separated lines.
 * Automatically skips header rows.
 */
fun parseRawStudentData(raw: String, year: String, division: String): List<Student> {
    if (raw.isBlank()) return emptyList()

    val lines = raw.lines()
    val results = mutableListOf<Student>()

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue

        // Check if header row
        val lower = trimmed.lowercase()
        if (lower.contains("roll") && (lower.contains("name") || lower.contains("enrollment"))) {
            continue // Skip header row
        }

        // Determine separator: tab, comma, or semicolon
        val tokens = when {
            trimmed.contains("\t") -> trimmed.split("\t")
            trimmed.contains(",") -> trimmed.split(",")
            trimmed.contains(";") -> trimmed.split(";")
            else -> trimmed.split(Regex("\\s{2,}")) // 2 or more spaces
        }.map { it.trim() }.filter { it.isNotEmpty() }

        if (tokens.isEmpty()) continue

        // Column 0: Roll Number
        val roll = tokens[0].toIntOrNull() ?: continue

        // Column 1: Enrollment / PRN or Name
        val enrollment: String?
        val name: String
        var studentContact: String? = null
        var parentContact: String? = null
        var motherContact: String? = null

        if (tokens.size >= 3) {
            // Check if tokens[1] looks like an enrollment number (numeric or length >= 8)
            if (tokens[1].all { it.isDigit() } && tokens[1].length >= 5) {
                enrollment = tokens[1]
                name = tokens[2]
                studentContact = tokens.getOrNull(3)?.takeIf { it.isNotBlank() }
                parentContact = tokens.getOrNull(4)?.takeIf { it.isNotBlank() }
                motherContact = tokens.getOrNull(5)?.takeIf { it.isNotBlank() }
            } else {
                // tokens[1] is name, tokens[2] is enrollment or phone
                name = tokens[1]
                enrollment = tokens.getOrNull(2)
                studentContact = tokens.getOrNull(3)
                parentContact = tokens.getOrNull(4)
                motherContact = tokens.getOrNull(5)
            }
        } else if (tokens.size == 2) {
            // tokens[0] = roll, tokens[1] = name
            name = tokens[1]
            enrollment = null
        } else {
            continue
        }

        results.add(
            Student(
                id = 0L,
                rollNumber = roll,
                name = name.uppercase(),
                year = year,
                division = division,
                enrollmentNo = enrollment,
                contact = studentContact,
                parentContact = parentContact,
                motherContact = motherContact,
                photoUri = null
            )
        )
    }

    return results.sortedBy { it.rollNumber }
}
