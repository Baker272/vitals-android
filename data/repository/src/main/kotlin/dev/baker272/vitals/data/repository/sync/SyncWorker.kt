package dev.baker272.vitals.data.repository.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.core.model.SyncFailure
import dev.baker272.vitals.data.repository.SyncScheduler
import kotlinx.coroutines.flow.first

/**
 * Runs one sync through [SyncRunner]. Created by WorkManager's default factory, so it reaches the graph through an entry
 * point instead of needing a custom WorkerFactory.
 *
 * Only one-shot work is queued while the app is open. There is no periodic job: reads outside the foreground need the gated
 * background-read permission. No constraints are set, so WorkManager never needs network state.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val runner = EntryPointAccessors.fromApplication(applicationContext, SyncEntryPoint::class.java).syncRunner()
        return when (val outcome = runner.run()) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.Failure -> if (outcome.reason == SyncFailure.UNKNOWN) Result.retry() else Result.failure()
        }
    }

    /** Hilt entry point for [SyncWorker]. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SyncEntryPoint {
        /** The process-wide runner. */
        fun syncRunner(): SyncRunner
    }
}

/** Queues [SyncWorker] as unique work, so repeated requests while one is queued collapse into one run. */
class WorkManagerSyncScheduler(private val context: Context) : SyncScheduler {
    override suspend fun schedule() {
        WorkManager.getInstance(
            context
        ).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SyncWorker>().build())
    }

    override suspend fun cancelAndAwait() {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(UNIQUE_NAME).await()
        workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_NAME).first { infos -> infos.all { it.state.isFinished } }
    }

    private companion object {
        const val UNIQUE_NAME = "vitals-sync"
    }
}
