package com.example.dumbphone.service

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.dumbphone.DumbPhoneApp
import com.example.dumbphone.MainActivity
import com.example.dumbphone.data.preferences.ScheduleMath
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Evaluates and activates Daily Scheduled Dumb Phone Mode windows via WorkManager.
 */
class ScheduleStartWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        evaluateAndEnforceSchedule(applicationContext)
        scheduleNextStart(applicationContext)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dumb_phone_daily_schedule"

        suspend fun evaluateAndEnforceSchedule(context: Context): Boolean {
            val app = context.applicationContext as? DumbPhoneApp ?: return false
            val state = app.lockRepository.getCurrentState()
            if (state.isLocked || !state.onboardingCompleted || !state.scheduleEnabled) return false
            if (!app.permissionChecker.checkStatus().isReadyForLock(state.launcherMode)) return false

            val active = ScheduleMath.computeActiveWindow(
                now = ZonedDateTime.now(),
                enabled = state.scheduleEnabled,
                startMinutes = state.scheduleStartMinutes,
                endMinutes = state.scheduleEndMinutes,
                daysMask = state.scheduleDaysMask,
            ) ?: return false

            if (active.remainingMs < 10_000L) return false
            if (active.windowKey == state.suppressedScheduleWindowKey) return false

            app.lockRepository.startScheduledLockSession(
                durationMs = active.remainingMs,
                windowKey = active.windowKey,
            )
            LockGuardService.start(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            }
            try {
                context.startActivity(launchIntent)
            } catch (_: Exception) {
            }
            return true
        }

        suspend fun scheduleNextStart(context: Context) {
            val app = context.applicationContext as? DumbPhoneApp ?: return
            val state = app.lockRepository.getCurrentState()
            val wm = WorkManager.getInstance(context)
            if (!state.onboardingCompleted) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val delayMs = ScheduleMath.computeNextStartDelayMs(
                now = ZonedDateTime.now(),
                enabled = state.scheduleEnabled,
                startMinutes = state.scheduleStartMinutes,
                endMinutes = state.scheduleEndMinutes,
                daysMask = state.scheduleDaysMask,
            )
            if (delayMs == null) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            } else {
                val request = OneTimeWorkRequestBuilder<ScheduleStartWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }
    }
}
