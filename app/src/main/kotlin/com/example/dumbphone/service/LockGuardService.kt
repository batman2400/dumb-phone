package com.example.dumbphone.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.dumbphone.DumbPhoneApp
import com.example.dumbphone.MainActivity
import com.example.dumbphone.R
import com.example.dumbphone.ads.RewardedTollState
import com.example.dumbphone.data.preferences.LauncherMode
import com.example.dumbphone.data.preferences.LockTimerMath
import com.example.dumbphone.data.preferences.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Persistent `specialUse` ForegroundService enforcing Dumb Phone Mode without AccessibilityService.
 * Polls UsageStatsManager every 400ms, checkpoints remaining time every 15s, and displays an instant
 * #000000 overlay shield + brings MainActivity to the front whenever a blocked package enters foreground.
 */
class LockGuardService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var shieldDismissJob: Job? = null

    private lateinit var notificationManager: NotificationManager
    private lateinit var usageStatsManager: UsageStatsManager
    private var windowManager: WindowManager? = null
    private var shieldView: View? = null

    private var lastKnownForegroundPackage: String? = null
    private var lastEventQueryTimeMs: Long = 0L
    private var lastBlockTriggerElapsedMs: Long = 0L

    private val timeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            serviceScope.launch {
                val app = application as? DumbPhoneApp ?: return@launch
                app.lockRepository.checkAndPerformMidnightReset()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        notificationManager = getSystemService(NotificationManager::class.java)
        usageStatsManager = getSystemService(UsageStatsManager::class.java)
        windowManager = getSystemService(WindowManager::class.java)
        lastEventQueryTimeMs = System.currentTimeMillis() - INITIAL_LOOKBACK_MS

        createNotificationChannel()
        registerTimeChangeReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification(remainingText = null))
        if (monitorJob?.isActive != true) {
            startMonitorLoop()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        activeInstance = null
        monitorJob?.cancel()
        shieldDismissJob?.cancel()
        removeShieldOverlay()
        try {
            unregisterReceiver(timeChangeReceiver)
        } catch (_: Exception) {
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startMonitorLoop() {
        val app = application as DumbPhoneApp
        val repo = app.lockRepository

        monitorJob = serviceScope.launch {
            if (!repo.restoreAfterRebootIfNeeded()) {
                stopSelf()
                return@launch
            }

            var tickCount = 0
            while (isActive) {
                val state = repo.getCurrentState()
                if (!state.isLocked) {
                    removeShieldOverlay()
                    stopSelf()
                    break
                }

                val currentBoot = repo.currentBootCount()
                val remainingMs = LockTimerMath.computeRemainingMs(
                    isLocked = state.isLocked,
                    lockEndElapsedRealtimeMs = state.lockEndElapsedRealtimeMs,
                    savedRemainingMs = state.remainingDurationMs,
                    savedBootCount = state.savedBootCount,
                    currentElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                    currentBootCount = currentBoot,
                )

                if (remainingMs <= 0L) {
                    repo.unlockNaturally()
                    removeShieldOverlay()
                    if (state.launcherMode == LauncherMode.ALWAYS_ON ||
                        app.permissionChecker.isDefaultHomeLauncher()
                    ) {
                        bringMainActivityToFront()
                    } else {
                        returnToSystemHomeLauncher()
                    }
                    stopSelf()
                    break
                }

                tickCount++
                if (tickCount % CHECKPOINT_INTERVAL_TICKS == 0) {
                    repo.updateRemainingDuration(remainingMs)
                    repo.checkAndPerformMidnightReset()
                    updateNotification(LockTimerMath.formatCountdownHms(remainingMs))
                }

                val nowElapsed = SystemClock.elapsedRealtime()
                val fastPkg = fastTempPassPackage
                val fastRemaining = if (!fastPkg.isNullOrBlank()) {
                    (fastTempPassEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                } else {
                    0L
                }
                val tempPassRemainingMs = LockTimerMath.computeTempPassRemainingMs(
                    tempPassPackage = state.tempPassPackage,
                    tempPassEndElapsedRealtimeMs = state.tempPassEndElapsedRealtimeMs,
                    tempPassBootCount = state.tempPassBootCount,
                    currentElapsedRealtimeMs = nowElapsed,
                    currentBootCount = currentBoot,
                )
                if (!state.tempPassPackage.isNullOrBlank() && tempPassRemainingMs <= 0L && fastRemaining <= 0L) {
                    repo.clearTemporaryPass()
                }
                val activeTempPkg = when {
                    fastRemaining > 0L -> fastPkg
                    tempPassRemainingMs > 0L -> state.tempPassPackage
                    else -> null
                }

                val foregroundPackage = queryCurrentForegroundPackage()
                val isShowingAd = app.rewardedTollManager.stateFlow.value is RewardedTollState.ShowingAd
                val allowed = if (isShowingAd && !LockGuardPolicy.isHardBlocked(foregroundPackage)) {
                    true
                } else {
                    LockGuardPolicy.isPackageAllowed(
                        packageName = foregroundPackage,
                        ownPackage = packageName,
                        essentialPackages = state.essentialPackages.toSet(),
                        defaultDialerPackage = getDefaultDialerSafely(),
                        activeImePackage = getActiveImePackageSafely(),
                        tempAllowedPackage = activeTempPkg,
                    )
                }

                if (!allowed) {
                    val nowBlockElapsed = SystemClock.elapsedRealtime()
                    if (nowBlockElapsed - lastBlockTriggerElapsedMs >= BLOCK_DEBOUNCE_MS) {
                        lastBlockTriggerElapsedMs = nowBlockElapsed
                        val shieldColor = resolveShieldColor(state.themeMode)
                        showShieldOverlayBriefly(shieldColor)
                        bringMainActivityToFront()
                    }
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun queryCurrentForegroundPackage(): String? {
        val now = System.currentTimeMillis()
        val start = (lastEventQueryTimeMs - 1_000L).coerceAtLeast(now - MAX_LOOKBACK_MS)
        val events = try {
            usageStatsManager.queryEvents(start, now)
        } catch (_: Exception) {
            return lastKnownForegroundPackage
        }

        val event = UsageEvents.Event()
        var latestPackage: String? = null
        var latestTimestamp = 0L

        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isForegroundEvent && event.timeStamp >= latestTimestamp) {
                latestTimestamp = event.timeStamp
                latestPackage = event.packageName
            }
        }

        lastEventQueryTimeMs = now
        if (!latestPackage.isNullOrBlank()) {
            lastKnownForegroundPackage = latestPackage
        }
        return lastKnownForegroundPackage
    }

    private fun resolveShieldColor(themeMode: ThemeMode): Int {
        val isDark = when (themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> {
                val nightFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }
        return if (isDark) Color.BLACK else Color.WHITE
    }

    private fun showShieldOverlayBriefly(shieldColor: Int) {
        if (!Settings.canDrawOverlays(this)) return
        serviceScope.launch(Dispatchers.Main) {
            attachShieldOverlay(shieldColor)
            shieldDismissJob?.cancel()
            shieldDismissJob = serviceScope.launch(Dispatchers.Main) {
                delay(SHIELD_DURATION_MS)
                removeShieldOverlayInternal()
            }
        }
    }

    private fun attachShieldOverlay(shieldColor: Int) {
        if (shieldView != null) return
        val wm = windowManager ?: return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val overlay = View(this).apply {
            setBackgroundColor(shieldColor)
        }
        try {
            wm.addView(overlay, params)
            shieldView = overlay
        } catch (_: Exception) {
            shieldView = null
        }
    }

    private fun removeShieldOverlay() {
        serviceScope.launch(Dispatchers.Main) {
            removeShieldOverlayInternal()
        }
    }

    private fun removeShieldOverlayInternal() {
        val view = shieldView ?: return
        shieldView = null
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    private fun returnToSystemHomeLauncher() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(homeIntent)
        } catch (_: Exception) {
        }
    }

    private fun bringMainActivityToFront() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        try {
            startActivity(launchIntent)
        } catch (_: Exception) {
        }
    }

    private fun getDefaultDialerSafely(): String? = try {
        getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    } catch (_: Exception) {
        null
    }

    private fun getActiveImePackageSafely(): String? = try {
        val imeId = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        imeId?.substringBefore('/')?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.lock_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.lock_notification_channel_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun updateNotification(remainingText: String) {
        try {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(remainingText))
        } catch (_: Exception) {
        }
    }

    private fun buildNotification(remainingText: String?): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = if (remainingText != null) {
            "$remainingText remaining"
        } else {
            getString(R.string.lock_notification_body_default)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_dumbphone)
            .setContentTitle(getString(R.string.lock_notification_title))
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun registerTimeChangeReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeChangeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(timeChangeReceiver, filter)
        }
    }

    companion object {
        private const val CHANNEL_ID = "dumb_phone_lock_guard"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 400L
        private const val CHECKPOINT_INTERVAL_TICKS = 37 // ~15s at 400ms interval
        private const val INITIAL_LOOKBACK_MS = 5_000L
        private const val MAX_LOOKBACK_MS = 10_000L
        private const val BLOCK_DEBOUNCE_MS = 500L
        private const val SHIELD_DURATION_MS = 500L

        @Volatile
        private var activeInstance: LockGuardService? = null

        @Volatile
        private var fastTempPassPackage: String? = null

        @Volatile
        private var fastTempPassEndElapsedMs: Long = 0L

        fun notifyTempPassGranted(packageName: String, endElapsedMs: Long) {
            fastTempPassPackage = packageName
            fastTempPassEndElapsedMs = endElapsedMs
        }

        fun notifyTempPassCleared() {
            fastTempPassPackage = null
            fastTempPassEndElapsedMs = 0L
        }

        fun notifyForegroundSelf(packageName: String) {
            activeInstance?.lastKnownForegroundPackage = packageName
        }

        fun start(context: Context) {
            val intent = Intent(context, LockGuardService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, LockGuardService::class.java))
            } catch (_: Exception) {
            }
        }

        fun dismissShieldNow() {
            activeInstance?.removeShieldOverlay()
        }
    }
}
