package com.sofi.book.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Política de sincronización en segundo plano:
 * - biblioteca cada 6 h,
 * - progreso cada 15 min,
 * - sesiones de lectura cada 30 min,
 * - y un empujón inmediato al cerrar el lector.
 */
@Singleton
class SyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodicWork() {
        val workManager = WorkManager.getInstance(context)

        workManager.enqueueUniquePeriodicWork(
            LIBRARY_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<LibrarySyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .build(),
        )

        workManager.enqueueUniquePeriodicWork(
            PROGRESS_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ProgressSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(networkConstraints)
                .build(),
        )

        workManager.enqueueUniquePeriodicWork(
            SESSION_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SessionSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(networkConstraints)
                .build(),
        )
    }

    fun syncNow() {
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            PROGRESS_NOW,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ProgressSyncWorker>()
                .setConstraints(networkConstraints)
                .build(),
        )
        workManager.enqueueUniqueWork(
            SESSION_NOW,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SessionSyncWorker>()
                .setConstraints(networkConstraints)
                .build(),
        )
    }

    private companion object {
        const val LIBRARY_WORK = "sofi-book-library-sync"
        const val PROGRESS_WORK = "sofi-book-progress-sync"
        const val SESSION_WORK = "sofi-book-session-sync"
        const val PROGRESS_NOW = "sofi-book-progress-now"
        const val SESSION_NOW = "sofi-book-session-now"
    }
}
