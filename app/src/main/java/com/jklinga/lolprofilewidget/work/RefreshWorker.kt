package com.jklinga.lolprofilewidget.work

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jklinga.lolprofilewidget.data.StatsRepository
import com.jklinga.lolprofilewidget.widget.LeagueWidget
import java.util.concurrent.TimeUnit

/** Background job: fetch stats -> save to DataStore -> redraw all widgets. */
class RefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        StatsRepository(applicationContext).refreshAll()
        LeagueWidget().updateAll(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Log.e(TAG, "Refresh failed", e)
        Result.retry()
    }

    companion object {
        private const val TAG = "RefreshWorker"
        private const val PERIODIC_WORK = "league_refresh"
        private const val ONE_TIME_WORK = "league_refresh_now"

        private val networkConstraint = Constraints(requiredNetworkType = NetworkType.CONNECTED)

        /** Every 30 min (Android's minimum is 15). KEEP = don't restart if already scheduled. */
        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES)
                .setConstraints(networkConstraint)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
        }

        /** One refresh as soon as there is network. */
        fun refreshNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<RefreshWorker>()
                .setConstraints(networkConstraint)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK, ExistingWorkPolicy.REPLACE, request,
            )
        }
    }
}
