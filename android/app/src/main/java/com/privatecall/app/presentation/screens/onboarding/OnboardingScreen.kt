package com.privatecall.app.presentation.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatecall.app.presentation.theme.*

@Composable
fun OnboardingScreen(
    onRequestCallScreeningRole: () -> Unit,
    onRequestPermissions: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentStep by remember { mutableStateOf(0) }

    Scaffold(
        containerColor = BackgroundLight,
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(4) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(
                                color = if (index <= currentStep) PrimaryBlue else OutlineLight,
                                shape = RoundedCornerShape(2.dp)
                            )
                    )
                }
            }

            // Step Content
            when (currentStep) {
                0 -> OnboardingStep(
                    icon = Icons.Default.Security,
                    title = "Welcome to PrivateCall",
                    description = "A privacy-first incoming call manager. PrivateCall screens incoming calls and identifies whether numbers exist in your contacts without ever uploading your address book.",
                    highlight = "100% On-Device Contact Matching"
                )
                1 -> OnboardingStep(
                    icon = Icons.Default.PhoneInTalk,
                    title = "How Unknown Call Detection Works",
                    description = "PrivateCall utilizes Android's official CallScreeningService API. When an incoming call arrives, our local engine matches the caller against your local contacts in real time.",
                    highlight = "Zero Contact Data Shared"
                )
                2 -> OnboardingStep(
                    icon = Icons.Default.VerifiedUser,
                    title = "Capability-Based Architecture",
                    description = "We uphold strict Google Play Policies and platform limits. Android OS restricts third-party cellular call recording. If recording is unsupported, you will see a transparent notification while screening continues.",
                    highlight = "No Accessibility Workarounds"
                )
                3 -> OnboardingStep(
                    icon = Icons.Default.Lock,
                    title = "Zero-Knowledge Encryption",
                    description = "Any authorized audio recordings are encrypted locally using AES-256-GCM via the Android KeyStore before leaving your phone. The backend never has access to plaintext audio.",
                    highlight = "Hardware-Backed Security"
                )
            }

            // Bottom Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentStep < 3) {
                    Button(
                        onClick = { currentStep++ },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Continue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SurfaceLight
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            onRequestCallScreeningRole()
                            onRequestPermissions()
                            onCompleteOnboarding()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Enable Call Screening & Start",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SurfaceLight
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingStep(
    icon: ImageVector,
    title: String,
    description: String,
    highlight: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(80.dp)
                .background(PrimaryBlueContainer, RoundedCornerShape(20.dp))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PrimaryBlue,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            lineHeight = 22.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceVariantLight)
        ) {
            Text(
                text = "✓ $highlight",
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryBlueDark,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
