package com.example.dumbphone.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.dumbphone.DumbPhoneApp
import com.example.dumbphone.data.preferences.LockTimerMath
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Resets [dailyExitCount] at 00:00 local time and chains the following day's schedule.
 */
class MidnightResetWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DumbPhoneApp
        app?.lockRepository?.checkAndPerformMidnightReset()
        scheduleNextMidnight(applicationContext)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dumb_phone_midnight_reset"

        fun scheduleNextMidnight(context: Context) {
            val delayMs = LockTimerMath.computeNextMidnightDelayMs(ZonedDateTime.now())
            val request = OneTimeWorkRequestBuilder<MidnightResetWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
