package com.example.dumbphone

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dumbphone.ads.RewardedTollState
import com.example.dumbphone.service.LockGuardService
import com.example.dumbphone.ui.LauncherViewModel
import com.example.dumbphone.ui.home.AppDrawerOverlay
import com.example.dumbphone.ui.home.HomeScreen
import com.example.dumbphone.ui.home.StartLockBottomSheet
import com.example.dumbphone.ui.locked.EarlyExitFlowScreen
import com.example.dumbphone.ui.locked.LockedHomeScreen
import com.example.dumbphone.ui.locked.TemporaryPassPickerScreen
import com.example.dumbphone.ui.onboarding.OnboardingScreen
import com.example.dumbphone.ui.settings.SettingsScreen
import com.example.dumbphone.ui.theme.DumbPhoneTheme
import com.example.dumbphone.ui.theme.PureBlack

/**
 * SingleTask root HOME launcher hosting all Dumb Phone states in pure AMOLED monochrome.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onAppResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val state = viewModel.uiState.value
                    when {
                        state.isQuickDimActive -> viewModel.toggleQuickDim(false)
                        state.isTempPassPickerOpen -> viewModel.closeTempPassPicker()
                        state.isAppDrawerOpen -> viewModel.closeAppDrawer()
                        state.isSettingsOpen -> viewModel.closeSettings()
                        state.isStartLockSheetOpen -> viewModel.closeStartLockSheet()
                        // Consume back on root launcher screens so Android never falls back to another launcher.
                        else -> Unit
                    }
                }
            },
        )

        val app = application as DumbPhoneApp
        app.rewardedTollManager.attachActivity(this)

        setContent {
            DumbPhoneTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(state.isQuickDimActive) {
                    val params = window.attributes
                    params.screenBrightness = if (state.isQuickDimActive) {
                        0.01f
                    } else {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                    window.attributes = params
                }

                if (!state.isInitialized) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PureBlack),
                    )
                } else {
                    val permChecker = app.permissionChecker
                    val showNotificationRow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

                    when {
                        // State 2 & State 3: Active Dumb Phone Mode (Locked)
                        state.lockState.isLocked -> {
                            when {
                                state.tollState !is RewardedTollState.Idle -> {
                                    EarlyExitFlowScreen(
                                        tollState = state.tollState,
                                        tollPurpose = state.tollPurpose,
                                        remainingLockMs = state.remainingMs,
                                        onConfirmStart = viewModel::startWatchingEarlyExitAds,
                                        onWatchCurrentAd = viewModel::watchCurrentAd,
                                        onCancel = viewModel::cancelEarlyExit,
                                        onAcknowledgeDismissedEarly = viewModel::acknowledgeDismissedEarly,
                                        onOfflineFallbackPaused = viewModel::onOfflineFallbackPaused,
                                    )
                                }
                                state.isTempPassPickerOpen -> {
                                    TemporaryPassPickerScreen(
                                        eligibleApps = viewModel.getTempPassEligibleApps(),
                                        hasFreeTempPass = state.lockState.hasFreeTempPass,
                                        remainingPassesToday = state.lockState.remainingTempPassesToday,
                                        onSelectApp = viewModel::selectAppForTemporaryPass,
                                        onClose = viewModel::closeTempPassPicker,
                                    )
                                }
                                else -> {
                                    LockedHomeScreen(
                                        clockText = state.clockText,
                                        remainingMs = state.remainingMs,
                                        essentialApps = state.essentialApps,
                                        hasEssentialDialer = viewModel.hasEssentialDialer(),
                                        activeTempPassApp = state.activeTempPassApp,
                                        tempPassRemainingMs = state.tempPassRemainingMs,
                                        hasFreeTempPass = state.lockState.hasFreeTempPass,
                                        remainingTempPassesToday = state.lockState.remainingTempPassesToday,
                                        canRequestTempPass = state.lockState.canRequestTempPass,
                                        onLaunchApp = viewModel::launchApp,
                                        onLaunchEmergencyDialer = viewModel::launchEmergencyDialer,
                                        onRequestTempPass = viewModel::openTempPassPicker,
                                        onRequestEarlyExit = viewModel::openEarlyExitFlow,
                                    )
                                }
                            }
                        }

                        // State 0: First-Time Onboarding
                        !state.lockState.onboardingCompleted -> {
                            OnboardingScreen(
                                permissions = state.permissions,
                                installedApps = state.installedApps,
                                defaultEssentials = viewModel.getDefaultSuggestedEssentials(),
                                showNotificationRow = showNotificationRow,
                                onRequestDefaultHome = {
                                    startActivity(permChecker.buildDefaultHomeSettingsIntent())
                                },
                                onRequestUsageAccess = {
                                    startActivity(permChecker.buildUsageAccessSettingsIntent())
                                },
                                onRequestOverlay = {
                                    startActivity(permChecker.buildOverlaySettingsIntent())
                                },
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    }
                                },
                                onComplete = viewModel::completeOnboarding,
                                onSkip = viewModel::skipOnboarding,
                            )
                        }

                        // State 1B: Settings (Unlocked only)
                        state.isSettingsOpen -> {
                            SettingsScreen(
                                lockState = state.lockState,
                                is24HourClock = state.is24HourClock,
                                installedApps = state.installedApps,
                                permissions = state.permissions,
                                showNotificationRow = showNotificationRow,
                                onUpdateFavorites = viewModel::updateFavorites,
                                onUpdateEssentials = viewModel::updateEssentials,
                                onUpdateDefaultDuration = viewModel::updateDefaultDuration,
                                onUpdateDoubleTapDim = viewModel::updateDoubleTapDim,
                                onUpdateSchedule = viewModel::updateSchedule,
                                onRequestDefaultHome = {
                                    startActivity(permChecker.buildDefaultHomeSettingsIntent())
                                },
                                onRequestUsageAccess = {
                                    startActivity(permChecker.buildUsageAccessSettingsIntent())
                                },
                                onRequestOverlay = {
                                    startActivity(permChecker.buildOverlaySettingsIntent())
                                },
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    }
                                },
                                onClose = viewModel::closeSettings,
                            )
                        }

                        // State 1A: A-Z App Drawer
                        state.isAppDrawerOpen -> {
                            AppDrawerOverlay(
                                apps = state.installedApps,
                                onLaunchApp = viewModel::launchApp,
                                onClose = viewModel::closeAppDrawer,
                            )
                        }

                        // State 1: Normal Minimalist Launcher
                        else -> {
                            HomeScreen(
                                clockText = state.clockText,
                                dateText = state.dateText,
                                nextExitCost = state.lockState.nextEarlyExitCost,
                                scheduleSummary = state.scheduleSummary,
                                favoriteApps = state.favoriteApps,
                                doubleTapDimEnabled = state.lockState.doubleTapDimEnabled,
                                isQuickDimActive = state.isQuickDimActive,
                                onLaunchApp = viewModel::launchApp,
                                onOpenDrawer = viewModel::openAppDrawer,
                                onOpenSettings = viewModel::openSettings,
                                onOpenStartLockSheet = viewModel::openStartLockSheet,
                                onToggleQuickDim = viewModel::toggleQuickDim,
                            )

                            if (state.isStartLockSheetOpen) {
                                StartLockBottomSheet(
                                    defaultDurationMinutes = state.lockState.defaultDurationMinutes,
                                    nextExitCost = state.lockState.nextEarlyExitCost,
                                    essentialApps = state.essentialApps,
                                    permissions = state.permissions,
                                    onRequestDefaultHome = {
                                        startActivity(permChecker.buildDefaultHomeSettingsIntent())
                                    },
                                    onRequestUsageAccess = {
                                        startActivity(permChecker.buildUsageAccessSettingsIntent())
                                    },
                                    onRequestOverlay = {
                                        startActivity(permChecker.buildOverlaySettingsIntent())
                                    },
                                    onConfirmLock = viewModel::startDumbPhoneMode,
                                    onDismiss = viewModel::closeStartLockSheet,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LockGuardService.dismissShieldNow()
        (application as DumbPhoneApp).rewardedTollManager.attachActivity(this)
        viewModel.onAppResumed()
    }

    override fun onDestroy() {
        (application as DumbPhoneApp).rewardedTollManager.detachActivity(this)
        super.onDestroy()
    }
}
