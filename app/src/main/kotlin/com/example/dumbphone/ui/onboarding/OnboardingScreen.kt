package com.example.dumbphone.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.data.preferences.FocusGoal
import com.example.dumbphone.data.preferences.LauncherMode
import com.example.dumbphone.data.preferences.ThemeMode
import com.example.dumbphone.ui.theme.MonoBackArrowIcon
import com.example.dumbphone.ui.theme.MonoBrandEmblem
import com.example.dumbphone.ui.theme.MonoButtonShape
import com.example.dumbphone.ui.theme.MonoCardShape
import com.example.dumbphone.ui.theme.MonoCheckIndicator
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoSearchField
import com.example.dumbphone.ui.theme.MonoSelectableCard
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite
import com.example.dumbphone.ui.theme.pressScale

private const val TOTAL_STEPS = 5
private const val MAX_ESSENTIALS = 6

private data class DurationPreset(
    val minutes: Int,
    val title: String,
    val subtitle: String,
)

private val DURATION_PRESETS = listOf(
    DurationPreset(30, "30 min", "Quick sprint"),
    DurationPreset(60, "1 hour", "Standard block"),
    DurationPreset(120, "2 hours", "Deep focus"),
    DurationPreset(240, "4 hours", "Half day"),
)

@Composable
fun OnboardingScreen(
    currentStep: Int,
    permissions: PermissionStatus,
    launcherMode: LauncherMode,
    themeMode: ThemeMode,
    initialUserName: String,
    initialFocusGoal: FocusGoal?,
    initialDefaultDurationMinutes: Int,
    initialEssentials: List<String>,
    installedApps: List<AppInfo>,
    defaultEssentials: List<String>,
    showNotificationRow: Boolean,
    showRestrictedSettingsHint: Boolean,
    onStepChange: (Int) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectLauncherMode: (LauncherMode) -> Unit,
    onSaveProfile: (name: String, goal: FocusGoal?) -> Unit,
    onSaveEssentials: (List<String>) -> Unit,
    onSaveDefaultDuration: (Int) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onComplete: (
        essentials: List<String>,
        userName: String,
        focusGoal: FocusGoal?,
        defaultDurationMinutes: Int,
    ) -> Unit,
    onSkip: () -> Unit,
) {
    val palette = MonoTheme.colors
    val clampedStep = currentStep.coerceIn(0, TOTAL_STEPS - 1)

    var userName by rememberSaveable { mutableStateOf(initialUserName) }
    var selectedGoalName by rememberSaveable { mutableStateOf(initialFocusGoal?.name) }
    var defaultDurationMinutes by rememberSaveable {
        mutableIntStateOf(
            if (initialDefaultDurationMinutes in DURATION_PRESETS.map { it.minutes }) {
                initialDefaultDurationMinutes
            } else {
                60
            },
        )
    }

    LaunchedEffect(initialUserName) {
        if (userName.isEmpty() && initialUserName.isNotEmpty()) {
            userName = initialUserName
        }
    }
    LaunchedEffect(initialFocusGoal) {
        if (selectedGoalName == null && initialFocusGoal != null) {
            selectedGoalName = initialFocusGoal.name
        }
    }
    LaunchedEffect(initialDefaultDurationMinutes) {
        if (initialDefaultDurationMinutes in DURATION_PRESETS.map { it.minutes }) {
            defaultDurationMinutes = initialDefaultDurationMinutes
        }
    }

    val selectedEssentials = remember { mutableStateListOf<String>() }
    var initializedDefaults by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(initialEssentials, defaultEssentials, installedApps) {
        if (!initializedDefaults && installedApps.isNotEmpty()) {
            val seed = initialEssentials.ifEmpty { defaultEssentials }
            selectedEssentials.clear()
            selectedEssentials.addAll(seed.take(MAX_ESSENTIALS))
            initializedDefaults = true
        }
    }

    LaunchedEffect(clampedStep) {
        searchQuery = ""
    }

    fun goToStep(nextStep: Int) {
        onStepChange(nextStep.coerceIn(0, TOTAL_STEPS - 1))
    }

    BackHandler(enabled = clampedStep > 0) {
        goToStep(clampedStep - 1)
    }

    val selectedGoal = selectedGoalName?.let { raw ->
        runCatching { FocusGoal.valueOf(raw) }.getOrNull()
    }

    val progressTarget = (clampedStep + 1).toFloat() / TOTAL_STEPS.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(MonoMotion.DurationCalm, easing = MonoMotion.EaseOut),
        label = "onboardingProgress",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        // Top header: Back control + Step counter + smooth progress bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.CenterStart) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = clampedStep > 0,
                    enter = fadeIn(tween(MonoMotion.DurationQuick)),
                    exit = fadeOut(tween(MonoMotion.DurationQuick)),
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .pressScale(backInteraction, pressedScale = 0.96f)
                            .clip(MonoButtonShape)
                            .clickable(
                                interactionSource = backInteraction,
                                indication = null,
                                onClick = { goToStep(clampedStep - 1) },
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        MonoBackArrowIcon(color = palette.foreground)
                        Text(
                            text = "Back",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.foreground,
                        )
                    }
                }
            }

            Text(
                text = "STEP ${clampedStep + 1} OF $TOTAL_STEPS",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.hairline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.foreground),
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Main step body
        AnimatedContent(
            targetState = clampedStep,
            transitionSpec = { MonoMotion.onboardingStepTransition(forward = targetState >= initialState) },
            modifier = Modifier.weight(1f),
            label = "onboardingStepContent",
        ) { step ->
            when (step) {
                0 -> WelcomeStep(
                    userName = userName,
                    onUserNameChange = { userName = it.take(32) },
                    selectedGoal = selectedGoal,
                    onSelectGoal = { goal ->
                        val nextGoal = if (selectedGoal == goal) null else goal
                        selectedGoalName = nextGoal?.name
                        onSaveProfile(userName.trim(), nextGoal)
                    },
                    onContinue = {
                        onSaveProfile(userName.trim(), selectedGoal)
                        goToStep(1)
                    },
                    onSkip = onSkip,
                )

                1 -> AppearanceAndModeStep(
                    themeMode = themeMode,
                    launcherMode = launcherMode,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectLauncherMode = onSelectLauncherMode,
                    onContinue = { goToStep(2) },
                )

                2 -> PermissionsStep(
                    permissions = permissions,
                    launcherMode = launcherMode,
                    showNotificationRow = showNotificationRow,
                    showRestrictedSettingsHint = showRestrictedSettingsHint,
                    onRequestDefaultHome = onRequestDefaultHome,
                    onRequestUsageAccess = onRequestUsageAccess,
                    onRequestOverlay = onRequestOverlay,
                    onRequestNotifications = onRequestNotifications,
                    onOpenAppInfo = onOpenAppInfo,
                    onContinue = { goToStep(3) },
                )

                3 -> EssentialAppsStep(
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    installedApps = installedApps,
                    selectedPackages = selectedEssentials,
                    onTogglePackage = { pkg ->
                        if (pkg in selectedEssentials) {
                            selectedEssentials.remove(pkg)
                        } else if (selectedEssentials.size < MAX_ESSENTIALS) {
                            selectedEssentials.add(pkg)
                        }
                        onSaveEssentials(selectedEssentials.toList())
                    },
                    onContinue = {
                        onSaveEssentials(selectedEssentials.toList())
                        goToStep(4)
                    },
                )

                else -> RhythmAndSummaryStep(
                    defaultDurationMinutes = defaultDurationMinutes,
                    onSelectDuration = { mins ->
                        defaultDurationMinutes = mins
                        onSaveDefaultDuration(mins)
                    },
                    launcherMode = launcherMode,
                    permissionsReady = permissions.isReadyForLock(launcherMode),
                    essentialsCount = selectedEssentials.size,
                    focusGoal = selectedGoal,
                    userName = userName,
                    onFinish = {
                        onComplete(
                            selectedEssentials.toList(),
                            userName.trim(),
                            selectedGoal,
                            defaultDurationMinutes,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun StepHeader(
    title: String,
    subtitle: String,
) {
    val palette = MonoTheme.colors
    Text(
        text = title,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        color = palette.foreground,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = subtitle,
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = palette.muted,
    )
}

@Composable
private fun WelcomeStep(
    userName: String,
    onUserNameChange: (String) -> Unit,
    selectedGoal: FocusGoal?,
    onSelectGoal: (FocusGoal) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    val palette = MonoTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            MonoBrandEmblem(
                color = palette.foreground,
                mutedColor = palette.muted,
            )
            Spacer(modifier = Modifier.height(16.dp))
            StepHeader(
                title = "Welcome to Dumb Phone",
                subtitle = "A calm, minimalist phone built for focus. Let’s tailor it in a few quick steps.",
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "WHAT SHOULD WE CALL YOU?",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MonoButtonShape)
                    .background(palette.surfaceSubtle, MonoButtonShape)
                    .border(1.dp, palette.hairline, MonoButtonShape)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) {
                if (userName.isEmpty()) {
                    Text(
                        text = "First name (optional)",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = palette.muted,
                    )
                }
                BasicTextField(
                    value = userName,
                    onValueChange = onUserNameChange,
                    singleLine = true,
                    cursorBrush = SolidColor(palette.foreground),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = palette.foreground,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "WHAT BRINGS YOU HERE? (OPTIONAL)",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusGoal.entries.forEach { goal ->
                    val isSelected = selectedGoal == goal
                    MonoSelectableCard(
                        selected = isSelected,
                        onClick = { onSelectGoal(goal) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = goal.title,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = palette.foreground,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = goal.subtitle,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                color = palette.muted,
                            )
                        }
                        MonoCheckIndicator(checked = isSelected)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))
        MonoPrimaryButton(
            text = "Get Started",
            onClick = onContinue,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MonoMutedTextButton(
                text = "Skip setup",
                onClick = onSkip,
            )
        }
    }
}

@Composable
private fun AppearanceAndModeStep(
    themeMode: ThemeMode,
    launcherMode: LauncherMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectLauncherMode: (LauncherMode) -> Unit,
    onContinue: () -> Unit,
) {
    val palette = MonoTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            StepHeader(
                title = "Make it yours",
                subtitle = "Choose your visual theme and how Dumb Phone fits into your daily routine.",
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "APPEARANCE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ThemePreviewCard(
                    mode = ThemeMode.DARK,
                    label = "Dark",
                    selected = themeMode == ThemeMode.DARK,
                    onClick = { onSelectThemeMode(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f),
                )
                ThemePreviewCard(
                    mode = ThemeMode.LIGHT,
                    label = "Light",
                    selected = themeMode == ThemeMode.LIGHT,
                    onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f),
                )
                ThemePreviewCard(
                    mode = ThemeMode.SYSTEM,
                    label = "System",
                    selected = themeMode == ThemeMode.SYSTEM,
                    onClick = { onSelectThemeMode(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = "LAUNCHER MODE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MonoSelectableCard(
                    selected = launcherMode == LauncherMode.ALWAYS_ON,
                    onClick = { onSelectLauncherMode(LauncherMode.ALWAYS_ON) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Always-On Launcher",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = palette.foreground,
                            )
                            MonoPill(
                                text = "Recommended",
                                borderColor = palette.hairline,
                                textColor = palette.muted,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Replaces your home screen 24/7 for a calm, distraction-free phone.",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = palette.muted,
                        )
                    }
                    MonoCheckIndicator(checked = launcherMode == LauncherMode.ALWAYS_ON)
                }

                MonoSelectableCard(
                    selected = launcherMode == LauncherMode.FOCUS_ONLY,
                    onClick = { onSelectLauncherMode(LauncherMode.FOCUS_ONLY) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = "Focus-Only Mode",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            color = palette.foreground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Keep your usual home screen. Locks only during focus timers or schedules and returns automatically.",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = palette.muted,
                        )
                    }
                    MonoCheckIndicator(checked = launcherMode == LauncherMode.FOCUS_ONLY)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))
        MonoPrimaryButton(
            text = "Continue",
            onClick = onContinue,
        )
    }
}

@Composable
private fun ThemePreviewCard(
    mode: ThemeMode,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "themeCardBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.surfaceSubtle else palette.background,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "themeCardBg",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .pressScale(interactionSource)
            .clip(MonoCardShape)
            .background(bgColor, MonoCardShape)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, MonoCardShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .width(42.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(5.dp))
                .border(1.dp, palette.hairline, RoundedCornerShape(5.dp)),
        ) {
            when (mode) {
                ThemeMode.DARK -> {
                    drawRect(color = PureBlack)
                    drawRoundRect(
                        color = PureWhite,
                        topLeft = Offset(size.width * 0.18f, size.height * 0.28f),
                        size = Size(size.width * 0.45f, 2.5.dp.toPx()),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                    drawRoundRect(
                        color = Color(0xFF666666),
                        topLeft = Offset(size.width * 0.18f, size.height * 0.56f),
                        size = Size(size.width * 0.62f, 2.dp.toPx()),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }

                ThemeMode.LIGHT -> {
                    drawRect(color = PureWhite)
                    drawRoundRect(
                        color = PureBlack,
                        topLeft = Offset(size.width * 0.18f, size.height * 0.28f),
                        size = Size(size.width * 0.45f, 2.5.dp.toPx()),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                    drawRoundRect(
                        color = Color(0xFF999999),
                        topLeft = Offset(size.width * 0.18f, size.height * 0.56f),
                        size = Size(size.width * 0.62f, 2.dp.toPx()),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }

                ThemeMode.SYSTEM -> {
                    drawRect(
                        color = PureBlack,
                        size = Size(size.width / 2f, size.height),
                    )
                    drawRect(
                        color = PureWhite,
                        topLeft = Offset(size.width / 2f, 0f),
                        size = Size(size.width / 2f, size.height),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            color = if (selected) palette.foreground else palette.muted,
        )
    }
}

@Composable
private fun PermissionsStep(
    permissions: PermissionStatus,
    launcherMode: LauncherMode,
    showNotificationRow: Boolean,
    showRestrictedSettingsHint: Boolean,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onContinue: () -> Unit,
) {
    val palette = MonoTheme.colors
    var showRestrictedHelp by remember { mutableStateOf(false) }
    val readyForLock = permissions.isReadyForLock(launcherMode)

    val nextMissingAction: Pair<String, () -> Unit>? = when {
        launcherMode == LauncherMode.ALWAYS_ON && !permissions.isDefaultHome ->
            "Grant Default Home App" to onRequestDefaultHome
        !permissions.hasUsageAccess ->
            "Grant Usage Access" to onRequestUsageAccess
        !permissions.hasOverlayPermission ->
            "Allow Display Over Apps" to onRequestOverlay
        else -> null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            StepHeader(
                title = "Enable focus protection",
                subtitle = "Grant these permissions so distracting apps stay blocked while your session is active.",
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionCard(
                    title = "Default Home App",
                    subtitle = if (launcherMode == LauncherMode.ALWAYS_ON) {
                        "Replaces your standard home screen"
                    } else {
                        "Optional in Focus-Only mode"
                    },
                    required = launcherMode == LauncherMode.ALWAYS_ON,
                    granted = permissions.isDefaultHome,
                    onGrant = onRequestDefaultHome,
                )

                PermissionCard(
                    title = "Usage Access",
                    subtitle = "Detects when non-essential apps open during a lock",
                    required = true,
                    granted = permissions.hasUsageAccess,
                    onGrant = onRequestUsageAccess,
                )

                PermissionCard(
                    title = "Display Over Other Apps",
                    subtitle = "Shows the calm lock shield over blocked apps",
                    required = true,
                    granted = permissions.hasOverlayPermission,
                    onGrant = onRequestOverlay,
                )

                if (showNotificationRow) {
                    PermissionCard(
                        title = "Notifications",
                        subtitle = "Displays your remaining focus timer cleanly",
                        required = false,
                        granted = permissions.hasNotificationPermission,
                        onGrant = onRequestNotifications,
                    )
                }
            }

            if (showRestrictedSettingsHint &&
                (!permissions.hasUsageAccess || !permissions.hasOverlayPermission)
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MonoCardShape)
                        .background(palette.surfaceSubtle, MonoCardShape)
                        .border(1.dp, palette.hairline, MonoCardShape)
                        .clickable { showRestrictedHelp = !showRestrictedHelp }
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Usage Access greyed out?",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = palette.foreground,
                        )
                        Text(
                            text = if (showRestrictedHelp) "Hide" else "Show help",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = palette.muted,
                        )
                    }

                    AnimatedVisibility(
                        visible = showRestrictedHelp,
                        enter = MonoMotion.calmExpandVertically(),
                        exit = MonoMotion.calmShrinkVertically(),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "On Android 13+, sideloaded apps need one extra toggle:\n1. Tap Open App Info below\n2. Tap ⋮ (top right) -> Allow restricted settings\n3. Return here and grant Usage Access",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = palette.muted,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            MonoOutlinedButton(
                                text = "Open App Info",
                                onClick = onOpenAppInfo,
                                borderColor = palette.hairline,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (readyForLock || nextMissingAction == null) {
            MonoPrimaryButton(
                text = "Continue",
                onClick = onContinue,
            )
        } else {
            MonoPrimaryButton(
                text = nextMissingAction.first,
                onClick = nextMissingAction.second,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonoMutedTextButton(
                    text = "Set up later",
                    onClick = onContinue,
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    required: Boolean,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    val palette = MonoTheme.colors
    MonoSelectableCard(
        selected = granted,
        onClick = { if (!granted) onGrant() },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = palette.foreground,
                )
                MonoPill(
                    text = if (required) "Required" else "Optional",
                    borderColor = palette.hairline,
                    textColor = palette.muted,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = palette.muted,
            )
        }

        if (granted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonoCheckIndicator(checked = true)
                Text(
                    text = "Done",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = palette.foreground,
                )
            }
        } else {
            MonoPill(
                text = "Grant",
                borderColor = palette.foreground,
                textColor = palette.foreground,
                backgroundColor = palette.background,
            )
        }
    }
}

@Composable
private fun EssentialAppsStep(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    installedApps: List<AppInfo>,
    selectedPackages: List<String>,
    onTogglePackage: (String) -> Unit,
    onContinue: () -> Unit,
) {
    val palette = MonoTheme.colors
    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StepHeader(
            title = "Essential apps",
            subtitle = "Pick up to $MAX_ESSENTIALS apps to keep on your home screen at all times.",
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MonoCardShape)
                .background(palette.surfaceSubtle, MonoCardShape)
                .border(1.dp, palette.hairline, MonoCardShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Dumb Mode OFF",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = palette.foreground,
                    modifier = Modifier.width(102.dp),
                )
                Text(
                    text = "Shown on Home, plus full access to all apps.",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.muted,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Dumb Mode ON",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = palette.foreground,
                    modifier = Modifier.width(102.dp),
                )
                Text(
                    text = "Only these apps stay visible. All others are blocked.",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.muted,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoPill(
                text = "${selectedPackages.size} of $MAX_ESSENTIALS selected",
                borderColor = if (selectedPackages.isNotEmpty()) palette.foreground else palette.hairline,
                textColor = if (selectedPackages.isNotEmpty()) palette.foreground else palette.muted,
            )
            if (selectedPackages.size >= MAX_ESSENTIALS) {
                Text(
                    text = "Limit reached",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.muted,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        MonoSearchField(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = "Search installed apps...",
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            items(
                items = filteredApps,
                key = { it.packageName },
            ) { app ->
                val isSelected = app.packageName in selectedPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clickable { onTogglePackage(app.packageName) }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = app.label,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 16.sp,
                        color = if (isSelected) palette.foreground else palette.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    )
                    MonoCheckIndicator(checked = isSelected)
                }
                MonoHairlineDivider()
            }
            if (filteredApps.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "No matching apps found",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        MonoPrimaryButton(
            text = "Continue",
            onClick = onContinue,
        )
    }
}

@Composable
private fun RhythmAndSummaryStep(
    defaultDurationMinutes: Int,
    onSelectDuration: (Int) -> Unit,
    launcherMode: LauncherMode,
    permissionsReady: Boolean,
    essentialsCount: Int,
    focusGoal: FocusGoal?,
    userName: String,
    onFinish: () -> Unit,
) {
    val palette = MonoTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            val heading = if (userName.isNotBlank()) {
                "Your focus rhythm, ${userName.trim()}"
            } else {
                "Your focus rhythm"
            }
            StepHeader(
                title = heading,
                subtitle = "Choose a default lock timer. You can adjust it anytime before starting a session.",
            )

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "DEFAULT SESSION DURATION",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DURATION_PRESETS.chunked(2).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = defaultDurationMinutes == preset.minutes
                            MonoSelectableCard(
                                selected = selected,
                                onClick = { onSelectDuration(preset.minutes) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.title,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 16.sp,
                                        color = palette.foreground,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = preset.subtitle,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 12.sp,
                                        color = palette.muted,
                                    )
                                }
                                MonoCheckIndicator(checked = selected)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "SETUP SUMMARY",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MonoCardShape)
                    .background(palette.surfaceSubtle, MonoCardShape)
                    .border(1.dp, palette.hairline, MonoCardShape)
                    .padding(16.dp),
            ) {
                SummaryRow(
                    label = "Mode",
                    value = if (launcherMode == LauncherMode.ALWAYS_ON) "Always-On Launcher" else "Focus-Only",
                )
                MonoHairlineDivider()
                SummaryRow(
                    label = "Protection",
                    value = if (permissionsReady) "Ready" else "Finish in Settings",
                )
                MonoHairlineDivider()
                SummaryRow(
                    label = "Essential apps",
                    value = "$essentialsCount selected",
                )
                if (focusGoal != null) {
                    MonoHairlineDivider()
                    SummaryRow(
                        label = "Focus goal",
                        value = focusGoal.title,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))
        MonoPrimaryButton(
            text = "Enter Dumb Phone",
            onClick = onFinish,
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
) {
    val palette = MonoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            color = palette.muted,
        )
        Text(
            text = value,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = palette.foreground,
        )
    }
}
