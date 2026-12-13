package com.example.dumbphone.ui.locked

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dumbphone.ads.RewardedTollState
import com.example.dumbphone.ads.TollPurpose
import com.example.dumbphone.data.preferences.LockTimerMath
import com.example.dumbphone.ui.theme.MonoMotion
import com.example.dumbphone.ui.theme.MonoOutlinedButton
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme

@Composable
fun EarlyExitFlowScreen(
    tollState: RewardedTollState,
    tollPurpose: TollPurpose,
    remainingLockMs: Long,
    onConfirmStart: () -> Unit,
    onWatchCurrentAd: () -> Unit,
    onCancel: () -> Unit,
    onAcknowledgeDismissedEarly: () -> Unit,
    onOfflineFallbackPaused: () -> Unit,
) {
    val palette = MonoTheme.colors

    BackHandler {
        when (tollState) {
            is RewardedTollState.OfflineFallback -> onOfflineFallbackPaused()
            is RewardedTollState.DismissedEarly -> onAcknowledgeDismissedEarly()
            else -> onCancel()
        }
    }

    if (tollState is RewardedTollState.OfflineFallback) {
        OfflineFallbackLifecycleGuard(onPaused = onOfflineFallbackPaused)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = if (tollPurpose is TollPurpose.TemporaryPass) {
                    "TEMPORARY PASS · 5 MIN"
                } else {
                    "EARLY EXIT"
                },
                style = MonoTextStyles.SectionTitle.copy(color = palette.muted),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${LockTimerMath.formatCountdownHms(remainingLockMs)} remaining",
                fontFamily = FontFamily.Monospace,
                fontSize = 16.sp,
                color = palette.muted,
            )
        }

        AnimatedContent(
            targetState = tollState,
            contentKey = { it::class },
            transitionSpec = { MonoMotion.calmCrossfade() },
            modifier = Modifier.fillMaxWidth(),
            label = "earlyExitBody",
        ) { activeState ->
            Column(modifier = Modifier.fillMaxWidth()) {
                when (activeState) {
                    is RewardedTollState.Confirm -> {
                        if (tollPurpose is TollPurpose.TemporaryPass) {
                            Text(
                                text = "Watch 1 ad for a 5-minute pass to ${tollPurpose.appLabel}",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 22.sp,
                                lineHeight = 29.sp,
                                color = palette.foreground,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Free emergency pass used today. ${tollPurpose.appLabel} re-locks automatically after 5 minutes. Counter resets at 12:00 AM.",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = palette.muted,
                            )
                        } else {
                            val adWord = if (activeState.requiredAds == 1) "ad" else "ads"
                            Text(
                                text = "Watch ${activeState.requiredAds} $adWord to end Dumb Phone Mode early",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 22.sp,
                                lineHeight = 29.sp,
                                color = palette.foreground,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Next early exit today will require ${activeState.nextExitAds} ads. Counter resets at 12:00 AM.",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = palette.muted,
                            )
                        }
                    }

                    is RewardedTollState.LoadingAd -> {
                        Text(
                            text = "Ad ${activeState.currentAdNumber} of ${activeState.totalAds}",
                            style = MonoTextStyles.CountdownLarge.copy(color = palette.foreground),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val statusMsg = if (activeState.attempt > 1) {
                            "Loading ad (retry ${activeState.attempt - 1} of 2)..."
                        } else {
                            "Loading ad..."
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.foreground,
                                trackColor = palette.hairline,
                            )
                            Text(
                                text = statusMsg,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 15.sp,
                                color = palette.muted,
                            )
                        }
                    }

                    is RewardedTollState.ReadyToWatch -> {
                        Text(
                            text = "Ad ${activeState.currentAdNumber} of ${activeState.totalAds}",
                            style = MonoTextStyles.CountdownLarge.copy(color = palette.foreground),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val prompt = if (activeState.currentAdNumber == 1) {
                            "Tap below to watch the ad until completion to count toward unlocking."
                        } else {
                            "Previous ad completed. Tap below to watch the next ad."
                        }
                        Text(
                            text = prompt,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = palette.secondary,
                        )
                    }

                    is RewardedTollState.ShowingAd -> {
                        Text(
                            text = "Ad ${activeState.currentAdNumber} of ${activeState.totalAds}",
                            style = MonoTextStyles.CountdownLarge.copy(color = palette.foreground),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Playing...",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 15.sp,
                            color = palette.muted,
                        )
                    }

                    is RewardedTollState.DismissedEarly -> {
                        Text(
                            text = if (tollPurpose is TollPurpose.TemporaryPass) {
                                "Ad closed early — pass not granted"
                            } else {
                                "Ad closed early — phone remains locked"
                            },
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 22.sp,
                            lineHeight = 29.sp,
                            color = palette.alert,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (tollPurpose is TollPurpose.TemporaryPass) {
                                "Watch the full ad to grant a 5-minute temporary pass."
                            } else {
                                "Completed ${activeState.adsWatched} of ${activeState.totalAds} required ads. No exit toll was charged."
                            },
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 14.sp,
                            color = palette.muted,
                        )
                    }

                    is RewardedTollState.OfflineFallback -> {
                        Text(
                            text = "TIME PENALTY FALLBACK",
                            style = MonoTextStyles.SectionTitle.copy(color = palette.alert),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = LockTimerMath.formatMinutesSeconds(activeState.remainingSeconds),
                            style = MonoTextStyles.ClockLarge.copy(color = palette.foreground),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val fallbackBody = if (tollPurpose is TollPurpose.TemporaryPass) {
                            "Unable to load rewarded ads. Wait 60s on this screen for a 5-minute pass to ${tollPurpose.appLabel}."
                        } else {
                            "Unable to load rewarded ads. Wait out ${activeState.totalSeconds}s (${activeState.requiredAds} × 60s) on this screen to unlock early."
                        }
                        Text(
                            text = fallbackBody,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = palette.secondary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Leaving or locking this screen resets the timer.",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp,
                            color = palette.alert,
                        )
                    }

                    RewardedTollState.Idle,
                    RewardedTollState.Unlocked -> Unit
                }
            }
        }

        AnimatedContent(
            targetState = tollState,
            contentKey = { it::class },
            transitionSpec = { MonoMotion.calmCrossfade() },
            modifier = Modifier.fillMaxWidth(),
            label = "earlyExitActions",
        ) { activeState ->
            Column(modifier = Modifier.fillMaxWidth()) {
                when (activeState) {
                    is RewardedTollState.Confirm -> {
                        val primaryText = if (tollPurpose is TollPurpose.TemporaryPass) {
                            "Watch 1 Ad (5m Pass)"
                        } else {
                            val adLabel = if (activeState.requiredAds == 1) "1 Ad" else "${activeState.requiredAds} Ads"
                            "Start Watching ($adLabel)"
                        }
                        MonoPrimaryButton(
                            text = primaryText,
                            onClick = onConfirmStart,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        MonoOutlinedButton(
                            text = "Stay Locked",
                            borderColor = palette.foreground,
                            textColor = palette.foreground,
                            onClick = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is RewardedTollState.LoadingAd -> {
                        MonoOutlinedButton(
                            text = "Stay Locked",
                            borderColor = palette.hairline,
                            textColor = palette.muted,
                            onClick = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is RewardedTollState.ReadyToWatch -> {
                        val buttonText = if (activeState.currentAdNumber == 1) {
                            "Watch Ad 1"
                        } else {
                            "Watch Next Ad"
                        }
                        MonoPrimaryButton(
                            text = buttonText,
                            onClick = onWatchCurrentAd,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        MonoOutlinedButton(
                            text = "Cancel",
                            borderColor = palette.hairline,
                            textColor = palette.muted,
                            onClick = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is RewardedTollState.ShowingAd -> {
                        Spacer(modifier = Modifier.height(50.dp))
                    }

                    is RewardedTollState.DismissedEarly -> {
                        MonoPrimaryButton(
                            text = "Return to Locked Screen",
                            onClick = onAcknowledgeDismissedEarly,
                        )
                    }

                    is RewardedTollState.OfflineFallback -> {
                        MonoOutlinedButton(
                            text = "Stay Locked",
                            borderColor = palette.hairline,
                            textColor = palette.muted,
                            onClick = onOfflineFallbackPaused,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    RewardedTollState.Idle,
                    RewardedTollState.Unlocked -> Unit
                }
            }
        }
    }
}

@Composable
private fun OfflineFallbackLifecycleGuard(
    onPaused: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep screen awake while user actively views the penalty countdown.
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Leaving the app or manually pressing Power (ON_PAUSE) resets the fallback timer.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                onPaused()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}
