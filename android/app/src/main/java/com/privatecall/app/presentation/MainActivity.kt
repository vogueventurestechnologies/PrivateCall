package com.privatecall.app.presentation

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.privatecall.app.core.capability.DefaultCallRecordingProvider
import com.privatecall.app.data.local.CallEventBus
import com.privatecall.app.domain.model.CallEvent
import com.privatecall.app.domain.model.RecordingCapabilityReport
import com.privatecall.app.presentation.screens.dashboard.DashboardScreen
import com.privatecall.app.presentation.screens.onboarding.OnboardingScreen
import com.privatecall.app.presentation.theme.BackgroundLight
import com.privatecall.app.presentation.theme.PrivateCallTheme

class MainActivity : ComponentActivity() {

    private lateinit var capabilityProvider: DefaultCallRecordingProvider
    private var isRoleGranted by mutableStateOf(false)
    private var hasCompletedOnboarding by mutableStateOf(false)

    // RoleManager contract for Android Call Screening Role
    private val requestRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            isRoleGranted = true
            Toast.makeText(this, "Call Screening Role successfully granted", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Call Screening Role was declined", Toast.LENGTH_SHORT).show()
        }
    }

    // Permissions launcher
    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val contactsGranted = permissions[Manifest.permission.READ_CONTACTS] ?: false
        if (!contactsGranted) {
            Toast.makeText(this, "Contacts permission is needed for local matching", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capabilityProvider = DefaultCallRecordingProvider(this)

        checkRoleStatus()

        setContent {
            PrivateCallTheme {
                Surface(
                    color = BackgroundLight,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val recentEvents by CallEventBus.recentEvents.collectAsState()
                    val capabilityReport = remember { capabilityProvider.checkCapability() }

                    if (!hasCompletedOnboarding && !isRoleGranted) {
                        OnboardingScreen(
                            onRequestCallScreeningRole = { requestCallScreeningRole() },
                            onRequestPermissions = { requestPermissions() },
                            onCompleteOnboarding = { hasCompletedOnboarding = true }
                        )
                    } else {
                        DashboardScreen(
                            capabilityReport = capabilityReport,
                            recentEvents = recentEvents,
                            onNavigateToRecordings = { /* Navigation to recordings */ },
                            onNavigateToSettings = { /* Navigation to settings */ }
                        )
                    }
                }
            }
        }
    }

    private fun checkRoleStatus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as? RoleManager
            isRoleGranted = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        }
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                requestRoleLauncher.launch(intent)
            }
        }
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissionsLauncher.launch(permissions.toTypedArray())
    }
}
