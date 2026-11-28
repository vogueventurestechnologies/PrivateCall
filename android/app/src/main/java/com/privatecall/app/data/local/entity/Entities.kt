package com.privatecall.app.data.local.entity

data class RecordingEntity(
    val id: String,
    val encryptedCallerRef: String,
    val callerDisplay: String,
    val recordingDate: Long,
    val durationSeconds: Int,
    val encryptedFilePath: String,
    val fileSizeBytes: Long,
    val uploadStatus: String, // PENDING, UPLOADING, COMPLETED, FAILED
    val s3ObjectKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class CallScreeningLogEntity(
    val id: String,
    val rawNumber: String?,
    val normalizedE164: String?,
    val contactName: String?,
    val classification: String,
    val capabilityState: String,
    val timestamp: Long,
    val notes: String
)
