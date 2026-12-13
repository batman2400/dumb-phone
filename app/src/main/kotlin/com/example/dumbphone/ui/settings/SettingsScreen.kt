package com.example.dumbphone.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.BuildConfig
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.data.preferences.FocusGoal
import com.example.dumbphone.data.preferences.LauncherMode
import com.example.dumbphone.data.preferences.LockState
import com.example.dumbphone.data.preferences.ScheduleMath
import com.example.dumbphone.data.preferences.ThemeMode
import com.example.dumbphone.ui.theme.MonoButtonShape
import com.example.dumbphone.ui.theme.MonoCardShape
import com.example.dumbphone.ui.theme.MonoCheckIndicator
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoPillShape
import com.example.dumbphone.ui.theme.MonoSearchField
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.MonoTogglePill
import com.example.dumbphone.ui.theme.pressScale
import java.time.DayOfWeek

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    lockState: LockState,
    is24HourClock: Boolean,
    installedApps: List<AppInfo>,
    permissions: PermissionStatus,
    showNotificationRow: Boolean,
    showRestrictedSettingsHint: Boolean,
    showAdPrivacyOptions: Boolean,
    privacyPolicyUrl: String,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectLauncherMode: (LauncherMode) -> Unit,
    onUpdateUserProfile: (String, FocusGoal?) -> Unit,
    onRestartOnboarding: () -> Unit,
    onUpdateEssentials: (List<String>) -> Unit,
    onUpdateDefaultDuration: (Int) -> Unit,
    onUpdateDoubleTapDim: (Boolean) -> Unit,
    onUpdateSchedule: (enabled: Boolean, startMinutes: Int, endMinutes: Int, daysMask: Int) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenAdPrivacyOptions: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = MonoTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var nameDraft by remember(lockState.userName) { mutableStateOf(lockState.userName) }
    var showPrivacySummary by remember { mutableStateOf(false) }

    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SETTINGS",
                style = MonoTextStyles.SectionTitle.copy(color = palette.foreground, fontSize = 14.sp),
            )
            MonoMutedTextButton(
                text = "Done",
                onClick = onClose,
                textColor = palette.foreground,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "PROFILE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MonoButtonShape)
                    .background(palette.surfaceSubtle, MonoButtonShape)
                    .border(1.dp, palette.hairline, MonoButtonShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (nameDraft.isEmpty()) {
                    Text(
                        text = "Your name (optional)",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                }
                BasicTextField(
                    value = nameDraft,
                    onValueChange = { updated ->
                        val capped = updated.take(32)
                        nameDraft = capped
                        onUpdateUserProfile(capped, lockState.focusGoal)
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(palette.foreground),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = palette.foreground,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FocusGoal.entries.forEach { goal ->
                    val selected = lockState.focusGoal == goal
                    MonoPill(
                        text = goal.title,
                        borderColor = if (selected) palette.foreground else palette.hairline,
                        textColor = if (selected) palette.background else palette.muted,
                        backgroundColor = if (selected) palette.foreground else palette.surfaceSubtle,
                        onClick = {
                            val nextGoal = if (selected) null else goal
                            onUpdateUserProfile(nameDraft, nextGoal)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            MonoHairlineDivider()
            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "APPEARANCE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ThemeMode.DARK to "Dark",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.SYSTEM to "System",
                ).forEach { (mode, label) ->
                    val selected = lockState.themeMode == mode
                    SettingsTabChip(
                        label = label,
                        selected = selected,
                        invertedSelection = true,
                        onClick = { onSelectThemeMode(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            MonoHairlineDivider()
            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "LAUNCHER MODE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsTabChip(
                    label = "Always-On",
                    selected = lockState.launcherMode == LauncherMode.ALWAYS_ON,
                    invertedSelection = true,
                    onClick = { onSelectLauncherMode(LauncherMode.ALWAYS_ON) },
                    modifier = Modifier.weight(1f),
                )
                SettingsTabChip(
                    label = "Focus-Only",
                    selected = lockState.launcherMode == LauncherMode.FOCUS_ONLY,
                    invertedSelection = true,
                    onClick = { onSelectLauncherMode(LauncherMode.FOCUS_ONLY) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val modeDesc = if (lockState.launcherMode == LauncherMode.FOCUS_ONLY) {
                "Focus-Only: auto-returns to your regular phone launcher when timers or schedules end."
            } else {
                "Always-On: stays as your minimalist home launcher even after timers end."
            }
            Text(
                text = modeDesc,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = palette.muted,
            )

            Spacer(modifier = Modifier.height(22.dp))
            MonoHairlineDivider()
            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "DEFAULT DURATION",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(30, 60, 120, 240).forEach { mins ->
                    val selected = lockState.defaultDurationMinutes == mins
                    val label = if (mins < 60) "${mins}m" else "${mins / 60}h"
                    SettingsTabChip(
                        label = label,
                        selected = selected,
                        invertedSelection = true,
                        onClick = { onUpdateDefaultDuration(mins) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            MonoHairlineDivider()

            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "DAILY SCHEDULE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onUpdateSchedule(
                            !lockState.scheduleEnabled,
                            lockState.scheduleStartMinutes,
                            lockState.scheduleEndMinutes,
                            lockState.scheduleDaysMask,
                        )
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Text(
                        text = "Daily Dumb Phone Schedule",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = palette.foreground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Auto-locks during selected hours & days",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = palette.muted,
                    )
                }
                MonoTogglePill(checked = lockState.scheduleEnabled)
            }

            AnimatedVisibility(
                visible = lockState.scheduleEnabled,
                enter = MonoMotion.calmExpandVertically(),
                exit = MonoMotion.calmShrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    ScheduleTimeRow(
                        label = "START",
                        timeText = ScheduleMath.formatMinutesOfDay(lockState.scheduleStartMinutes, is24HourClock),
                        onMinus15 = {
                            val next = (lockState.scheduleStartMinutes - 15 + 1440) % 1440
                            onUpdateSchedule(true, next, lockState.scheduleEndMinutes, lockState.scheduleDaysMask)
                        },
                        onPlus15 = {
                            val next = (lockState.scheduleStartMinutes + 15) % 1440
                            onUpdateSchedule(true, next, lockState.scheduleEndMinutes, lockState.scheduleDaysMask)
                        },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val isOvernight = lockState.scheduleEndMinutes < lockState.scheduleStartMinutes
                    ScheduleTimeRow(
                        label = if (isOvernight) "END (NEXT DAY)" else "END",
                        timeText = ScheduleMath.formatMinutesOfDay(lockState.scheduleEndMinutes, is24HourClock),
                        onMinus15 = {
                            val next = (lockState.scheduleEndMinutes - 15 + 1440) % 1440
                            onUpdateSchedule(true, lockState.scheduleStartMinutes, next, lockState.scheduleDaysMask)
                        },
                        onPlus15 = {
                            val next = (lockState.scheduleEndMinutes + 15) % 1440
                            onUpdateSchedule(true, lockState.scheduleStartMinutes, next, lockState.scheduleDaysMask)
                        },
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val letters = listOf("M", "T", "W", "T", "F", "S", "S")
                        DayOfWeek.entries.forEachIndexed { idx, day ->
                            val active = ScheduleMath.isDayEnabled(lockState.scheduleDaysMask, day)
                            DayChip(
                                letter = letters[idx],
                                active = active,
                                onClick = {
                                    val nextMask = ScheduleMath.toggleDay(lockState.scheduleDaysMask, day)
                                    onUpdateSchedule(
                                        true,
                                        lockState.scheduleStartMinutes,
                                        lockState.scheduleEndMinutes,
                                        nextMask,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonoPill(
                            text = "Every day",
                            borderColor = palette.hairline,
                            textColor = palette.muted,
                            onClick = {
                                onUpdateSchedule(
                                    true,
                                    lockState.scheduleStartMinutes,
                                    lockState.scheduleEndMinutes,
                                    ScheduleMath.ALL_DAYS_MASK,
                                )
                            },
                        )
                        MonoPill(
                            text = "Weekdays",
                            borderColor = palette.hairline,
                            textColor = palette.muted,
                            onClick = {
                                onUpdateSchedule(
                                    true,
                                    lockState.scheduleStartMinutes,
                                    lockState.scheduleEndMinutes,
                                    ScheduleMath.WEEKDAYS_MASK,
                                )
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Applies when you tap Done (requires required permissions).",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = palette.muted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            MonoHairlineDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateDoubleTapDim(!lockState.doubleTapDimEnabled) }
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Text(
                        text = "Double-tap empty space to dim",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = palette.foreground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "AMOLED Quick-Dim blackout overlay; tap anywhere to wake",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = palette.muted,
                    )
                }
                MonoTogglePill(checked = lockState.doubleTapDimEnabled)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Today: ${lockState.dailyExitCount} early exits · ${lockState.remainingTempPassesToday}/3 temp passes left (resets 12:00 AM)",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = palette.muted,
            )

            Spacer(modifier = Modifier.height(12.dp))
            MonoHairlineDivider()
            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "PERMISSION HEALTH",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(8.dp))
            SettingsPermissionRow("Default Home App", permissions.isDefaultHome, onRequestDefaultHome)
            MonoHairlineDivider()
            SettingsPermissionRow("Usage Access", permissions.hasUsageAccess, onRequestUsageAccess)
            MonoHairlineDivider()
            SettingsPermissionRow("Display Over Other Apps", permissions.hasOverlayPermission, onRequestOverlay)
            if (showNotificationRow) {
                MonoHairlineDivider()
                SettingsPermissionRow("Notifications", permissions.hasNotificationPermission, onRequestNotifications)
            }

            if (showRestrictedSettingsHint &&
                (!permissions.hasUsageAccess || !permissions.hasOverlayPermission)
            ) {
                MonoHairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAppInfo)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Permission greyed out? Open App Info -> ⋮ -> Allow restricted settings",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = palette.muted,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    MonoPill(
                        text = "App Info",
                        borderColor = palette.hairline,
                        textColor = palette.foreground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            MonoOutlinedButton(
                text = "Switch Default Launcher",
                borderColor = palette.hairline,
                textColor = palette.secondary,
                onClick = onRequestDefaultHome,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MonoOutlinedButton(
                text = "Re-run Setup Guide",
                borderColor = palette.hairline,
                textColor = palette.muted,
                onClick = onRestartOnboarding,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ESSENTIAL APPS",
                    style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
                )
                MonoPill(
                    text = "${lockState.essentialPackages.size}/6",
                    borderColor = if (lockState.essentialPackages.isNotEmpty()) palette.foreground else palette.hairline,
                    textColor = if (lockState.essentialPackages.isNotEmpty()) palette.foreground else palette.muted,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Always shown on Home. Only these stay accessible when Dumb Phone Mode is on.",
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = palette.muted,
            )

            Spacer(modifier = Modifier.height(10.dp))
            MonoSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Filter apps...",
            )

            Spacer(modifier = Modifier.height(8.dp))

            val currentList = lockState.essentialPackages
            val maxCount = 6
            filteredApps.forEach { app ->
                val isSelected = app.packageName in currentList

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val updated = if (isSelected) {
                                currentList - app.packageName
                            } else if (currentList.size < maxCount) {
                                currentList + app.packageName
                            } else {
                                currentList
                            }
                            onUpdateEssentials(updated)
                        }
                        .padding(vertical = 12.dp),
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

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "PRIVACY & ABOUT",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MonoOutlinedButton(
                text = "Privacy Policy",
                borderColor = palette.hairline,
                textColor = palette.secondary,
                onClick = {
                    if (privacyPolicyUrl.isNotBlank()) {
                        onOpenPrivacyPolicy()
                    } else {
                        showPrivacySummary = !showPrivacySummary
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(
                visible = showPrivacySummary,
                enter = MonoMotion.calmExpandVertically(),
                exit = MonoMotion.calmShrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(MonoCardShape)
                        .background(palette.surfaceSubtle, MonoCardShape)
                        .border(1.dp, palette.hairline, MonoCardShape)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "App usage monitoring, Essential Apps, schedules, and profile preferences stay strictly on your device and are never uploaded. Google AdMob serves optional rewarded ads for early unlocks.",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.secondary,
                    )
                }
            }
            if (showAdPrivacyOptions) {
                Spacer(modifier = Modifier.height(10.dp))
                MonoOutlinedButton(
                    text = "Ad Privacy Settings",
                    borderColor = palette.hairline,
                    textColor = palette.secondary,
                    onClick = onOpenAdPrivacyOptions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Dumb Phone v${BuildConfig.VERSION_NAME}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = palette.muted,
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DayChip(
    letter: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (active) palette.foreground else palette.background,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "dayBg",
    )
    val border by animateColorAsState(
        targetValue = if (active) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "dayBorder",
    )
    val fg by animateColorAsState(
        targetValue = if (active) palette.background else palette.muted,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "dayFg",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.95f)
            .clip(MonoPillShape)
            .background(bg, MonoPillShape)
            .border(1.dp, border, MonoPillShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = letter,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = fg,
        )
    }
}

@Composable
private fun ScheduleTimeRow(
    label: String,
    timeText: String,
    onMinus15: () -> Unit,
    onPlus15: () -> Unit,
) {
    val palette = MonoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MonoCardShape)
            .background(palette.surfaceSubtle, MonoCardShape)
            .border(1.dp, palette.hairline, MonoCardShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = label,
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeText,
                fontFamily = FontFamily.Monospace,
                fontSize = 18.sp,
                color = palette.foreground,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MonoPill(
                text = "−15m",
                borderColor = palette.hairline,
                textColor = palette.foreground,
                backgroundColor = palette.background,
                onClick = onMinus15,
            )
            MonoPill(
                text = "+15m",
                borderColor = palette.hairline,
                textColor = palette.foreground,
                backgroundColor = palette.background,
                onClick = onPlus15,
            )
        }
    }
}

@Composable
private fun SettingsPermissionRow(
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val palette = MonoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontSize = 14.sp,
            color = palette.foreground,
        )
        if (granted) {
            MonoCheckIndicator(checked = true)
        } else {
            MonoPill(
                text = "Grant",
                borderColor = palette.foreground,
                textColor = palette.foreground,
            )
        }
    }
}

@Composable
private fun SettingsTabChip(
    label: String,
    selected: Boolean,
    invertedSelection: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val targetBg = if (selected && invertedSelection) palette.foreground else palette.background
    val targetFg = when {
        selected && invertedSelection -> palette.background
        selected -> palette.foreground
        else -> palette.muted
    }
    val targetBorder = if (selected) palette.foreground else palette.hairline

    val bg by animateColorAsState(targetBg, tween(MonoMotion.DurationQuick), label = "tabBg")
    val fg by animateColorAsState(targetFg, tween(MonoMotion.DurationQuick), label = "tabFg")
    val border by animateColorAsState(targetBorder, tween(MonoMotion.DurationQuick), label = "tabBorder")

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interactionSource)
            .clip(MonoButtonShape)
            .background(bg, MonoButtonShape)
            .border(1.dp, border, MonoButtonShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            fontSize = 13.sp,
            color = fg,
        )
    }
}
