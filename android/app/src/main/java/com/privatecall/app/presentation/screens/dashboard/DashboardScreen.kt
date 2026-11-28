package com.privatecall.app.presentation.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatecall.app.domain.model.CallClassification
import com.privatecall.app.domain.model.CallEvent
import com.privatecall.app.domain.model.CapabilityState
import com.privatecall.app.domain.model.RecordingCapabilityReport
import com.privatecall.app.presentation.theme.*

@Composable
fun DashboardScreen(
    capabilityReport: RecordingCapabilityReport,
    recentEvents: List<CallEvent>,
    onNavigateToRecordings: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                        text = "PrivateCall",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                    BadgePill(
                        text = "Zero-Knowledge",
                        color = PrimaryBlue,
                        backgroundColor = PrimaryBlueContainer
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Privacy-First Call Screening & Protection",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        },
        containerColor = BackgroundLight,
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = paddingValues.calculateTopPadding() + 12.dp,
                bottom = 24.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Device Recording Capability Diagnostic Card
            item {
                CapabilityBannerCard(capabilityReport = capabilityReport)
            }

            // 2. Metrics Overview Row
            item {
                val unknownCount = recentEvents.count { it.classification == CallClassification.UNKNOWN_NUMBER }
                val savedCount = recentEvents.count { it.classification == CallClassification.SAVED_CONTACT }
                val withheldCount = recentEvents.count { it.classification == CallClassification.PRIVATE_OR_UNKNOWN_ID }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricCard(
                        title = "Unknown",
                        value = unknownCount.toString(),
                        subtitle = "Screened",
                        color = PrimaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Saved",
                        value = savedCount.toString(),
                        subtitle = "Bypassed",
                        color = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Withheld",
                        value = withheldCount.toString(),
                        subtitle = "Filtered",
                        color = StatusWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Screened Activity Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Recent Incoming Activity",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${recentEvents.size} events",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary
                    )
                }
            }

            // 4. Activity Event List
            if (recentEvents.isEmpty()) {
                item {
                    EmptyActivityCard()
                }
            } else {
                items(recentEvents, key = { it.id }) { event ->
                    CallEventCard(event = event)
                }
            }
        }
    }
}

@Composable
fun CapabilityBannerCard(capabilityReport: RecordingCapabilityReport) {
    val isSupported = capabilityReport.state == CapabilityState.AVAILABLE
    val cardBg = if (isSupported) StatusSuccessContainer else StatusWarningContainer
    val borderColor = if (isSupported) StatusSuccess.copy(alpha = 0.3f) else StatusWarning.copy(alpha = 0.3f)
    val iconColor = if (isSupported) StatusSuccess else StatusWarning
    val icon = if (isSupported) Icons.Default.CheckCircle else Icons.Default.Warning

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isSupported) "Recording Supported" else "Hardware & OS Notice",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = capabilityReport.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = borderColor.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Device: ${capabilityReport.deviceManufacturer} ${capabilityReport.deviceModel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                    fontSize = 12.sp
                )
                Text(
                    text = "Android API ${capabilityReport.androidApiLevel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
        modifier = modifier.border(1.dp, OutlineLight, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextTertiary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun CallEventCard(event: CallEvent) {
    val (statusLabel, statusColor, statusBg) = when (event.classification) {
        CallClassification.SAVED_CONTACT -> Triple("Saved Contact", StatusSuccess, StatusSuccessContainer)
        CallClassification.UNKNOWN_NUMBER -> Triple("Unknown Caller", PrimaryBlue, PrimaryBlueContainer)
        CallClassification.PRIVATE_OR_UNKNOWN_ID -> Triple("Withheld ID", StatusWarning, StatusWarningContainer)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, OutlineLight, RoundedCornerShape(14.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(statusBg)
            ) {
                Icon(
                    imageVector = Icons.Default.PhoneCallback,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                val displayPrimary = event.callerInfo.contactName
                    ?: event.callerInfo.normalizedE164
                    ?: event.callerInfo.rawNumber
                    ?: "Private / Unknown Caller"

                Text(
                    text = displayPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = event.notes,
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
        }
    }
}

@Composable
fun EmptyActivityCard() {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, OutlineLight, RoundedCornerShape(14.dp))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = PrimaryBlue,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Call Screening Active",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Incoming calls will be evaluated locally using ContactsProvider. No contact data ever leaves your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
fun BadgePill(text: String, color: Color, backgroundColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            fontSize = 11.sp
        )
    }
}
