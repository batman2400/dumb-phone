package com.example.dumbphone.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dumbphone.DumbPhoneApp
import com.example.dumbphone.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores active Dumb Phone lockdown after device reboot and keeps midnight reset scheduling intact.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? DumbPhoneApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.lockRepository.checkAndPerformMidnightReset()
                MidnightResetWorker.scheduleNextMidnight(context)

                val isBootAction = action == Intent.ACTION_BOOT_COMPLETED ||
                    action == "android.intent.action.QUICKBOOT_POWERON"

                if (isBootAction || action == Intent.ACTION_DATE_CHANGED ||
                    action == Intent.ACTION_TIME_CHANGED || action == Intent.ACTION_TIMEZONE_CHANGED
                ) {
                    val stillLocked = app.lockRepository.restoreAfterRebootIfNeeded()
                    if (stillLocked) {
                        LockGuardService.start(context)
                        if (isBootAction) {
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
                        }
                    } else {
                        ScheduleStartWorker.evaluateAndEnforceSchedule(context)
                    }
                    ScheduleStartWorker.scheduleNextStart(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
