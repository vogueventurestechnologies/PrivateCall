package com.privatecall.app.core.screening

import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import com.privatecall.app.core.capability.DefaultCallRecordingProvider
import com.privatecall.app.core.contacts.ContactMatcher
import com.privatecall.app.data.local.CallEventBus
import com.privatecall.app.domain.model.CallClassification
import com.privatecall.app.domain.model.CallEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Android Telecom CallScreeningService implementation.
 *
 * Requirements:
 * - Detects incoming calls via platform telecom callbacks.
 * - Extracts caller details.
 * - Performs on-device local contact matching.
 * - Checks recording capability status without attempting unauthorized capture.
 * - Does NOT disconnect or disrupt standard calls.
 */
class PrivateCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var contactMatcher: ContactMatcher
    private lateinit var capabilityProvider: DefaultCallRecordingProvider

    override fun onCreate() {
        super.onCreate()
        contactMatcher = ContactMatcher(applicationContext)
        capabilityProvider = DefaultCallRecordingProvider(applicationContext)
        Log.i(TAG, "PrivateCallScreeningService initialized successfully.")
    }

    override fun onScreenCall(callDetails: Call.Details) {
        // Only screen incoming calls
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart
        Log.d(TAG, "Incoming call received for screening: rawNumber present = ${rawNumber != null}")

        // 1. Perform local contact matching
        val matchResult = contactMatcher.match(rawNumber)

        // 2. Query device recording capability
        val capabilityReport = capabilityProvider.checkCapability()

        // 3. Formulate CallEvent for UI dashboard and audit logging
        val callEvent = CallEvent(
            callerInfo = matchResult.callerInfo,
            classification = matchResult.classification,
            capabilityState = capabilityReport.state,
            notes = when (matchResult.classification) {
                CallClassification.SAVED_CONTACT -> "Saved contact. Recording bypassed per privacy rules."
                CallClassification.UNKNOWN_NUMBER -> "Unknown caller detected. ${capabilityReport.reason}"
                CallClassification.PRIVATE_OR_UNKNOWN_ID -> "Withheld caller ID. Followed default screening policy."
            }
        )

        // Asynchronously emit event to dashboard & local repository
        serviceScope.launch {
            CallEventBus.emitEvent(callEvent)
        }

        // Return standard response allowing call to proceed normally
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSilenceCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()

        respondToCall(callDetails, response)
    }

    companion object {
        private const val TAG = "PrivateCallScreening"
    }
}
