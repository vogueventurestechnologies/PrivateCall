package com.privatecall.app.domain.model

/**
 * States representing call recording technical availability and compliance conditions.
 */
enum class CapabilityState {
    /**
     * Technical recording integration is verified and supported on this device/kernel
     * with valid participant disclosure.
     */
    AVAILABLE,

    /**
     * Cellular call audio recording is restricted by Android OS or OEM manufacturer policy.
     * App displays informative notice: "Call recording is not supported on this device.
     * Unknown-number detection is still available."
     */
    UNAVAILABLE,

    /**
     * Recording mechanism exists but requires explicit user or bilateral disclosure consent.
     */
    CONSENT_REQUIRED,

    /**
     * One or more required Android permissions (e.g., RECORD_AUDIO, READ_CONTACTS) are missing.
     */
    PERMISSION_REQUIRED,

    /**
     * Audio subsystem encountered an error during capability probing or initialization.
     */
    ERROR
}

/**
 * Detailed capability report for the current device and OS environment.
 */
data class RecordingCapabilityReport(
    val state: CapabilityState,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidApiLevel: Int,
    val reason: String,
    val isCallScreeningSupported: Boolean = true,
    val isContactMatchingSupported: Boolean = true
)
