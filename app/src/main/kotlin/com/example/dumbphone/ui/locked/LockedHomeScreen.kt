package com.example.dumbphone.ui.locked

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.preferences.LockTimerMath
import com.example.dumbphone.ui.theme.HairlineGray
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MutedGray
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite

@Composable
fun LockedHomeScreen(
    clockText: String,
    remainingMs: Long,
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top: Live countdown + subtle current clock + active 5m pass pill
        Column {
            Text(
                text = "DUMB PHONE MODE",
                style = MonoTextStyles.SectionTitle,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = LockTimerMath.formatCountdownHms(remainingMs),
                style = MonoTextStyles.CountdownLarge,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "remaining · $clockText",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = MutedGray,
            )
            if (activeTempPassApp != null && tempPassRemainingMs > 0L) {
                Spacer(modifier = Modifier.height(14.dp))
                val passTimer = LockTimerMath.formatMinutesSeconds(
                    ((tempPassRemainingMs + 999L) / 1_000L).toInt(),
                )
                MonoPill(
                    text = "5m pass active: ${activeTempPassApp.label} · $passTimer",
                    borderColor = PureWhite,
                    textColor = PureWhite,
                    onClick = { onLaunchApp(activeTempPassApp.packageName) },
                )
            }
        }

        // Center: Essential Apps only (plain text, zero icons)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            essentialApps.forEach { app ->
                Text(
                    text = app.label,
                    style = MonoTextStyles.FavoriteApp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLaunchApp(app.packageName) }
                        .padding(vertical = 12.dp),
                )
            }
            if (!hasEssentialDialer) {
                Text(
                    text = "Phone",
                    style = MonoTextStyles.FavoriteApp.copy(color = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onLaunchEmergencyDialer)
                        .padding(vertical = 12.dp),
                )
            }
        }

        // Bottom: Temporary App Pass + muted Exit Early
        Column(modifier = Modifier.fillMaxWidth()) {
            val tempPassLabel = when {
                hasFreeTempPass -> "[ Temporary Pass · 1 Free ]"
                canRequestTempPass -> "[ Temporary Pass · 1 Ad ($remainingTempPassesToday left) ]"
                else -> "[ Temporary Pass · 0 Left Today ]"
            }
            MonoOutlinedButton(
                text = tempPassLabel,
                borderColor = if (canRequestTempPass) PureWhite else HairlineGray,
                textColor = if (canRequestTempPass) PureWhite else MutedGray,
                enabled = canRequestTempPass,
                onClick = onRequestTempPass,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MonoOutlinedButton(
                text = "[ Exit Early ]",
                borderColor = HairlineGray,
                textColor = MutedGray,
                onClick = onRequestEarlyExit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
