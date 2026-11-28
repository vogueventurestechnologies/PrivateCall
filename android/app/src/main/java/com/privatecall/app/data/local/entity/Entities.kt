package com.privatecall.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recordings",
    indices = [
        Index(value = ["recordingDate"]),
        Index(value = ["uploadStatus"])
    ]
)
data class RecordingEntity(
    @PrimaryKey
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

@Entity(
    tableName = "call_screening_logs",
    indices = [Index(value = ["timestamp"])]
)
data class CallScreeningLogEntity(
    @PrimaryKey
    val id: String,
    val rawNumber: String?,
    val normalizedE164: String?,
    val contactName: String?,
    val classification: String,
    val capabilityState: String,
    val timestamp: Long,
    val notes: String
)
