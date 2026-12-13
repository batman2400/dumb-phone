package com.example.dumbphone.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.ui.theme.HairlineGray
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MutedGray
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite

@Composable
fun HomeScreen(
    clockText: String,
    dateText: String,
    nextExitCost: Int,
    scheduleSummary: String?,
    favoriteApps: List<AppInfo>,
    doubleTapDimEnabled: Boolean,
    isQuickDimActive: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStartLockSheet: () -> Unit,
    onToggleQuickDim: (Boolean) -> Unit,
) {
    var cumulativeDragY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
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
            // Top: Clock, Date, and Next Early Exit Toll Pill
            Column {
                Text(
                    text = clockText,
                    style = MonoTextStyles.ClockLarge,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dateText,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    color = MutedGray,
                )
                Spacer(modifier = Modifier.height(14.dp))
                val adWord = if (nextExitCost == 1) "ad" else "ads"
                MonoPill(
                    text = "Next early exit cost: $nextExitCost $adWord",
                    borderColor = HairlineGray,
                    textColor = MutedGray,
                )
                if (scheduleSummary != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Schedule: $scheduleSummary",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = MutedGray,
                    )
                }
            }

            // Center: Plain-text pinned favorite apps (zero icons)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (favoriteApps.isEmpty()) {
                    Text(
                        text = "No pinned favorites yet.",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 16.sp,
                        color = MutedGray,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap Settings below to choose apps, or swipe up for all apps.",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        color = MutedGray,
                    )
                } else {
                    favoriteApps.forEach { app ->
                        Text(
                            text = app.label,
                            style = MonoTextStyles.FavoriteApp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onLaunchApp(app.packageName) }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            }

            // Bottom: Lock Mode CTA + Apps / Settings triggers
            Column {
                MonoPrimaryButton(
                    text = "[ ENTER DUMB PHONE MODE ]",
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
                        textColor = PureWhite,
                    )
                    MonoMutedTextButton(
                        text = "Settings",
                        onClick = onOpenSettings,
                        textColor = MutedGray,
                    )
                }
            }
        }

        // Zero-permission AMOLED Quick-Dim overlay
        if (isQuickDimActive) {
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
                    color = HairlineGray,
                )
            }
        }
    }
}
