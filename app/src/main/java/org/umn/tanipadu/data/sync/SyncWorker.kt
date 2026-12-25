package org.umn.tanipadu.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import org.umn.tanipadu.data.AppGraph

class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val account = inputData.getString("account")
        val synced = AppGraph.repository.syncNow(account)
        if (account == null) AppGraph.repository.refreshHarga()
        if (synced) Result.success() else Result.retry()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.retry()
    }

    companion object {
        private val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        private fun name(account: String) = "tanipadu-uas-sync-$account"

        fun observe(context: Context, account: String) =
            WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(name(account))

        fun enqueue(context: Context, account: String) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                name(account),
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>()
                    .setInputData(workDataOf("account" to account))
                    .setConstraints(connected)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build(),
            )
        }

        internal fun stopLegacy(context: Context) {
            val work = WorkManager.getInstance(context)
            work.cancelUniqueWork("tanipadu-kirim-penawaran")
            work.cancelUniqueWork("tanipadu-segarkan-data")
        }

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "tanipadu-uas-periodik",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(connected)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build(),
            )
        }
    }
}
