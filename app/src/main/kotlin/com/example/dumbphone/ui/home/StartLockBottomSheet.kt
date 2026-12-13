package com.example.dumbphone.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.ui.theme.AlertRed
import com.example.dumbphone.ui.theme.HairlineGray
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MutedGray
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite
import com.example.dumbphone.ui.theme.SoftWhite
import java.util.Locale

private val PRESET_MINUTES = listOf(30, 60, 120, 240)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartLockBottomSheet(
    defaultDurationMinutes: Int,
    nextExitCost: Int,
    essentialApps: List<AppInfo>,
    permissions: PermissionStatus,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onConfirmLock: (durationMinutes: Int) -> Unit,
    onDismiss: () -> Unit,
) {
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureBlack,
        contentColor = PureWhite,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HairlineGray)
                .background(PureBlack)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            Text(
                text = "ENTER DUMB PHONE MODE",
                style = MonoTextStyles.SectionTitle.copy(color = PureWhite),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Only Essential Apps remain accessible until the timer ends. Early exit costs $nextExitCost ${if (nextExitCost == 1) "ad" else "ads"} today.",
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                color = MutedGray,
            )

            Spacer(modifier = Modifier.height(18.dp))
            Text(text = "DURATION", style = MonoTextStyles.SectionTitle)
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

            if (isCustomSelected) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HairlineGray, RoundedCornerShape(2.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeStepper(
                        label = "HOURS",
                        value = customHours,
                        onDecrement = { customHours = (customHours - 1).coerceAtLeast(0) },
                        onIncrement = { customHours = (customHours + 1).coerceAtMost(23) },
                    )
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", customHours, customMinutes),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 24.sp,
                        color = PureWhite,
                    )
                    TimeStepper(
                        label = "MINS",
                        value = customMinutes,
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
                color = SoftWhite,
            )

            if (!permissions.allCoreGranted) {
                Spacer(modifier = Modifier.height(16.dp))
                MonoHairlineDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Grant all 3 required permissions to lock:",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    color = AlertRed,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (!permissions.isDefaultHome) {
                    MissingPermissionLink("Set as Default Home App", onRequestDefaultHome)
                }
                if (!permissions.hasUsageAccess) {
                    MissingPermissionLink("Grant Usage Access", onRequestUsageAccess)
                }
                if (!permissions.hasOverlayPermission) {
                    MissingPermissionLink("Allow Display Over Other Apps", onRequestOverlay)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            MonoPrimaryButton(
                text = "[ LOCK NOW ]",
                enabled = permissions.allCoreGranted,
                onClick = { onConfirmLock(effectiveMinutes) },
            )
            Spacer(modifier = Modifier.height(8.dp))
            MonoOutlinedButton(
                text = "Cancel",
                borderColor = HairlineGray,
                textColor = MutedGray,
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
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .border(1.dp, if (selected) PureWhite else HairlineGray, RoundedCornerShape(2.dp))
            .background(if (selected) PureWhite else PureBlack)
            .clickable(onClick = onClick)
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

@Composable
private fun TimeStepper(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MonoTextStyles.SectionTitle)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "[ - ]",
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                color = PureWhite,
                modifier = Modifier.clickable(onClick = onDecrement).padding(4.dp),
            )
            Text(
                text = "[ + ]",
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                color = PureWhite,
                modifier = Modifier.clickable(onClick = onIncrement).padding(4.dp),
            )
        }
    }
}

@Composable
private fun MissingPermissionLink(
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            color = PureWhite,
        )
        Text(
            text = "[ GRANT ]",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = PureWhite,
        )
    }
}
