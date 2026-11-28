package com.privatecall.app.domain.model

import java.time.Instant

/**
 * Real-time event emitted during incoming call screening.
 */
data class CallEvent(
    val id: String = java.util.UUID.randomUUID().toString(),
    val callerInfo: CallerInfo,
    val classification: CallClassification,
    val capabilityState: CapabilityState,
    val timestamp: Instant = Instant.now(),
    val notes: String = ""
)
