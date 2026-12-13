package com.example.dumbphone.ui

import android.app.Application
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dumbphone.DumbPhoneApp
import com.example.dumbphone.ads.RewardedTollState
import com.example.dumbphone.ads.TollPurpose
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.data.preferences.FocusGoal
import com.example.dumbphone.data.preferences.LauncherMode
import com.example.dumbphone.data.preferences.LockState
import com.example.dumbphone.data.preferences.LockTimerMath
import com.example.dumbphone.data.preferences.ScheduleMath
import com.example.dumbphone.data.preferences.ThemeMode
import com.example.dumbphone.service.LockGuardPolicy
import com.example.dumbphone.service.LockGuardService
import com.example.dumbphone.service.ScheduleStartWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LauncherUiState(
    val isInitialized: Boolean = false,
    val lockState: LockState = LockState(),
    val remainingMs: Long = 0L,
    val clockText: String = "",
    val dateText: String = "",
    val greetingText: String = "",
    val permissions: PermissionStatus = PermissionStatus(),
    val installedApps: List<AppInfo> = emptyList(),
    val favoriteApps: List<AppInfo> = emptyList(),
    val essentialApps: List<AppInfo> = emptyList(),
    val tollState: RewardedTollState = RewardedTollState.Idle,
    val tollPurpose: TollPurpose = TollPurpose.EarlyExit,
    val isTempPassPickerOpen: Boolean = false,
    val activeTempPassApp: AppInfo? = null,
    val tempPassRemainingMs: Long = 0L,
    val scheduleSummary: String? = null,
    val is24HourClock: Boolean = true,
    val isAppDrawerOpen: Boolean = false,
    val isStartLockSheetOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isQuickDimActive: Boolean = false,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DumbPhoneApp
    private val lockRepo = app.lockRepository
    private val appsRepo = app.appsRepository
    private val permissionChecker = app.permissionChecker
    private val tollManager = app.rewardedTollManager

    private val _permissions = MutableStateFlow(permissionChecker.checkStatus())
    private val _clockPair = MutableStateFlow(readClockAndDate())
    private val _remainingMs = MutableStateFlow(0L)
    private val _tempPassRemainingMs = MutableStateFlow(0L)
    private val _isTempPassPickerOpen = MutableStateFlow(false)
    private val _isAppDrawerOpen = MutableStateFlow(false)
    private val _isStartLockSheetOpen = MutableStateFlow(false)
    private val _isSettingsOpen = MutableStateFlow(false)
    private val _isQuickDimActive = MutableStateFlow(false)

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _exitToPhoneLauncherEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val exitToPhoneLauncherEvent: SharedFlow<Unit> = _exitToPhoneLauncherEvent.asSharedFlow()

    private val _launchAppEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val launchAppEvent: SharedFlow<String> = _launchAppEvent.asSharedFlow()

    init {
        observeCombinedState()
        observeEarlyExitUnlock()
        startTickerLoop()
    }

    private fun observeCombinedState() {
        viewModelScope.launch {
            combine(
                lockRepo.stateFlow,
                appsRepo.appsFlow,
                _permissions,
                _clockPair,
                _remainingMs,
            ) { lockState, installed, perms, clockPair, remaining ->
                val byPkg = installed.associateBy { it.packageName }
                val effectiveEssentials = lockState.essentialPackages.ifEmpty { lockState.favoritePackages }
                val essentials = effectiveEssentials.mapNotNull { byPkg[it] }
                val favorites = essentials
                val activeTempApp = lockState.tempPassPackage?.let { byPkg[it] }
                val is24Hour = DateFormat.is24HourFormat(app)
                val schedSummary = if (lockState.scheduleEnabled) {
                    val startStr = ScheduleMath.formatMinutesOfDay(lockState.scheduleStartMinutes, is24Hour)
                    val endStr = ScheduleMath.formatMinutesOfDay(lockState.scheduleEndMinutes, is24Hour)
                    val daysStr = ScheduleMath.formatDaysSummary(lockState.scheduleDaysMask)
                    "$startStr–$endStr · $daysStr"
                } else {
                    null
                }
                LauncherUiState(
                    isInitialized = true,
                    lockState = lockState,
                    remainingMs = if (lockState.isLocked) remaining else 0L,
                    clockText = clockPair.first,
                    dateText = clockPair.second,
                    greetingText = formatGreeting(lockState.userName, LocalDateTime.now().hour),
                    permissions = perms,
                    installedApps = installed,
                    favoriteApps = favorites,
                    essentialApps = essentials,
                    activeTempPassApp = activeTempApp,
                    scheduleSummary = schedSummary,
                    is24HourClock = is24Hour,
                )
            }.combine(tollManager.stateFlow) { base, toll ->
                base.copy(tollState = toll)
            }.combine(tollManager.purposeFlow) { base, purpose ->
                base.copy(tollPurpose = purpose)
            }.combine(_tempPassRemainingMs) { base, tempMs ->
                base.copy(tempPassRemainingMs = tempMs)
            }.combine(_isTempPassPickerOpen) { base, picker ->
                base.copy(isTempPassPickerOpen = picker)
            }.combine(_isAppDrawerOpen) { base, drawer ->
                base.copy(isAppDrawerOpen = drawer)
            }.combine(_isStartLockSheetOpen) { base, sheet ->
                base.copy(isStartLockSheetOpen = sheet)
            }.combine(_isSettingsOpen) { base, settings ->
                base.copy(isSettingsOpen = settings)
            }.combine(_isQuickDimActive) { base, dim ->
                base.copy(isQuickDimActive = dim)
            }.collect { combined ->
                _uiState.value = combined
            }
        }
    }

    private fun observeEarlyExitUnlock() {
        viewModelScope.launch {
            tollManager.stateFlow.collect { toll ->
                if (toll is RewardedTollState.Unlocked) {
                    when (val purpose = tollManager.purposeFlow.value) {
                        TollPurpose.EarlyExit -> {
                            val currentMode = _uiState.value.lockState.launcherMode
                            lockRepo.unlockEarlyAndIncrementExitCount()
                            LockGuardService.stop(app)
                            tollManager.acknowledgeUnlocked()
                            if (currentMode == LauncherMode.FOCUS_ONLY) {
                                _exitToPhoneLauncherEvent.tryEmit(Unit)
                            }
                        }
                        is TollPurpose.TemporaryPass -> {
                            val endElapsed = SystemClock.elapsedRealtime() + LockState.TEMP_PASS_DURATION_MS
                            LockGuardService.notifyTempPassGranted(purpose.packageName, endElapsed)
                            val granted = lockRepo.grantTemporaryPass(purpose.packageName)
                            if (granted) {
                                _tempPassRemainingMs.value = LockState.TEMP_PASS_DURATION_MS
                            } else {
                                LockGuardService.notifyTempPassCleared()
                            }
                            _isTempPassPickerOpen.value = false
                            tollManager.acknowledgeUnlocked()
                            if (granted) {
                                // Brief yield so AdActivity completes teardown before MainActivity launches the pass app.
                                delay(300L)
                                _launchAppEvent.tryEmit(purpose.packageName)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startTickerLoop() {
        viewModelScope.launch {
            while (isActive) {
                _clockPair.value = readClockAndDate()
                val current = _uiState.value.lockState
                if (current.isLocked) {
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val bootCount = lockRepo.currentBootCount()
                    val remaining = LockTimerMath.computeRemainingMs(
                        isLocked = true,
                        lockEndElapsedRealtimeMs = current.lockEndElapsedRealtimeMs,
                        savedRemainingMs = current.remainingDurationMs,
                        savedBootCount = current.savedBootCount,
                        currentElapsedRealtimeMs = nowElapsed,
                        currentBootCount = bootCount,
                    )
                    _remainingMs.value = remaining

                    val tempRemaining = LockTimerMath.computeTempPassRemainingMs(
                        tempPassPackage = current.tempPassPackage,
                        tempPassEndElapsedRealtimeMs = current.tempPassEndElapsedRealtimeMs,
                        tempPassBootCount = current.tempPassBootCount,
                        currentElapsedRealtimeMs = nowElapsed,
                        currentBootCount = bootCount,
                    )
                    _tempPassRemainingMs.value = tempRemaining
                    if (!current.tempPassPackage.isNullOrBlank() && tempRemaining <= 0L) {
                        lockRepo.clearTemporaryPass()
                    }

                    if (remaining <= 0L) {
                        lockRepo.unlockNaturally()
                        LockGuardService.stop(app)
                        tollManager.cancelSequence()
                        if (current.launcherMode == LauncherMode.FOCUS_ONLY) {
                            _exitToPhoneLauncherEvent.tryEmit(Unit)
                        }
                    }
                } else {
                    _remainingMs.value = 0L
                    _tempPassRemainingMs.value = 0L
                }
                delay(1_000L)
            }
        }
    }

    fun onAppResumed() {
        _permissions.value = permissionChecker.checkStatus()
        appsRepo.refreshApps()
        _clockPair.value = readClockAndDate()

        viewModelScope.launch {
            lockRepo.checkAndPerformMidnightReset()
            val stillLocked = lockRepo.restoreAfterRebootIfNeeded()
            val current = lockRepo.getCurrentState()
            if (stillLocked && current.isLocked) {
                // Rescue accidental scheduled locks triggered before onboarding completed.
                if (!current.onboardingCompleted && !current.activeScheduleWindowKey.isNullOrBlank()) {
                    lockRepo.unlockNaturally()
                    LockGuardService.stop(app)
                    ScheduleStartWorker.scheduleNextStart(app)
                    _remainingMs.value = 0L
                    _tempPassRemainingMs.value = 0L
                    return@launch
                }
                val nowElapsed = SystemClock.elapsedRealtime()
                val bootCount = lockRepo.currentBootCount()
                val remaining = LockTimerMath.computeRemainingMs(
                    isLocked = true,
                    lockEndElapsedRealtimeMs = current.lockEndElapsedRealtimeMs,
                    savedRemainingMs = current.remainingDurationMs,
                    savedBootCount = current.savedBootCount,
                    currentElapsedRealtimeMs = nowElapsed,
                    currentBootCount = bootCount,
                )
                _remainingMs.value = remaining
                val tempRemaining = LockTimerMath.computeTempPassRemainingMs(
                    tempPassPackage = current.tempPassPackage,
                    tempPassEndElapsedRealtimeMs = current.tempPassEndElapsedRealtimeMs,
                    tempPassBootCount = current.tempPassBootCount,
                    currentElapsedRealtimeMs = nowElapsed,
                    currentBootCount = bootCount,
                )
                _tempPassRemainingMs.value = tempRemaining
                if (tempRemaining > 0L && !current.tempPassPackage.isNullOrBlank()) {
                    LockGuardService.notifyTempPassGranted(
                        current.tempPassPackage,
                        current.tempPassEndElapsedRealtimeMs,
                    )
                }
                if (remaining > 0L) {
                    LockGuardService.start(app)
                } else {
                    lockRepo.unlockNaturally()
                    LockGuardService.stop(app)
                }
            } else {
                LockGuardService.stop(app)
                if (current.onboardingCompleted && !_isSettingsOpen.value) {
                    ScheduleStartWorker.evaluateAndEnforceSchedule(app)
                }
                if (current.onboardingCompleted) {
                    ScheduleStartWorker.scheduleNextStart(app)
                }
            }
        }
    }

    fun getDefaultSuggestedEssentials(): List<String> = appsRepo.detectDefaultEssentials()

    fun setOnboardingStep(step: Int) {
        viewModelScope.launch {
            lockRepo.setOnboardingStep(step)
        }
    }

    fun completeOnboarding(
        essentials: List<String>,
        userName: String = "",
        focusGoal: FocusGoal? = null,
        defaultDurationMinutes: Int? = null,
    ) {
        viewModelScope.launch {
            lockRepo.completeOnboarding(
                essentials = essentials,
                userName = userName,
                focusGoal = focusGoal,
                defaultDurationMinutes = defaultDurationMinutes,
            )
            ScheduleStartWorker.scheduleNextStart(app)
        }
    }

    fun updateUserProfile(name: String, goal: FocusGoal?) {
        viewModelScope.launch {
            lockRepo.setUserProfile(name, goal)
        }
    }

    fun restartOnboarding() {
        _isSettingsOpen.value = false
        _isAppDrawerOpen.value = false
        _isStartLockSheetOpen.value = false
        viewModelScope.launch {
            lockRepo.resetOnboarding()
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            val installed = appsRepo.appsFlow.value
            val defaults = appsRepo.detectDefaultEssentials(installed)
            val fallback = installed.take(6).map { it.packageName }
            lockRepo.skipOnboarding(
                defaultEssentials = defaults.ifEmpty { fallback },
            )
            ScheduleStartWorker.scheduleNextStart(app)
        }
    }

    fun openAppDrawer() {
        if (_uiState.value.lockState.isLocked) return
        _isAppDrawerOpen.value = true
    }

    fun closeAppDrawer() {
        _isAppDrawerOpen.value = false
    }

    fun openStartLockSheet() {
        if (_uiState.value.lockState.isLocked) return
        _permissions.value = permissionChecker.checkStatus()
        _isStartLockSheetOpen.value = true
    }

    fun closeStartLockSheet() {
        _isStartLockSheetOpen.value = false
    }

    fun openSettings() {
        if (_uiState.value.lockState.isLocked) return
        _permissions.value = permissionChecker.checkStatus()
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
        viewModelScope.launch {
            ScheduleStartWorker.evaluateAndEnforceSchedule(app)
            ScheduleStartWorker.scheduleNextStart(app)
        }
    }

    fun toggleQuickDim(active: Boolean) {
        if (_uiState.value.lockState.isLocked) {
            _isQuickDimActive.value = false
            return
        }
        _isQuickDimActive.value = active
    }

    fun startDumbPhoneMode(durationMinutes: Int) {
        val perms = permissionChecker.checkStatus()
        _permissions.value = perms
        val mode = _uiState.value.lockState.launcherMode
        if (!perms.isReadyForLock(mode)) return

        val durationMs = durationMinutes.coerceAtLeast(1) * 60_000L
        viewModelScope.launch {
            lockRepo.startLockSession(durationMs)
            _remainingMs.value = durationMs
            _isStartLockSheetOpen.value = false
            _isAppDrawerOpen.value = false
            _isSettingsOpen.value = false
            _isQuickDimActive.value = false
            LockGuardService.start(app)
        }
    }

    fun launchApp(packageName: String) {
        _isAppDrawerOpen.value = false
        appsRepo.launchApp(packageName)
    }

    fun launchEmergencyDialer() {
        appsRepo.launchEmergencyDialer()
    }

    fun openEarlyExitFlow() {
        _isTempPassPickerOpen.value = false
        val exitCount = _uiState.value.lockState.dailyExitCount
        tollManager.openConfirmation(exitCount)
    }

    fun openTempPassPicker() {
        val lockState = _uiState.value.lockState
        if (!lockState.isLocked || !lockState.canRequestTempPass) return
        _isTempPassPickerOpen.value = true
    }

    fun closeTempPassPicker() {
        _isTempPassPickerOpen.value = false
    }

    fun getTempPassEligibleApps(): List<AppInfo> {
        val state = _uiState.value
        val essentialSet = state.lockState.essentialPackages.toSet()
        val dialerPkg = appsRepo.getDefaultDialerPackage()
        return state.installedApps.filter { appInfo ->
            !LockGuardPolicy.isHardBlocked(appInfo.packageName) &&
                appInfo.packageName !in essentialSet &&
                appInfo.packageName != dialerPkg
        }
    }

    fun selectAppForTemporaryPass(appInfo: AppInfo) {
        if (LockGuardPolicy.isHardBlocked(appInfo.packageName)) return
        val lockState = _uiState.value.lockState
        if (!lockState.isLocked || !lockState.canRequestTempPass) return

        _isTempPassPickerOpen.value = false
        if (lockState.hasFreeTempPass) {
            val endElapsed = SystemClock.elapsedRealtime() + LockState.TEMP_PASS_DURATION_MS
            LockGuardService.notifyTempPassGranted(appInfo.packageName, endElapsed)
            viewModelScope.launch {
                val granted = lockRepo.grantTemporaryPass(appInfo.packageName)
                if (granted) {
                    _tempPassRemainingMs.value = LockState.TEMP_PASS_DURATION_MS
                    _launchAppEvent.tryEmit(appInfo.packageName)
                } else {
                    LockGuardService.notifyTempPassCleared()
                }
            }
        } else {
            tollManager.openTempPassConfirmation(appInfo.packageName, appInfo.label)
        }
    }

    fun startWatchingEarlyExitAds() {
        tollManager.startTollSequence()
    }

    fun watchCurrentAd() {
        tollManager.showCurrentAd()
    }

    fun cancelEarlyExit() {
        tollManager.cancelSequence()
    }

    fun acknowledgeDismissedEarly() {
        tollManager.acknowledgeDismissedEarly()
    }

    fun onOfflineFallbackPaused() {
        tollManager.onFallbackLeftScreen()
    }

    fun updateFavorites(packages: List<String>) {
        viewModelScope.launch { lockRepo.setFavoritePackages(packages) }
    }

    fun updateEssentials(packages: List<String>) {
        viewModelScope.launch { lockRepo.setEssentialPackages(packages) }
    }

    fun updateDefaultDuration(minutes: Int) {
        viewModelScope.launch { lockRepo.setDefaultDurationMinutes(minutes) }
    }

    fun updateDoubleTapDim(enabled: Boolean) {
        viewModelScope.launch { lockRepo.setDoubleTapDimEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { lockRepo.setThemeMode(mode) }
    }

    fun setLauncherMode(mode: LauncherMode) {
        viewModelScope.launch { lockRepo.setLauncherMode(mode) }
    }

    fun updateSchedule(
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
    ) {
        viewModelScope.launch {
            lockRepo.updateSchedule(enabled, startMinutes, endMinutes, daysMask)
            ScheduleStartWorker.scheduleNextStart(app)
        }
    }

    fun hasEssentialDialer(): Boolean {
        val dialerPkg = appsRepo.getDefaultDialerPackage() ?: return false
        return dialerPkg in _uiState.value.lockState.essentialPackages
    }

    private fun readClockAndDate(): Pair<String, String> {
        val now = LocalDateTime.now()
        val is24Hour = DateFormat.is24HourFormat(app)
        val clockPattern = if (is24Hour) "HH:mm" else "h:mm"
        val clock = now.format(DateTimeFormatter.ofPattern(clockPattern, Locale.getDefault()))
        val date = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
        return clock to date
    }

    companion object {
        fun formatGreeting(userName: String, hourOfDay: Int): String {
            val trimmed = userName.trim()
            if (trimmed.isEmpty()) return ""
            val prefix = when (hourOfDay) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                else -> "Good evening"
            }
            return "$prefix, $trimmed"
        }
    }
}
