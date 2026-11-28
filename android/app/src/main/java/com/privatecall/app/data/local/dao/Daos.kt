package com.privatecall.app.data.local.dao

import com.privatecall.app.data.local.entity.CallScreeningLogEntity
import com.privatecall.app.data.local.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow

interface RecordingDao {
    fun getAllRecordingsFlow(): Flow<List<RecordingEntity>>
    suspend fun getRecordingById(id: String): RecordingEntity?
    suspend fun getPendingUploads(): List<RecordingEntity>
    suspend fun insertRecording(recording: RecordingEntity)
    suspend fun updateRecording(recording: RecordingEntity)
    suspend fun updateUploadStatus(id: String, status: String)
    suspend fun deleteRecording(recording: RecordingEntity)
    suspend fun deleteRecordingById(id: String)
    suspend fun deleteAllRecordings()
}

interface CallScreeningLogDao {
    fun getRecentLogsFlow(): Flow<List<CallScreeningLogEntity>>
    suspend fun insertLog(log: CallScreeningLogEntity)
    suspend fun clearLogs()
}
