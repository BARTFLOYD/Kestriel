package com.kestriel.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kestriel.KestrielApp

/**
 * Re-pumps active download queue after process death / reboot-capable scheduling.
 */
class DownloadResumeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? KestrielApp ?: return Result.success()
        return try {
            app.container.coordinator.pumpFromWorker()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE = "kestriel-download-resume"

        fun schedule(context: Context) {
            val req = OneTimeWorkRequestBuilder<DownloadResumeWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE,
                ExistingWorkPolicy.KEEP,
                req,
            )
        }
    }
}
