package com.example.dumbphone.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.pressScale

@Composable
fun HomeScreen(
    clockText: String,
    dateText: String,
    greetingText: String,
    nextExitCost: Int,
    scheduleSummary: String?,
    essentialApps: List<AppInfo>,
    doubleTapDimEnabled: Boolean,
    isQuickDimActive: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onExitLauncher: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStartLockSheet: () -> Unit,
    onToggleQuickDim: (Boolean) -> Unit,
) {
    val palette = MonoTheme.colors
    var cumulativeDragY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { cumulativeDragY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        cumulativeDragY += dragAmount
                        if (cumulativeDragY < -90f) {
                            cumulativeDragY = 0f
                            onOpenDrawer()
                        }
                    },
                )
            }
            .pointerInput(doubleTapDimEnabled) {
                if (doubleTapDimEnabled) {
                    detectTapGestures(
                        onDoubleTap = { onToggleQuickDim(true) },
                    )
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top: Greeting, Clock, Date, and Next Early Exit Toll Pill
            Column {
                if (greetingText.isNotBlank()) {
                    Text(
                        text = greetingText,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = clockText,
                    style = MonoTextStyles.ClockLarge.copy(color = palette.foreground),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dateText,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    color = palette.muted,
                )
                Spacer(modifier = Modifier.height(14.dp))
                val adWord = if (nextExitCost == 1) "ad" else "ads"
                MonoPill(
                    text = "Next early exit cost: $nextExitCost $adWord",
                    borderColor = palette.hairline,
                    textColor = palette.muted,
                )
                if (scheduleSummary != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Schedule: $scheduleSummary",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = palette.muted,
                    )
                }
            }

            // Center: Plain-text Essential Apps (always shown; Apps drawer available while unlocked)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (essentialApps.isEmpty()) {
                    Text(
                        text = "No essential apps selected yet.",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 16.sp,
                        color = palette.muted,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Open Settings to choose apps for Home and Dumb Phone Mode, or tap Apps to view all apps.",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        color = palette.muted,
                    )
                } else {
                    Text(
                        text = "ESSENTIAL APPS",
                        style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    essentialApps.forEach { app ->
                        val interactionSource = remember { MutableInteractionSource() }
                        Text(
                            text = app.label,
                            style = MonoTextStyles.FavoriteApp.copy(color = palette.foreground),
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(interactionSource, pressedScale = 0.98f)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onLaunchApp(app.packageName) },
                                )
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            }

            // Bottom: Lock Mode CTA + Apps / Exit / Settings triggers
            Column {
                MonoPrimaryButton(
                    text = "Enter Dumb Phone Mode",
                    onClick = onOpenStartLockSheet,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoMutedTextButton(
                        text = "Apps",
                        onClick = onOpenDrawer,
                        textColor = palette.foreground,
                    )
                    MonoMutedTextButton(
                        text = "Exit",
                        onClick = onExitLauncher,
                        textColor = palette.muted,
                    )
                    MonoMutedTextButton(
                        text = "Settings",
                        onClick = onOpenSettings,
                        textColor = palette.muted,
                    )
                }
            }
        }

        // Zero-permission AMOLED Quick-Dim overlay (always pure black even in Light Mode)
        AnimatedVisibility(
            visible = isQuickDimActive,
            enter = fadeIn(tween(MonoMotion.DurationCalm, easing = MonoMotion.EaseOut)),
            exit = fadeOut(tween(MonoMotion.DurationQuick, easing = MonoMotion.EaseOut)),
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .background(PureBlack)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onToggleQuickDim(false) },
                        )
                    }
                    .padding(bottom = 36.dp),
            ) {
                Text(
                    text = "Tap to wake",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color(0xFF222222),
                )
            }
        }
    }
}
