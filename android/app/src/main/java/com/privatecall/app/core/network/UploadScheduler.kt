package com.privatecall.app.core.network

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

/**
 * Utility for scheduling background ciphertext uploads via WorkManager.
 */
object UploadScheduler {

    fun scheduleUpload(
        context: Context,
        recordingId: String,
        uploadUrl: String? = null,
        wifiOnly: Boolean = false
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val inputData = Data.Builder()
            .putString(UploadRecordingWorker.KEY_RECORDING_ID, recordingId)
            .apply {
                if (uploadUrl != null) {
                    putString(UploadRecordingWorker.KEY_UPLOAD_URL, uploadUrl)
                }
            }
            .build()

        val uploadRequest = OneTimeWorkRequestBuilder<UploadRecordingWorker>()
            .setConstraints(constraints)
            .setInputData(inputData)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS
            )
            .addTag("upload_$recordingId")
            .build()

        // Use ExistingWorkPolicy.KEEP to prevent duplicate redundant uploads
        WorkManager.getInstance(context).enqueueUniqueWork(
            "work_upload_$recordingId",
            ExistingWorkPolicy.KEEP,
            uploadRequest
        )
    }

    fun cancelUpload(context: Context, recordingId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("work_upload_$recordingId")
    }
}
