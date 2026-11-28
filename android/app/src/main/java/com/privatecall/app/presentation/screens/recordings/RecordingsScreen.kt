package com.privatecall.app.presentation.screens.recordings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatecall.app.data.local.entity.RecordingEntity
import com.privatecall.app.presentation.screens.dashboard.BadgePill
import com.privatecall.app.presentation.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordingsScreen(
    recordings: List<RecordingEntity>,
    onPlayRecording: (RecordingEntity) -> Unit,
    onDeleteRecording: (String) -> Unit,
    onBatchDeleteRecordings: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = selectedIds.isNotEmpty()

    val filteredRecordings = remember(recordings, searchQuery) {
        if (searchQuery.isBlank()) recordings
        else recordings.filter {
            it.callerDisplay.contains(searchQuery, ignoreCase = true) ||
            it.encryptedCallerRef.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceLight)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isSelectionMode) "${selectedIds.size} Selected" else "Recordings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )

                    if (isSelectionMode) {
                        IconButton(onClick = {
                            onBatchDeleteRecordings(selectedIds)
                            selectedIds = emptySet()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete selected",
                                tint = StatusError
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by caller reference...", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextTertiary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceLight,
                        unfocusedContainerColor = SurfaceLight,
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = OutlineLight
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        containerColor = BackgroundLight,
        modifier = modifier
    ) { paddingValues ->
        if (filteredRecordings.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Encrypted Recordings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Authorized calls from unknown numbers will appear here after local AES-256 encryption.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = paddingValues.calculateTopPadding() + 12.dp,
                    bottom = 24.dp,
                    start = 16.dp,
                    end = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredRecordings, key = { it.id }) { recording ->
                    val isSelected = selectedIds.contains(recording.id)
                    RecordingCard(
                        recording = recording,
                        isSelected = isSelected,
                        isSelectionMode = isSelectionMode,
                        onToggleSelect = {
                            selectedIds = if (isSelected) selectedIds - recording.id else selectedIds + recording.id
                        },
                        onPlay = { onPlayRecording(recording) },
                        onDelete = { onDeleteRecording(recording.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun RecordingCard(
    recording: RecordingEntity,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = remember(recording.recordingDate) {
        val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
        sdf.format(Date(recording.recordingDate))
    }

    val (statusLabel, statusColor, statusBg) = when (recording.uploadStatus) {
        "COMPLETED" -> Triple("Uploaded", StatusSuccess, StatusSuccessContainer)
        "UPLOADING" -> Triple("Uploading", PrimaryBlue, PrimaryBlueContainer)
        "PENDING" -> Triple("Pending", StatusWarning, StatusWarningContainer)
        else -> Triple("Failed", StatusError, StatusErrorContainer)
    }

    val minutes = recording.durationSeconds / 60
    val seconds = recording.durationSeconds % 60
    val durationFormatted = String.format("%02d:%02d", minutes, seconds)
    val sizeKb = recording.fileSizeBytes / 1024

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = if (isSelected) PrimaryBlueContainer else SurfaceLight),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isSelected) PrimaryBlue else OutlineLight, RoundedCornerShape(14.dp))
            .clickable {
                if (isSelectionMode) onToggleSelect() else onPlay()
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() }
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                IconButton(
                    onClick = onPlay,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PrimaryBlueContainer)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = PrimaryBlue
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recording.callerDisplay,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$dateStr • $durationFormatted • ${sizeKb}KB",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            BadgePill(
                text = statusLabel,
                color = statusColor,
                backgroundColor = statusBg
            )

            if (!isSelectionMode) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete",
                        tint = TextTertiary
                    )
                }
            }
        }
    }
}
