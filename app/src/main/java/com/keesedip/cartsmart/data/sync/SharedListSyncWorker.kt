package com.keesedip.cartsmart.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.keesedip.cartsmart.CartSmartApp
import java.util.concurrent.TimeUnit

/**
 * Periodic background sync worker that keeps shared lists up-to-date and fires Android
 * notifications for external changes even while the app is closed.
 *
 * Scheduled only when at least one shared list exists, and cancelled automatically otherwise.
 */
class SharedListSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CartSmartApp ?: return Result.success()
        return runCatching {
            app.liveSyncManager.syncSharedListsInBackground()
            Result.success()
        }.getOrElse {
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "cartsmart_shared_list_sync"

        fun scheduleOrCancel(context: Context, shouldRun: Boolean) {
            val manager = WorkManager.getInstance(context.applicationContext)
            if (!shouldRun) {
                manager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<SharedListSyncWorker>(
                15L,
                TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .build()
            manager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
