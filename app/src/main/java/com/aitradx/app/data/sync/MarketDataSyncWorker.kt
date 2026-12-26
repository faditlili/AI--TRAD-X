package com.aitradx.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.MarketWatchlistRepository
import com.aitradx.app.data.MarketWatchlistSnapshot
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.app.network.BinanceHttpException
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CancellationException

/**
 * Persistent, best-effort market-data catch-up. WorkManager stores the schedule
 * and can reschedule it after reboot; Android still controls the actual run time.
 */
class MarketDataSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AiTradXApplication ?: return Result.failure()
        return try {
            val database = app.database().get(30, TimeUnit.SECONDS)
            val watchlist = MarketWatchlistRepository(app, providedDatabase = database).refresh()
            val readySymbols = watchlist.instruments.count {
                it.analysis?.status == AnalysisDataStatus.READY
            }
            if (readySymbols >= MarketWatchlistSnapshot.MINIMUM_BREADTH_COVERAGE) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (error.isTransientSyncFailure()) Result.retry() else Result.failure()
        }
    }

    private fun Throwable.isTransientSyncFailure(): Boolean =
        generateSequence(this) { it.cause }.any { cause ->
            cause is IOException ||
                cause is TimeoutException ||
                (cause is BinanceHttpException &&
                    (cause.statusCode == 408 || cause.statusCode == 418 ||
                        cause.statusCode == 429 || cause.statusCode in 500..599))
        }
}

object MarketDataSyncScheduler {
    private const val UNIQUE_WORK_NAME = "ai-trad-x-market-data-catch-up"

    fun enqueue(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<MarketDataSyncWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
