package com.privatecall.app.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatecall.app.domain.model.RecordingCapabilityReport
import com.privatecall.app.presentation.theme.*

@Composable
fun SettingsScreen(
    capabilityReport: RecordingCapabilityReport,
    wifiOnlyUpload: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
    onClearAllRecordings: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showAccountDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceLight)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Security, Storage & Privacy Policies",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        },
        containerColor = BackgroundLight,
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Privacy & Network Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                modifier = Modifier.fillMaxWidth().border(1.dp, OutlineLight, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Sync & Network Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Upload over Wi-Fi only", style = MaterialTheme.typography.titleMedium, fontSize = 14.sp)
                            Text("Prevent cellular data usage when uploading encrypted ciphertext.", style = MaterialTheme.typography.bodyMedium, fontSize = 12.sp)
                        }
                        Switch(
                            checked = wifiOnlyUpload,
                            onCheckedChange = onToggleWifiOnly,
                            colors = SwitchDefaults.colors(checkedThumbColor = PrimaryBlue)
                        )
                    }
                }
            }

            // 2. Encryption & Security Status
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                modifier = Modifier.fillMaxWidth().border(1.dp, OutlineLight, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Cryptographic Security", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(12.dp))
                    SettingsInfoRow(label = "Payload Cipher", value = "AES-256-GCM")
                    SettingsInfoRow(label = "Master Key Storage", value = "Android KeyStore (Hardware)")
                    SettingsInfoRow(label = "Contact Matching", value = "100% Local (Zero Contact Upload)")
                    SettingsInfoRow(label = "Backend Encryption", value = "Zero-Knowledge (Ciphertext Only)")
                }
            }

            // 3. Danger Zone Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StatusErrorContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().border(1.dp, StatusError.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Data Management & Deletion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = StatusError)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { showDeleteConfirmDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete All Local Recordings", color = SurfaceLight)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showAccountDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete Account & Cloud Data")
                    }
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete All Recordings?") },
            text = { Text("This will permanently remove all encrypted recording files and database metadata from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllRecordings()
                    showDeleteConfirmDialog = false
                }) {
                    Text("Delete", color = StatusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAccountDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDeleteDialog = false },
            title = { Text("Permanently Delete Account?") },
            text = { Text("In compliance with Google Play policy, this will delete your account and cascade-delete all private S3 object files. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAccount()
                    showAccountDeleteDialog = false
                }) {
                    Text("Delete Forever", color = StatusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun SettingsInfoRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = TextPrimary)
    }
}
