package com.privatecall.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.privatecall.app.data.local.dao.CallScreeningLogDao
import com.privatecall.app.data.local.dao.RecordingDao
import com.privatecall.app.data.local.entity.CallScreeningLogEntity
import com.privatecall.app.data.local.entity.RecordingEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Robust native SQLite database implementation.
 * Built entirely on the core Android framework without requiring external annotation processors (KAPT/KSP)
 * or runtime reflection, guaranteeing zero missing-class startup crashes.
 */
class PrivateCallDatabase private constructor(context: Context) {

    private val dbHelper = DatabaseHelper(context)
    private val recordingDaoImpl = SQLiteRecordingDao(dbHelper)
    private val callScreeningLogDaoImpl = SQLiteCallScreeningLogDao(dbHelper)

    fun recordingDao(): RecordingDao = recordingDaoImpl
    fun callScreeningLogDao(): CallScreeningLogDao = callScreeningLogDaoImpl

    companion object {
        @Volatile
        private var INSTANCE: PrivateCallDatabase? = null

        fun getInstance(context: Context): PrivateCallDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PrivateCallDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private class DatabaseHelper(context: Context) : SQLiteOpenHelper(
        context,
        "privatecall_local.db",
        null,
        1
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS recordings (
                    id TEXT PRIMARY KEY,
                    encryptedCallerRef TEXT NOT NULL,
                    callerDisplay TEXT NOT NULL,
                    recordingDate INTEGER NOT NULL,
                    durationSeconds INTEGER NOT NULL,
                    encryptedFilePath TEXT NOT NULL,
                    fileSizeBytes INTEGER NOT NULL,
                    uploadStatus TEXT NOT NULL,
                    s3ObjectKey TEXT NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS call_screening_logs (
                    id TEXT PRIMARY KEY,
                    rawNumber TEXT,
                    normalizedE164 TEXT,
                    contactName TEXT,
                    classification TEXT NOT NULL,
                    capabilityState TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    notes TEXT NOT NULL
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            db.execSQL("DROP TABLE IF EXISTS recordings")
            db.execSQL("DROP TABLE IF EXISTS call_screening_logs")
            onCreate(db)
        }
    }

    private class SQLiteRecordingDao(private val dbHelper: DatabaseHelper) : RecordingDao {
        private val _recordingsFlow = MutableStateFlow<List<RecordingEntity>>(emptyList())

        init {
            refreshFlow()
        }

        private fun refreshFlow() {
            try {
                val list = readAllFromDb()
                _recordingsFlow.value = list
            } catch (e: Exception) {
                Log.e("SQLiteRecordingDao", "Error refreshing recordings: ${e.message}")
            }
        }

        private fun readAllFromDb(): List<RecordingEntity> {
            val list = mutableListOf<RecordingEntity>()
            val db = dbHelper.readableDatabase
            val cursor: Cursor = db.rawQuery(
                "SELECT id, encryptedCallerRef, callerDisplay, recordingDate, durationSeconds, encryptedFilePath, fileSizeBytes, uploadStatus, s3ObjectKey, createdAt FROM recordings ORDER BY recordingDate DESC",
                null
            )
            cursor.use {
                while (it.moveToNext()) {
                    list.add(
                        RecordingEntity(
                            id = it.getString(0),
                            encryptedCallerRef = it.getString(1),
                            callerDisplay = it.getString(2),
                            recordingDate = it.getLong(3),
                            durationSeconds = it.getInt(4),
                            encryptedFilePath = it.getString(5),
                            fileSizeBytes = it.getLong(6),
                            uploadStatus = it.getString(7),
                            s3ObjectKey = it.getString(8),
                            createdAt = it.getLong(9)
                        )
                    )
                }
            }
            return list
        }

        override fun getAllRecordingsFlow(): Flow<List<RecordingEntity>> = _recordingsFlow.asStateFlow()

        override suspend fun getRecordingById(id: String): RecordingEntity? = withContext(Dispatchers.IO) {
            try {
                val db = dbHelper.readableDatabase
                val cursor = db.rawQuery(
                    "SELECT id, encryptedCallerRef, callerDisplay, recordingDate, durationSeconds, encryptedFilePath, fileSizeBytes, uploadStatus, s3ObjectKey, createdAt FROM recordings WHERE id = ? LIMIT 1",
                    arrayOf(id)
                )
                cursor.use {
                    if (it.moveToFirst()) {
                        return@withContext RecordingEntity(
                            id = it.getString(0),
                            encryptedCallerRef = it.getString(1),
                            callerDisplay = it.getString(2),
                            recordingDate = it.getLong(3),
                            durationSeconds = it.getInt(4),
                            encryptedFilePath = it.getString(5),
                            fileSizeBytes = it.getLong(6),
                            uploadStatus = it.getString(7),
                            s3ObjectKey = it.getString(8),
                            createdAt = it.getLong(9)
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("SQLiteRecordingDao", "Error fetching recording by ID: ${e.message}")
            }
            null
        }

        override suspend fun getPendingUploads(): List<RecordingEntity> = withContext(Dispatchers.IO) {
            val list = mutableListOf<RecordingEntity>()
            try {
                val db = dbHelper.readableDatabase
                val cursor = db.rawQuery(
                    "SELECT id, encryptedCallerRef, callerDisplay, recordingDate, durationSeconds, encryptedFilePath, fileSizeBytes, uploadStatus, s3ObjectKey, createdAt FROM recordings WHERE uploadStatus = 'PENDING' OR uploadStatus = 'FAILED'",
                    null
                )
                cursor.use {
                    while (it.moveToNext()) {
                        list.add(
                            RecordingEntity(
                                id = it.getString(0),
                                encryptedCallerRef = it.getString(1),
                                callerDisplay = it.getString(2),
                                recordingDate = it.getLong(3),
                                durationSeconds = it.getInt(4),
                                encryptedFilePath = it.getString(5),
                                fileSizeBytes = it.getLong(6),
                                uploadStatus = it.getString(7),
                                s3ObjectKey = it.getString(8),
                                createdAt = it.getLong(9)
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("SQLiteRecordingDao", "Error fetching pending uploads: ${e.message}")
            }
            list
        }

        override suspend fun insertRecording(recording: RecordingEntity) {
            withContext(Dispatchers.IO) {
                try {
                    val db = dbHelper.writableDatabase
                    val values = ContentValues().apply {
                        put("id", recording.id)
                        put("encryptedCallerRef", recording.encryptedCallerRef)
                        put("callerDisplay", recording.callerDisplay)
                        put("recordingDate", recording.recordingDate)
                        put("durationSeconds", recording.durationSeconds)
                        put("encryptedFilePath", recording.encryptedFilePath)
                        put("fileSizeBytes", recording.fileSizeBytes)
                        put("uploadStatus", recording.uploadStatus)
                        put("s3ObjectKey", recording.s3ObjectKey)
                        put("createdAt", recording.createdAt)
                    }
                    db.insertWithOnConflict(
                        "recordings",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                    refreshFlow()
                } catch (e: Exception) {
                    Log.e("SQLiteRecordingDao", "Error inserting recording: ${e.message}")
                }
            }
        }

        override suspend fun updateRecording(recording: RecordingEntity) {
            insertRecording(recording)
        }

        override suspend fun updateUploadStatus(id: String, status: String) {
            withContext(Dispatchers.IO) {
                try {
                    val db = dbHelper.writableDatabase
                    val values = ContentValues().apply {
                        put("uploadStatus", status)
                    }
                    db.update("recordings", values, "id = ?", arrayOf(id))
                    refreshFlow()
                } catch (e: Exception) {
                    Log.e("SQLiteRecordingDao", "Error updating upload status: ${e.message}")
                }
            }
        }

        override suspend fun deleteRecording(recording: RecordingEntity) {
            deleteRecordingById(recording.id)
        }

        override suspend fun deleteRecordingById(id: String) {
            withContext(Dispatchers.IO) {
                try {
                    val db = dbHelper.writableDatabase
                    db.delete("recordings", "id = ?", arrayOf(id))
                    refreshFlow()
                } catch (e: Exception) {
                    Log.e("SQLiteRecordingDao", "Error deleting recording: ${e.message}")
                }
            }
        }

        override suspend fun deleteAllRecordings() {
            withContext(Dispatchers.IO) {
                try {
                    val db = dbHelper.writableDatabase
                    db.delete("recordings", null, null)
                    refreshFlow()
                } catch (e: Exception) {
                    Log.e("SQLiteRecordingDao", "Error deleting all recordings: ${e.message}")
                }
            }
        }
    }

    private class SQLiteCallScreeningLogDao(private val dbHelper: DatabaseHelper) : CallScreeningLogDao {
        private val _logsFlow = MutableStateFlow<List<CallScreeningLogEntity>>(emptyList())

        init {
            refreshFlow()
        }

        private fun refreshFlow() {
            try {
                val list = mutableListOf<CallScreeningLogEntity>()
                val db = dbHelper.readableDatabase
                val cursor = db.rawQuery(
                    "SELECT id, rawNumber, normalizedE164, contactName, classification, capabilityState, timestamp, notes FROM call_screening_logs ORDER BY timestamp DESC LIMIT 50",
                    null
                )
                cursor.use {
                    while (it.moveToNext()) {
                        list.add(
                            CallScreeningLogEntity(
                                id = it.getString(0),
                                rawNumber = it.getString(1),
                                normalizedE164 = it.getString(2),
                                contactName = it.getString(3),
                                classification = it.getString(4),
                                capabilityState = it.getString(5),
                                timestamp = it.getLong(6),
                                notes = it.getString(7)
                            )
                        )
                    }
                }
                _logsFlow.value = list
            } catch (e: Exception) {
                Log.e("SQLiteCallScreeningLogDao", "Error refreshing logs: ${e.message}")
            }
        }

        override fun getRecentLogsFlow(): Flow<List<CallScreeningLogEntity>> = _logsFlow.asStateFlow()

        override suspend fun insertLog(log: CallScreeningLogEntity) {
            withContext(Dispatchers.IO) {
                try {
                    val db = dbHelper.writableDatabase
                    val values = ContentValues().apply {
                        put("id", log.id)
                        put("rawNumber", log.rawNumber)
                        put("normalizedE164", log.normalizedE164)
                        put("contactName", log.contactName)
                        put("classification", log.classification)
                        put("capabilityState", log.capabilityState)
                        put("timestamp", log.timestamp)
                        put("notes", log.notes)
                    }
                    db.insertWithOnConflict(
                        "call_screening_logs",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                    refreshFlow()
                } catch (e: Exception) {
                    Log.e("SQLiteCallScreeningLogDao", "Error inserting log: ${e.message}")
                }
            }
        }

        override suspend fun clearLogs() {
            withContext(Dispatchers.IO) {
                try {
                    val db = dbHelper.writableDatabase
                    db.delete("call_screening_logs", null, null)
                    refreshFlow()
                } catch (e: Exception) {
                    Log.e("SQLiteCallScreeningLogDao", "Error clearing logs: ${e.message}")
                }
            }
        }
    }
}
