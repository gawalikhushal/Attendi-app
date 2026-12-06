package com.attendi.app.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendi.app.ui.theme.AbsentRed
import com.attendi.app.ui.theme.IndigoPrimary
import com.attendi.app.ui.theme.PresentGreen
import com.attendi.app.ui.viewmodel.AttendanceViewModel

@Composable
fun CloudSettingsDialog(
    viewModel: AttendanceViewModel,
    onDismiss: () -> Unit
) {
    val serverUrl by viewModel.serverUrl.collectAsState()
    val googleSheetWebhookUrl by viewModel.googleSheetWebhookUrl.collectAsState()
    val autoSyncEnabled by viewModel.autoSyncEnabled.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var tempServerUrl by remember { mutableStateOf(serverUrl) }
    var tempSheetUrl by remember { mutableStateOf(googleSheetWebhookUrl) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var batchSyncMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Cloud,
                    contentDescription = null,
                    tint = IndigoPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cloud & Excel Sync Setup",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Configure where your attendance records and master Excel sheets are stored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Server URL input
                OutlinedTextField(
                    value = tempServerUrl,
                    onValueChange = { tempServerUrl = it },
                    label = { Text("Attendi Server URL") },
                    placeholder = { Text("http://10.0.2.2:8000 or http://192.168.x.x:8000") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Test Connection Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.updateServerUrl(tempServerUrl)
                            viewModel.testServerConnection { success, message ->
                                testResult = Pair(success, message)
                            }
                        },
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(imageVector = Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Test Connection")
                    }
                }

                // Test result banner
                if (testResult != null) {
                    val (success, msg) = testResult!!
                    Surface(
                        color = if (success) PresentGreen.copy(alpha = 0.15f) else AbsentRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (success) Icons.Default.CheckCircle else Icons.Default.Error,
                                contentDescription = null,
                                tint = if (success) PresentGreen else AbsentRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg,
                                fontSize = 12.sp,
                                color = if (success) PresentGreen else AbsentRed,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Google Sheets Webhook URL (Optional)
                OutlinedTextField(
                    value = tempSheetUrl,
                    onValueChange = { tempSheetUrl = it },
                    label = { Text("Google Sheet Webhook (Optional)") },
                    placeholder = { Text("https://script.google.com/macros/s/...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Auto-sync switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Sync on Save",
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Automatically upload attendance when finishing",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { viewModel.updateAutoSync(it) }
                    )
                }

                // Batch Sync Button
                OutlinedButton(
                    onClick = {
                        viewModel.syncAllPendingSessions { count ->
                            batchSyncMsg = "Synced $count pending attendance session(s)!"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sync Pending Offline Sessions")
                }

                if (batchSyncMsg != null) {
                    Text(
                        text = batchSyncMsg ?: "",
                        color = PresentGreen,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.updateServerUrl(tempServerUrl)
                    viewModel.updateGoogleSheetWebhookUrl(tempSheetUrl)
                    onDismiss()
                }
            ) {
                Text("Save Settings")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
