package com.example.dumbphone.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.data.preferences.LockState
import com.example.dumbphone.data.preferences.ScheduleMath
import com.example.dumbphone.ui.theme.HairlineGray
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MutedGray
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite
import com.example.dumbphone.ui.theme.SoftWhite
import java.time.DayOfWeek

private enum class SettingsListTab { FAVORITES, ESSENTIALS }

@Composable
fun SettingsScreen(
    lockState: LockState,
    is24HourClock: Boolean,
    installedApps: List<AppInfo>,
    permissions: PermissionStatus,
    showNotificationRow: Boolean,
    onUpdateFavorites: (List<String>) -> Unit,
    onUpdateEssentials: (List<String>) -> Unit,
    onUpdateDefaultDuration: (Int) -> Unit,
    onUpdateDoubleTapDim: (Boolean) -> Unit,
    onUpdateSchedule: (enabled: Boolean, startMinutes: Int, endMinutes: Int, daysMask: Int) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onClose: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(SettingsListTab.FAVORITES) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SETTINGS",
                style = MonoTextStyles.SectionTitle.copy(color = PureWhite, fontSize = 14.sp),
            )
            MonoMutedTextButton(
                text = "[ Done ]",
                onClick = onClose,
                textColor = PureWhite,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(text = "DEFAULT DURATION", style = MonoTextStyles.SectionTitle)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(30, 60, 120, 240).forEach { mins ->
                    val selected = lockState.defaultDurationMinutes == mins
                    val label = if (mins < 60) "${mins}m" else "${mins / 60}h"
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, if (selected) PureWhite else HairlineGray, RoundedCornerShape(2.dp))
                            .background(if (selected) PureWhite else PureBlack)
                            .clickable { onUpdateDefaultDuration(mins) }
                            .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = label,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = if (selected) PureBlack else MutedGray,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            MonoHairlineDivider()

            Spacer(modifier = Modifier.height(22.dp))
            Text(text = "DAILY SCHEDULE", style = MonoTextStyles.SectionTitle)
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
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Daily Dumb Phone Schedule",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = PureWhite,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Auto-locks during selected hours & days",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = MutedGray,
                    )
                }
                Text(
                    text = if (lockState.scheduleEnabled) "[ ON ]" else "[ OFF ]",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = if (lockState.scheduleEnabled) PureWhite else MutedGray,
                )
            }

            if (lockState.scheduleEnabled) {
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
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (active) PureWhite else HairlineGray,
                                    RoundedCornerShape(2.dp),
                                )
                                .background(if (active) PureWhite else PureBlack)
                                .clickable {
                                    val nextMask = ScheduleMath.toggleDay(lockState.scheduleDaysMask, day)
                                    onUpdateSchedule(
                                        true,
                                        lockState.scheduleStartMinutes,
                                        lockState.scheduleEndMinutes,
                                        nextMask,
                                    )
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = letters[idx],
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = if (active) PureBlack else MutedGray,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "[ Every day ]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MutedGray,
                        modifier = Modifier
                            .clickable {
                                onUpdateSchedule(
                                    true,
                                    lockState.scheduleStartMinutes,
                                    lockState.scheduleEndMinutes,
                                    ScheduleMath.ALL_DAYS_MASK,
                                )
                            }
                            .padding(vertical = 4.dp),
                    )
                    Text(
                        text = "[ Weekdays ]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MutedGray,
                        modifier = Modifier
                            .clickable {
                                onUpdateSchedule(
                                    true,
                                    lockState.scheduleStartMinutes,
                                    lockState.scheduleEndMinutes,
                                    ScheduleMath.WEEKDAYS_MASK,
                                )
                            }
                            .padding(vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Applies when you tap Done (requires all 3 core permissions).",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = MutedGray,
                )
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
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Double-tap empty space to dim",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = PureWhite,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "AMOLED Quick-Dim blackout overlay; tap anywhere to wake",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        color = MutedGray,
                    )
                }
                Text(
                    text = if (lockState.doubleTapDimEnabled) "[ ON ]" else "[ OFF ]",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = if (lockState.doubleTapDimEnabled) PureWhite else MutedGray,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Today: ${lockState.dailyExitCount} early exits · ${lockState.remainingTempPassesToday}/3 temp passes left (resets 12:00 AM)",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = MutedGray,
            )

            MonoHairlineDivider()
            Spacer(modifier = Modifier.height(22.dp))

            Text(text = "PERMISSION HEALTH", style = MonoTextStyles.SectionTitle)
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

            Spacer(modifier = Modifier.height(14.dp))
            MonoOutlinedButton(
                text = "[ Switch Default Launcher ]",
                borderColor = HairlineGray,
                textColor = SoftWhite,
                onClick = onRequestDefaultHome,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "APPS CONFIGURATION", style = MonoTextStyles.SectionTitle)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsTabChip(
                    label = "Favorites (${lockState.favoritePackages.size}/8)",
                    selected = activeTab == SettingsListTab.FAVORITES,
                    onClick = { activeTab = SettingsListTab.FAVORITES },
                    modifier = Modifier.weight(1f),
                )
                SettingsTabChip(
                    label = "Essentials (${lockState.essentialPackages.size}/6)",
                    selected = activeTab == SettingsListTab.ESSENTIALS,
                    onClick = { activeTab = SettingsListTab.ESSENTIALS },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineGray, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Filter apps...",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = MutedGray,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    cursorBrush = SolidColor(PureWhite),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = PureWhite,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            filteredApps.forEach { app ->
                val currentList = if (activeTab == SettingsListTab.FAVORITES) {
                    lockState.favoritePackages
                } else {
                    lockState.essentialPackages
                }
                val maxCount = if (activeTab == SettingsListTab.FAVORITES) 8 else 6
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
                            if (activeTab == SettingsListTab.FAVORITES) {
                                onUpdateFavorites(updated)
                            } else {
                                onUpdateEssentials(updated)
                            }
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = app.label,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 16.sp,
                        color = if (isSelected) PureWhite else SoftWhite,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (isSelected) "[ SELECTED ]" else "[ + ]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = if (isSelected) PureWhite else MutedGray,
                    )
                }
                MonoHairlineDivider()
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ScheduleTimeRow(
    label: String,
    timeText: String,
    onMinus15: () -> Unit,
    onPlus15: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HairlineGray, RoundedCornerShape(2.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(text = label, style = MonoTextStyles.SectionTitle)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeText,
                fontFamily = FontFamily.Monospace,
                fontSize = 18.sp,
                color = PureWhite,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "[ -15m ]",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = PureWhite,
                modifier = Modifier.clickable(onClick = onMinus15).padding(4.dp),
            )
            Text(
                text = "[ +15m ]",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = PureWhite,
                modifier = Modifier.clickable(onClick = onPlus15).padding(4.dp),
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
            color = PureWhite,
        )
        Text(
            text = if (granted) "[ OK ]" else "[ GRANT ]",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = if (granted) MutedGray else PureWhite,
        )
    }
}

@Composable
private fun SettingsTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .border(1.dp, if (selected) PureWhite else HairlineGray, RoundedCornerShape(2.dp))
            .background(PureBlack)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = if (selected) PureWhite else MutedGray,
        )
    }
}
