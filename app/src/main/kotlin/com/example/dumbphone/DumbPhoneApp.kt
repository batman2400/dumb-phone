package com.example.dumbphone

import android.app.Application
import com.example.dumbphone.ads.AdConsentManager
import com.example.dumbphone.ads.RewardedTollManager
import com.example.dumbphone.data.apps.InstalledAppsRepository
import com.example.dumbphone.data.permissions.PermissionChecker
import com.example.dumbphone.data.preferences.LockPreferencesRepository
import com.example.dumbphone.service.LockGuardService
import com.example.dumbphone.service.MidnightResetWorker
import com.example.dumbphone.service.ScheduleStartWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point initializing repositories, AdMob SDK, midnight reset scheduling,
 * and active lockdown restoration.
 */
class DumbPhoneApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var lockRepository: LockPreferencesRepository
        private set
    lateinit var appsRepository: InstalledAppsRepository
        private set
    lateinit var permissionChecker: PermissionChecker
        private set
    lateinit var adConsentManager: AdConsentManager
        private set
    lateinit var rewardedTollManager: RewardedTollManager
        private set

    override fun onCreate() {
        super.onCreate()

        lockRepository = LockPreferencesRepository(this)
        appsRepository = InstalledAppsRepository(this)
        permissionChecker = PermissionChecker(this)
        adConsentManager = AdConsentManager(this)
        rewardedTollManager = RewardedTollManager(
            context = this,
            canRequestAds = { adConsentManager.canRequestAds },
            ensureAdsInitialized = { adConsentManager.initializeMobileAdsIfAllowed() },
        )

        adConsentManager.initializeMobileAdsIfAllowed()
        MidnightResetWorker.scheduleNextMidnight(this)

        appScope.launch {
            lockRepository.checkAndPerformMidnightReset()
            val stillLocked = lockRepository.restoreAfterRebootIfNeeded()
            if (stillLocked) {
                LockGuardService.start(this@DumbPhoneApp)
            } else {
                ScheduleStartWorker.evaluateAndEnforceSchedule(this@DumbPhoneApp)
            }
            ScheduleStartWorker.scheduleNextStart(this@DumbPhoneApp)
        }
    }
}
