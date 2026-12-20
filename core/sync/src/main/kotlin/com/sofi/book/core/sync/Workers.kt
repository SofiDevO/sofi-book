package com.sofi.book.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.domain.RefreshLibraryUseCase
import com.sofi.book.core.domain.SyncProgressUseCase
import com.sofi.book.core.domain.SyncSessionsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ProgressSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val syncProgress: SyncProgressUseCase,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (syncProgress()) {
        is AppResult.Success -> Result.success()
        is AppResult.Failure -> Result.retry()
    }
}

@HiltWorker
class SessionSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val syncSessions: SyncSessionsUseCase,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (syncSessions()) {
        is AppResult.Success -> Result.success()
        is AppResult.Failure -> Result.retry()
    }
}

@HiltWorker
class LibrarySyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val refreshLibrary: RefreshLibraryUseCase,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (refreshLibrary()) {
        is AppResult.Success -> Result.success()
        is AppResult.Failure -> Result.retry()
    }
}
