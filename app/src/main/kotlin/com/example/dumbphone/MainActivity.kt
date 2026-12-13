package com.example.dumbphone

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dumbphone.ads.RewardedTollState
import com.example.dumbphone.data.preferences.LauncherMode
import com.example.dumbphone.data.preferences.ThemeMode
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
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoTheme

private enum class RootRoute {
    LOADING,
    ONBOARDING,
    HOME,
    APP_DRAWER,
    SETTINGS,
    LOCKED_HOME,
    TEMP_PASS_PICKER,
    EARLY_EXIT,
}

/**
 * SingleTask root launcher hosting all Dumb Phone states in monochrome Dark or Light mode.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onAppResumed()
    }

    private val homeRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.onAppResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        super.onCreate(savedInstanceState)

        val app = application as DumbPhoneApp
        app.rewardedTollManager.attachActivity(this)
        app.adConsentManager.gatherConsent(this)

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
                        !state.lockState.isLocked &&
                            state.lockState.launcherMode == LauncherMode.FOCUS_ONLY &&
                            !state.permissions.isDefaultHome -> {
                            moveTaskToBack(true)
                        }
                        // Consume back when Always-On HOME or locked so Android stays in Dumb Phone.
                        else -> Unit
                    }
                }
            },
        )

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (state.lockState.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(isDark, state.isQuickDimActive) {
                if (isDark || state.isQuickDimActive) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.BLACK),
                        navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
                        navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
                    )
                }
            }

            LaunchedEffect(state.isQuickDimActive) {
                val params = window.attributes
                params.screenBrightness = if (state.isQuickDimActive) {
                    0.01f
                } else {
                    WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                window.attributes = params
            }

            LaunchedEffect(Unit) {
                viewModel.exitToPhoneLauncherEvent.collect {
                    exitToRegularLauncher(app)
                }
            }

            LaunchedEffect(Unit) {
                viewModel.launchAppEvent.collect { pkg ->
                    app.appsRepository.launchApp(pkg)
                }
            }

            DumbPhoneTheme(themeMode = state.lockState.themeMode) {
                val permChecker = app.permissionChecker
                val showNotificationRow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                val showRestrictedSettingsHint = permChecker.shouldShowRestrictedSettingsHint()
                val showAdPrivacyOptions by app.adConsentManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()
                val route = when {
                    !state.isInitialized -> RootRoute.LOADING
                    state.lockState.isLocked && state.tollState !is RewardedTollState.Idle -> RootRoute.EARLY_EXIT
                    state.lockState.isLocked && state.isTempPassPickerOpen -> RootRoute.TEMP_PASS_PICKER
                    state.lockState.isLocked -> RootRoute.LOCKED_HOME
                    !state.lockState.onboardingCompleted -> RootRoute.ONBOARDING
                    state.isSettingsOpen -> RootRoute.SETTINGS
                    state.isAppDrawerOpen -> RootRoute.APP_DRAWER
                    else -> RootRoute.HOME
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MonoTheme.colors.background),
                ) {
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            when {
                                targetState == RootRoute.APP_DRAWER || targetState == RootRoute.TEMP_PASS_PICKER ->
                                    MonoMotion.modalSlideUpEnter().togetherWith(
                                        androidx.compose.animation.fadeOut(
                                            androidx.compose.animation.core.tween(MonoMotion.DurationQuick),
                                        ),
                                    )

                                initialState == RootRoute.APP_DRAWER || initialState == RootRoute.TEMP_PASS_PICKER ->
                                    androidx.compose.animation.fadeIn(
                                        androidx.compose.animation.core.tween(MonoMotion.DurationStandard),
                                    ).togetherWith(MonoMotion.modalSlideDownExit())

                                targetState == RootRoute.SETTINGS ->
                                    MonoMotion.lateralSlideInEnter().togetherWith(
                                        androidx.compose.animation.fadeOut(
                                            androidx.compose.animation.core.tween(MonoMotion.DurationQuick),
                                        ),
                                    )

                                initialState == RootRoute.SETTINGS ->
                                    androidx.compose.animation.fadeIn(
                                        androidx.compose.animation.core.tween(MonoMotion.DurationStandard),
                                    ).togetherWith(MonoMotion.lateralSlideOutExit())

                                else -> MonoMotion.calmCrossfade()
                            }
                        },
                        label = "rootRoute",
                    ) { activeRoute ->
                        when (activeRoute) {
                            RootRoute.LOADING -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MonoTheme.colors.background),
                                )
                            }

                            RootRoute.EARLY_EXIT -> {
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

                            RootRoute.TEMP_PASS_PICKER -> {
                                TemporaryPassPickerScreen(
                                    eligibleApps = viewModel.getTempPassEligibleApps(),
                                    hasFreeTempPass = state.lockState.hasFreeTempPass,
                                    remainingPassesToday = state.lockState.remainingTempPassesToday,
                                    onSelectApp = viewModel::selectAppForTemporaryPass,
                                    onClose = viewModel::closeTempPassPicker,
                                )
                            }

                            RootRoute.LOCKED_HOME -> {
                                LockedHomeScreen(
                                    clockText = state.clockText,
                                    remainingMs = state.remainingMs,
                                    focusGoal = state.lockState.focusGoal,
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

                            RootRoute.ONBOARDING -> {
                                OnboardingScreen(
                                    currentStep = state.lockState.onboardingStep,
                                    permissions = state.permissions,
                                    launcherMode = state.lockState.launcherMode,
                                    themeMode = state.lockState.themeMode,
                                    initialUserName = state.lockState.userName,
                                    initialFocusGoal = state.lockState.focusGoal,
                                    initialDefaultDurationMinutes = state.lockState.defaultDurationMinutes,
                                    initialEssentials = state.lockState.essentialPackages,
                                    installedApps = state.installedApps,
                                    defaultEssentials = viewModel.getDefaultSuggestedEssentials(),
                                    showNotificationRow = showNotificationRow,
                                    showRestrictedSettingsHint = showRestrictedSettingsHint,
                                    onStepChange = viewModel::setOnboardingStep,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onSelectLauncherMode = viewModel::setLauncherMode,
                                    onSaveProfile = viewModel::updateUserProfile,
                                    onSaveEssentials = viewModel::updateEssentials,
                                    onSaveDefaultDuration = viewModel::updateDefaultDuration,
                                    onRequestDefaultHome = { requestDefaultHomeOrPicker(app) },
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
                                    onOpenAppInfo = {
                                        startActivity(permChecker.buildAppInfoSettingsIntent())
                                    },
                                    onComplete = viewModel::completeOnboarding,
                                    onSkip = viewModel::skipOnboarding,
                                )
                            }

                            RootRoute.SETTINGS -> {
                                SettingsScreen(
                                    lockState = state.lockState,
                                    is24HourClock = state.is24HourClock,
                                    installedApps = state.installedApps,
                                    permissions = state.permissions,
                                    showNotificationRow = showNotificationRow,
                                    showRestrictedSettingsHint = showRestrictedSettingsHint,
                                    showAdPrivacyOptions = showAdPrivacyOptions,
                                    privacyPolicyUrl = BuildConfig.PRIVACY_POLICY_URL,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onSelectLauncherMode = viewModel::setLauncherMode,
                                    onUpdateUserProfile = viewModel::updateUserProfile,
                                    onRestartOnboarding = viewModel::restartOnboarding,
                                    onUpdateEssentials = viewModel::updateEssentials,
                                    onUpdateDefaultDuration = viewModel::updateDefaultDuration,
                                    onUpdateDoubleTapDim = viewModel::updateDoubleTapDim,
                                    onUpdateSchedule = viewModel::updateSchedule,
                                    onRequestDefaultHome = { requestDefaultHomeOrPicker(app) },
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
                                    onOpenAppInfo = {
                                        startActivity(permChecker.buildAppInfoSettingsIntent())
                                    },
                                    onOpenPrivacyPolicy = {
                                        val url = BuildConfig.PRIVACY_POLICY_URL
                                        if (url.isNotBlank()) {
                                            try {
                                                startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            } catch (_: Exception) {
                                            }
                                        }
                                    },
                                    onOpenAdPrivacyOptions = {
                                        app.adConsentManager.showPrivacyOptionsForm(this@MainActivity)
                                    },
                                    onClose = viewModel::closeSettings,
                                )
                            }

                            RootRoute.APP_DRAWER -> {
                                AppDrawerOverlay(
                                    apps = state.installedApps,
                                    onLaunchApp = viewModel::launchApp,
                                    onClose = viewModel::closeAppDrawer,
                                )
                            }

                            RootRoute.HOME -> {
                                HomeScreen(
                                    clockText = state.clockText,
                                    dateText = state.dateText,
                                    greetingText = state.greetingText,
                                    nextExitCost = state.lockState.nextEarlyExitCost,
                                    scheduleSummary = state.scheduleSummary,
                                    essentialApps = state.essentialApps,
                                    doubleTapDimEnabled = state.lockState.doubleTapDimEnabled,
                                    isQuickDimActive = state.isQuickDimActive,
                                    onLaunchApp = viewModel::launchApp,
                                    onOpenDrawer = viewModel::openAppDrawer,
                                    onExitLauncher = { exitToRegularLauncher(app) },
                                    onOpenSettings = viewModel::openSettings,
                                    onOpenStartLockSheet = viewModel::openStartLockSheet,
                                    onToggleQuickDim = viewModel::toggleQuickDim,
                                )
                            }
                        }
                    }

                    if (route == RootRoute.HOME && state.isStartLockSheetOpen) {
                        StartLockBottomSheet(
                            defaultDurationMinutes = state.lockState.defaultDurationMinutes,
                            nextExitCost = state.lockState.nextEarlyExitCost,
                            launcherMode = state.lockState.launcherMode,
                            essentialApps = state.essentialApps,
                            permissions = state.permissions,
                            showRestrictedSettingsHint = showRestrictedSettingsHint,
                            onRequestDefaultHome = { requestDefaultHomeOrPicker(app) },
                            onRequestUsageAccess = {
                                startActivity(permChecker.buildUsageAccessSettingsIntent())
                            },
                            onRequestOverlay = {
                                startActivity(permChecker.buildOverlaySettingsIntent())
                            },
                            onOpenAppInfo = {
                                startActivity(permChecker.buildAppInfoSettingsIntent())
                            },
                            onConfirmLock = viewModel::startDumbPhoneMode,
                            onDismiss = viewModel::closeStartLockSheet,
                        )
                    }
                }
            }
        }
    }

    private fun requestDefaultHomeOrPicker(app: DumbPhoneApp) {
        val roleIntent = app.permissionChecker.buildRequestHomeRoleIntent()
        if (roleIntent != null) {
            try {
                homeRoleLauncher.launch(roleIntent)
                return
            } catch (_: Exception) {
            }
        }
        startActivity(app.permissionChecker.buildDefaultHomeSettingsIntent())
    }

    private fun exitToRegularLauncher(app: DumbPhoneApp) {
        if (!app.permissionChecker.isDefaultHomeLauncher()) {
            try {
                startActivity(app.permissionChecker.buildSystemHomeIntent())
                moveTaskToBack(true)
            } catch (_: Exception) {
                startActivity(app.permissionChecker.buildDefaultHomeSettingsIntent())
            }
        } else {
            // Currently the default HOME app: open Android's Home App switcher so user can pick Pixel/One UI Home.
            startActivity(app.permissionChecker.buildDefaultHomeSettingsIntent())
        }
    }

    override fun onResume() {
        super.onResume()
        LockGuardService.dismissShieldNow()
        LockGuardService.notifyForegroundSelf(packageName)
        (application as DumbPhoneApp).rewardedTollManager.attachActivity(this)
        viewModel.onAppResumed()
    }

    override fun onDestroy() {
        (application as DumbPhoneApp).rewardedTollManager.detachActivity(this)
        super.onDestroy()
    }
}
