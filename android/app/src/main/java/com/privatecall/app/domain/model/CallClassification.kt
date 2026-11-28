package com.privatecall.app.domain.model

/**
 * Classification of an incoming call event based on local contact matching.
 */
enum class CallClassification {
    /** Number exists in user's device contacts. Recording is NOT initiated. */
    SAVED_CONTACT,

    /** Number does NOT exist in user's device contacts. Triggers capability checks. */
    UNKNOWN_NUMBER,

    /** Caller ID is private, withheld, or unavailable. Follows user privacy policy. */
    PRIVATE_OR_UNKNOWN_ID
}

/**
 * Detailed caller identification information extracted from Telecom Call.Details.
 */
data class CallerInfo(
    val rawNumber: String?,
    val normalizedE164: String?,
    val countryCode: String?,
    val isPrivateOrWithheld: Boolean,
    val contactName: String? = null
)
