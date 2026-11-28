package com.privatecall.app.data.local.dao

import androidx.room.*
import com.privatecall.app.data.local.entity.CallScreeningLogEntity
import com.privatecall.app.data.local.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY recordingDate DESC")
    fun getAllRecordingsFlow(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getRecordingById(id: String): RecordingEntity?

    @Query("SELECT * FROM recordings WHERE uploadStatus = 'PENDING' OR uploadStatus = 'FAILED'")
    suspend fun getPendingUploads(): List<RecordingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecording(recording: RecordingEntity)

    @Update
    suspend fun updateRecording(recording: RecordingEntity)

    @Query("UPDATE recordings SET uploadStatus = :status WHERE id = :id")
    suspend fun updateUploadStatus(id: String, status: String)

    @Delete
    suspend fun deleteRecording(recording: RecordingEntity)

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteRecordingById(id: String)

    @Query("DELETE FROM recordings")
    suspend fun deleteAllRecordings()
}

@Dao
interface CallScreeningLogDao {
    @Query("SELECT * FROM call_screening_logs ORDER BY timestamp DESC LIMIT 50")
    fun getRecentLogsFlow(): Flow<List<CallScreeningLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: CallScreeningLogEntity)

    @Query("DELETE FROM call_screening_logs")
    suspend fun clearLogs()
}
