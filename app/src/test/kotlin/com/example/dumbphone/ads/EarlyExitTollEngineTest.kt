package com.example.dumbphone.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EarlyExitTollEngineTest {

    @Test
    fun `first early exit requires 1 ad and unlocks on single earned reward`() {
        val engine = EarlyExitTollEngine()

        val confirm = engine.openConfirmation(dailyExitCount = 0) as RewardedTollState.Confirm
        assertEquals(1, confirm.requiredAds)
        assertEquals(2, confirm.nextExitAds)

        val loading = engine.confirmStartWatching() as RewardedTollState.LoadingAd
        assertEquals(1, loading.currentAdNumber)
        assertEquals(1, loading.totalAds)

        val ready = engine.onAdLoaded() as RewardedTollState.ReadyToWatch
        assertEquals(1, ready.currentAdNumber)

        engine.onStartShowingAd()
        val result = engine.onAdFinished(rewardEarned = true, nextAdAlreadyLoaded = false)
        assertTrue(result is RewardedTollState.Unlocked)
    }

    @Test
    fun `third early exit requires 3 sequential ads with preloaded transitions`() {
        val engine = EarlyExitTollEngine()
        val confirm = engine.openConfirmation(dailyExitCount = 2) as RewardedTollState.Confirm
        assertEquals(3, confirm.requiredAds)
        assertEquals(4, confirm.nextExitAds)

        engine.confirmStartWatching()
        engine.onAdLoaded()
        engine.onStartShowingAd()

        // Ad 1 finishes with Ad 2 preloaded -> directly ReadyToWatch(2, 3)
        val afterAd1 = engine.onAdFinished(rewardEarned = true, nextAdAlreadyLoaded = true) as RewardedTollState.ReadyToWatch
        assertEquals(2, afterAd1.currentAdNumber)
        assertEquals(3, afterAd1.totalAds)

        // Ad 2 finishes without Ad 3 preloaded yet -> LoadingAd(3, 3)
        engine.onStartShowingAd()
        val afterAd2 = engine.onAdFinished(rewardEarned = true, nextAdAlreadyLoaded = false) as RewardedTollState.LoadingAd
        assertEquals(3, afterAd2.currentAdNumber)
        assertEquals(3, afterAd2.totalAds)

        engine.onAdLoaded()
        engine.onStartShowingAd()
        val afterAd3 = engine.onAdFinished(rewardEarned = true, nextAdAlreadyLoaded = false)
        assertTrue(afterAd3 is RewardedTollState.Unlocked)
    }

    @Test
    fun `dismissing an ad early aborts unlock sequence`() {
        val engine = EarlyExitTollEngine()
        engine.openConfirmation(dailyExitCount = 1) // 2 ads required
        engine.confirmStartWatching()
        engine.onAdLoaded()
        engine.onStartShowingAd()

        // Complete ad 1
        engine.onAdFinished(rewardEarned = true, nextAdAlreadyLoaded = true)
        engine.onStartShowingAd()

        // Dismiss ad 2 without reward
        val dismissed = engine.onAdFinished(rewardEarned = false, nextAdAlreadyLoaded = false) as RewardedTollState.DismissedEarly
        assertEquals(1, dismissed.adsWatched)
        assertEquals(2, dismissed.totalAds)

        val reset = engine.acknowledgeDismissedEarly()
        assertEquals(RewardedTollState.Idle, reset)
    }

    @Test
    fun `three load failures enter 60s x N offline fallback and unlock on completion`() {
        val engine = EarlyExitTollEngine()
        engine.openConfirmation(dailyExitCount = 1) // N = 2 ads -> 120s penalty
        engine.confirmStartWatching()

        val retry1 = engine.onAdLoadFailed() as RewardedTollState.LoadingAd
        assertEquals(2, retry1.attempt)

        val retry2 = engine.onAdLoadFailed() as RewardedTollState.LoadingAd
        assertEquals(3, retry2.attempt)

        val fallback = engine.onAdLoadFailed() as RewardedTollState.OfflineFallback
        assertEquals(2, fallback.requiredAds)
        assertEquals(120, fallback.totalSeconds)
        assertEquals(120, fallback.remainingSeconds)

        val afterOneTick = engine.onFallbackTick() as RewardedTollState.OfflineFallback
        assertEquals(119, afterOneTick.remainingSeconds)

        repeat(118) {
            engine.onFallbackTick()
        }
        val unlocked = engine.onFallbackTick()
        assertTrue(unlocked is RewardedTollState.Unlocked)
    }

    @Test
    fun `leaving offline fallback resets to idle without unlocking`() {
        val engine = EarlyExitTollEngine()
        engine.openConfirmation(dailyExitCount = 0)
        engine.confirmStartWatching()
        engine.onAdLoadFailed()
        engine.onAdLoadFailed()
        engine.onAdLoadFailed()

        assertTrue(engine.currentState is RewardedTollState.OfflineFallback)
        engine.onFallbackTick()

        val interrupted = engine.onFallbackInterrupted()
        assertEquals(RewardedTollState.Idle, interrupted)
    }

    @Test
    fun `late reward callback recovers from DismissedEarly to unlock`() {
        val engine = EarlyExitTollEngine()
        engine.openConfirmation(dailyExitCount = 0)
        engine.confirmStartWatching()
        engine.onAdLoaded()
        engine.onStartShowingAd()

        // Simulate dismiss firing before OnUserEarnedRewardListener
        val early = engine.onAdFinished(rewardEarned = false, nextAdAlreadyLoaded = false)
        assertTrue(early is RewardedTollState.DismissedEarly)

        // Late reward arrives for that same ad -> recovers cleanly to Unlocked
        val recovered = engine.onLateRewardEarned(nextAdAlreadyLoaded = false)
        assertTrue(recovered is RewardedTollState.Unlocked)
    }
}
