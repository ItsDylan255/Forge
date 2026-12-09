package com.example.fitnesstracker.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.fitnesstracker.domain.backup.BackupRules
import java.util.concurrent.TimeUnit

/** Läuft etwa alle 12 Stunden und sichert, wenn laut gewähltem Abstand ein Backup fällig ist. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = BackupPreferences(applicationContext)
        val folder = prefs.getFolder()
        if (!prefs.isEnabled() || folder == null) return Result.success()
        if (!BackupRules.isDue(prefs.getLastBackupAt(), prefs.getIntervalDays(), System.currentTimeMillis())) {
            return Result.success()
        }

        return when (val result = BackupManager.backupToFolder(applicationContext, folder, prefs.getKeepCount())) {
            is BackupManager.Result.Success -> {
                prefs.recordSuccess(System.currentTimeMillis())
                Result.success()
            }
            is BackupManager.Result.Failure -> {
                prefs.recordError(result.message)
                if (runAttemptCount < 3) Result.retry() else Result.success()
            }
        }
    }
}

object BackupScheduler {

    private const val WORK_NAME = "auto_backup"

    /** Plant den regelmäßigen Lauf oder entfernt ihn. Mehrfaches Aufrufen ist harmlos. */
    fun schedule(context: Context) {
        val app = context.applicationContext
        val prefs = BackupPreferences(app)
        val workManager = WorkManager.getInstance(app)

        if (!prefs.isEnabled() || prefs.getFolder() == null) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val request = PeriodicWorkRequestBuilder<BackupWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
