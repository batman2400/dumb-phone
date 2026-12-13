package com.example.dumbphone.ui.home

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.data.preferences.LauncherMode
import com.example.dumbphone.ui.theme.MonoButtonShape
import com.example.dumbphone.ui.theme.MonoCardShape
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoPillShape
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.pressScale
import java.util.Locale

private val PRESET_MINUTES = listOf(30, 60, 120, 240)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartLockBottomSheet(
    defaultDurationMinutes: Int,
    nextExitCost: Int,
    launcherMode: LauncherMode,
    essentialApps: List<AppInfo>,
    permissions: PermissionStatus,
    showRestrictedSettingsHint: Boolean,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onConfirmLock: (durationMinutes: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = MonoTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isCustomSelected by remember {
        mutableStateOf(defaultDurationMinutes !in PRESET_MINUTES)
    }
    var selectedPresetMinutes by remember {
        mutableIntStateOf(if (defaultDurationMinutes in PRESET_MINUTES) defaultDurationMinutes else 60)
    }
    var customHours by remember {
        mutableIntStateOf((defaultDurationMinutes / 60).coerceIn(0, 23))
    }
    var customMinutes by remember {
        mutableIntStateOf((defaultDurationMinutes % 60).coerceIn(0, 59))
    }

    val effectiveMinutes = if (isCustomSelected) {
        (customHours * 60 + customMinutes).coerceAtLeast(1)
    } else {
        selectedPresetMinutes
    }
    val readyForLock = permissions.isReadyForLock(launcherMode)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        contentColor = palette.foreground,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    palette.hairline,
                    RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                )
                .background(palette.background)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            Text(
                text = "ENTER DUMB PHONE MODE",
                style = MonoTextStyles.SectionTitle.copy(color = palette.foreground),
            )
            Spacer(modifier = Modifier.height(6.dp))
            val modeLine = if (launcherMode == LauncherMode.FOCUS_ONLY) {
                "Focus-Only: returns to your regular launcher when timer ends. Early exit costs $nextExitCost ${if (nextExitCost == 1) "ad" else "ads"}."
            } else {
                "Only Essential Apps remain accessible until the timer ends. Early exit costs $nextExitCost ${if (nextExitCost == 1) "ad" else "ads"} today."
            }
            Text(
                text = modeLine,
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.muted,
            )

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "DURATION",
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PRESET_MINUTES.forEach { mins ->
                    val label = if (mins < 60) "${mins}m" else "${mins / 60}h"
                    val selected = !isCustomSelected && selectedPresetMinutes == mins
                    DurationChip(
                        label = label,
                        selected = selected,
                        onClick = {
                            isCustomSelected = false
                            selectedPresetMinutes = mins
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                DurationChip(
                    label = "Custom",
                    selected = isCustomSelected,
                    onClick = { isCustomSelected = true },
                    modifier = Modifier.weight(1.2f),
                )
            }

            AnimatedVisibility(
                visible = isCustomSelected,
                enter = MonoMotion.calmExpandVertically(),
                exit = MonoMotion.calmShrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MonoCardShape)
                            .background(palette.surfaceSubtle, MonoCardShape)
                            .border(1.dp, palette.hairline, MonoCardShape)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TimeStepper(
                            label = "HOURS",
                            onDecrement = { customHours = (customHours - 1).coerceAtLeast(0) },
                            onIncrement = { customHours = (customHours + 1).coerceAtMost(23) },
                        )
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", customHours, customMinutes),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 24.sp,
                            color = palette.foreground,
                        )
                        TimeStepper(
                            label = "MINS",
                            onDecrement = {
                                val next = customMinutes - 5
                                customMinutes = if (next < 0) 55 else next
                            },
                            onIncrement = {
                                val next = customMinutes + 5
                                customMinutes = if (next >= 60) 0 else next
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            val essentialsLabel = if (essentialApps.isEmpty()) {
                "Emergency / Default Phone only"
            } else {
                essentialApps.joinToString(", ") { it.label }
            }
            Text(
                text = "Essentials allowed: $essentialsLabel",
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                color = palette.secondary,
            )

            AnimatedVisibility(
                visible = !readyForLock,
                enter = MonoMotion.calmExpandVertically(),
                exit = MonoMotion.calmShrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    MonoHairlineDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Grant required permissions to lock:",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        color = palette.alert,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (launcherMode == LauncherMode.ALWAYS_ON && !permissions.isDefaultHome) {
                        MissingPermissionLink("Set as Default Home App", onRequestDefaultHome)
                    }
                    if (!permissions.hasUsageAccess) {
                        MissingPermissionLink("Grant Usage Access", onRequestUsageAccess)
                    }
                    if (!permissions.hasOverlayPermission) {
                        MissingPermissionLink("Allow Display Over Other Apps", onRequestOverlay)
                    }
                    if (showRestrictedSettingsHint && !permissions.hasUsageAccess) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenAppInfo)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Greyed out? Open App Info -> ⋮ -> Allow restricted settings",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 11.sp,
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
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            MonoPrimaryButton(
                text = "Lock Now",
                enabled = readyForLock,
                onClick = { onConfirmLock(effectiveMinutes) },
            )
            Spacer(modifier = Modifier.height(8.dp))
            MonoOutlinedButton(
                text = "Cancel",
                borderColor = palette.hairline,
                textColor = palette.muted,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DurationChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) palette.foreground else palette.background,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "durationBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "durationBorder",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) palette.background else palette.muted,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "durationFg",
    )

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
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            fontSize = 13.sp,
            color = fg,
        )
    }
}

@Composable
private fun TimeStepper(
    label: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val palette = MonoTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepperButton(symbol = "−", onClick = onDecrement)
            StepperButton(symbol = "+", onClick = onIncrement)
        }
    }
}

@Composable
private fun StepperButton(
    symbol: String,
    onClick: () -> Unit,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(MonoPillShape)
            .background(palette.background, MonoPillShape)
            .border(1.dp, palette.hairline, MonoPillShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = symbol,
            fontFamily = FontFamily.Monospace,
            fontSize = 15.sp,
            color = palette.foreground,
        )
    }
}

@Composable
private fun MissingPermissionLink(
    label: String,
    onClick: () -> Unit,
) {
    val palette = MonoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            color = palette.foreground,
        )
        MonoPill(
            text = "Grant",
            borderColor = palette.foreground,
            textColor = palette.foreground,
        )
    }
}
