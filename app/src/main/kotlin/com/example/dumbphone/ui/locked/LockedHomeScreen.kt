package com.example.dumbphone.ui.locked

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.preferences.FocusGoal
import com.example.dumbphone.data.preferences.LockTimerMath
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.pressScale

@Composable
fun LockedHomeScreen(
    clockText: String,
    remainingMs: Long,
    focusGoal: FocusGoal?,
    essentialApps: List<AppInfo>,
    hasEssentialDialer: Boolean,
    activeTempPassApp: AppInfo?,
    tempPassRemainingMs: Long,
    hasFreeTempPass: Boolean,
    remainingTempPassesToday: Int,
    canRequestTempPass: Boolean,
    onLaunchApp: (String) -> Unit,
    onLaunchEmergencyDialer: () -> Unit,
    onRequestTempPass: () -> Unit,
    onRequestEarlyExit: () -> Unit,
) {
    val palette = MonoTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "lockBreath")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = MonoMotion.EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "lockDotAlpha",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top: Calm breathing indicator + Live countdown + clock + active 5m pass pill
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(palette.foreground),
                )
                Text(
                    text = if (focusGoal != null) {
                        "DUMB PHONE MODE · ${focusGoal.title.uppercase()}"
                    } else {
                        "DUMB PHONE MODE"
                    },
                    style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = LockTimerMath.formatCountdownHms(remainingMs),
                style = MonoTextStyles.CountdownLarge.copy(color = palette.foreground),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "remaining · $clockText",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = palette.muted,
            )
            AnimatedVisibility(
                visible = activeTempPassApp != null && tempPassRemainingMs > 0L,
                enter = MonoMotion.calmExpandVertically(),
                exit = MonoMotion.calmShrinkVertically(),
            ) {
                if (activeTempPassApp != null) {
                    Column {
                        Spacer(modifier = Modifier.height(14.dp))
                        val passTimer = LockTimerMath.formatMinutesSeconds(
                            ((tempPassRemainingMs + 999L) / 1_000L).toInt(),
                        )
                        MonoPill(
                            text = "5m pass active: ${activeTempPassApp.label} · $passTimer",
                            borderColor = palette.foreground,
                            textColor = palette.foreground,
                            onClick = { onLaunchApp(activeTempPassApp.packageName) },
                        )
                    }
                }
            }
        }

        // Center: Essential Apps only (plain text, zero icons)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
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
                        .padding(vertical = 12.dp),
                )
            }
            if (!hasEssentialDialer) {
                val dialInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "Phone",
                    style = MonoTextStyles.FavoriteApp.copy(color = palette.foreground),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(dialInteraction, pressedScale = 0.98f)
                        .clickable(
                            interactionSource = dialInteraction,
                            indication = null,
                            onClick = onLaunchEmergencyDialer,
                        )
                        .padding(vertical = 12.dp),
                )
            }
        }

        // Bottom: Temporary App Pass + muted Exit Early
        Column(modifier = Modifier.fillMaxWidth()) {
            val tempPassLabel = when {
                hasFreeTempPass -> "Temporary Pass · 1 Free"
                canRequestTempPass -> "Temporary Pass · 1 Ad ($remainingTempPassesToday left)"
                else -> "No Passes Left Today"
            }
            MonoOutlinedButton(
                text = tempPassLabel,
                borderColor = if (canRequestTempPass) palette.foreground else palette.hairline,
                textColor = if (canRequestTempPass) palette.foreground else palette.muted,
                enabled = canRequestTempPass,
                onClick = onRequestTempPass,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MonoOutlinedButton(
                text = "Exit Early",
                borderColor = palette.hairline,
                textColor = palette.muted,
                onClick = onRequestEarlyExit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
