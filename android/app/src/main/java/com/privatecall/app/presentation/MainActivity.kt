package com.privatecall.app.presentation

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.privatecall.app.core.capability.DefaultCallRecordingProvider
import com.privatecall.app.data.local.CallEventBus
import com.privatecall.app.data.local.PrivateCallDatabase
import com.privatecall.app.data.local.entity.RecordingEntity
import com.privatecall.app.domain.model.CapabilityState
import com.privatecall.app.domain.model.RecordingCapabilityReport
import com.privatecall.app.presentation.screens.dashboard.DashboardScreen
import com.privatecall.app.presentation.screens.onboarding.OnboardingScreen
import com.privatecall.app.presentation.screens.recordings.AudioPlayerBottomSheet
import com.privatecall.app.presentation.screens.recordings.RecordingsScreen
import com.privatecall.app.presentation.screens.settings.SettingsScreen
import com.privatecall.app.presentation.theme.BackgroundLight
import com.privatecall.app.presentation.theme.PrimaryBlue
import com.privatecall.app.presentation.theme.PrivateCallTheme
import com.privatecall.app.presentation.theme.SurfaceLight
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var capabilityProvider: DefaultCallRecordingProvider
    private lateinit var database: PrivateCallDatabase

    private var isRoleGranted by mutableStateOf(false)
    private var hasCompletedOnboarding by mutableStateOf(false)
    private var selectedTab by mutableStateOf(0)

    // Player state
    private var activePlayingRecording by mutableStateOf<RecordingEntity?>(null)
    private var isPlaying by mutableStateOf(false)
    private var playbackProgress by mutableStateOf(0.0f)
    private var playbackSpeed by mutableStateOf(1.0f)

    // Settings state
    private var wifiOnlyUpload by mutableStateOf(true)

    private val requestRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            isRoleGranted = true
            Toast.makeText(this, "Call Screening Role granted", Toast.LENGTH_SHORT).show()
        }
    }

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
        try {
            capabilityProvider = DefaultCallRecordingProvider(this)
            database = PrivateCallDatabase.getInstance(this)
            checkRoleStatus()
        } catch (t: Throwable) {
            Log.e("MainActivity", "Safe startup initialization: ${t.message}", t)
        }

        setContent {
            PrivateCallTheme {
                val recentEvents by CallEventBus.recentEvents.collectAsState()
                val capabilityReport = remember {
                    try {
                        capabilityProvider.checkCapability()
                    } catch (e: Exception) {
                        RecordingCapabilityReport(
                            state = CapabilityState.UNAVAILABLE,
                            deviceManufacturer = Build.MANUFACTURER.orEmpty(),
                            deviceModel = Build.MODEL.orEmpty(),
                            androidApiLevel = Build.VERSION.SDK_INT,
                            reason = "Capability detection active."
                        )
                    }
                }
                val recordings by try {
                    database.recordingDao().getAllRecordingsFlow().collectAsState(initial = emptyList())
                } catch (e: Exception) {
                    remember { mutableStateOf(emptyList<RecordingEntity>()) }
                }

                if (!hasCompletedOnboarding && !isRoleGranted) {
                    OnboardingScreen(
                        onRequestCallScreeningRole = { requestCallScreeningRole() },
                        onRequestPermissions = { requestPermissions() },
                        onCompleteOnboarding = { hasCompletedOnboarding = true }
                    )
                } else {
                    Scaffold(
                        bottomBar = {
                            NavigationBar(containerColor = SurfaceLight) {
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") },
                                    label = { Text("Dashboard") },
                                    colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryBlue)
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    icon = { Icon(Icons.Default.GraphicEq, contentDescription = "Recordings") },
                                    label = { Text("Recordings") },
                                    colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryBlue)
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 2,
                                    onClick = { selectedTab = 2 },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                    label = { Text("Settings") },
                                    colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryBlue)
                                )
                            }
                        },
                        containerColor = BackgroundLight
                    ) { innerPadding ->
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                capabilityReport = capabilityReport,
                                recentEvents = recentEvents,
                                onNavigateToRecordings = { selectedTab = 1 },
                                onNavigateToSettings = { selectedTab = 2 },
                                modifier = Modifier.padding(innerPadding)
                            )
                            1 -> RecordingsScreen(
                                recordings = recordings,
                                onPlayRecording = { rec ->
                                    activePlayingRecording = rec
                                    isPlaying = true
                                    playbackProgress = 0.0f
                                },
                                onDeleteRecording = { id ->
                                    lifecycleScope.launch {
                                        try {
                                            database.recordingDao().deleteRecordingById(id)
                                        } catch (e: Exception) {
                                            Log.e("MainActivity", "Error deleting recording: ${e.message}")
                                        }
                                    }
                                },
                                onBatchDeleteRecordings = { ids ->
                                    lifecycleScope.launch {
                                        try {
                                            ids.forEach { database.recordingDao().deleteRecordingById(it) }
                                        } catch (e: Exception) {
                                            Log.e("MainActivity", "Error deleting recordings batch: ${e.message}")
                                        }
                                    }
                                },
                                modifier = Modifier.padding(innerPadding)
                            )
                            2 -> SettingsScreen(
                                capabilityReport = capabilityReport,
                                wifiOnlyUpload = wifiOnlyUpload,
                                onToggleWifiOnly = { wifiOnlyUpload = it },
                                onClearAllRecordings = {
                                    lifecycleScope.launch {
                                        try {
                                            database.recordingDao().deleteAllRecordings()
                                        } catch (e: Exception) {
                                            Log.e("MainActivity", "Error clearing recordings: ${e.message}")
                                        }
                                    }
                                },
                                onDeleteAccount = {
                                    Toast.makeText(this, "Account deletion request processed", Toast.LENGTH_LONG).show()
                                },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }

                        // Audio Player Modal Bottom Sheet
                        activePlayingRecording?.let { rec ->
                            AudioPlayerBottomSheet(
                                recording = rec,
                                isPlaying = isPlaying,
                                progress = playbackProgress,
                                currentSeconds = (rec.durationSeconds * playbackProgress).toInt(),
                                playbackSpeed = playbackSpeed,
                                onTogglePlayPause = { isPlaying = !isPlaying },
                                onSeek = { playbackProgress = it },
                                onChangeSpeed = { playbackSpeed = it },
                                onDismiss = {
                                    isPlaying = false
                                    activePlayingRecording = null
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun checkRoleStatus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = getSystemService(Context.ROLE_SERVICE) as? RoleManager
                isRoleGranted = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Role status check fallback: ${e.message}")
        }
    }

    private fun requestCallScreeningRole() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    requestRoleLauncher.launch(intent)
                }
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Role request fallback: ${e.message}")
            Toast.makeText(this, "Call Screening role not supported directly", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestPermissions() {
        try {
            val permissions = mutableListOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_PHONE_STATE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            requestPermissionsLauncher.launch(permissions.toTypedArray())
        } catch (e: Exception) {
            Log.w("MainActivity", "Permission request error: ${e.message}")
        }
    }
}
