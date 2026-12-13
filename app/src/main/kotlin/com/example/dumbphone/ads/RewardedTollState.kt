package com.example.dumbphone.ads

/**
 * Distinguishes between a full early exit of Dumb Phone Mode vs. unlocking a single 5-minute app pass.
 */
sealed interface TollPurpose {
    data object EarlyExit : TollPurpose
    data class TemporaryPass(
        val packageName: String,
        val appLabel: String,
    ) : TollPurpose
}

/**
 * UI & lifecycle states for the escalating AdMob rewarded-ad early exit sequence.
 */
sealed interface RewardedTollState {
    data object Idle : RewardedTollState

    data class Confirm(
        val requiredAds: Int,
        val nextExitAds: Int,
    ) : RewardedTollState

    data class LoadingAd(
        val currentAdNumber: Int,
        val totalAds: Int,
        val attempt: Int,
    ) : RewardedTollState

    data class ReadyToWatch(
        val currentAdNumber: Int,
        val totalAds: Int,
    ) : RewardedTollState

    data class ShowingAd(
        val currentAdNumber: Int,
        val totalAds: Int,
    ) : RewardedTollState

    data class DismissedEarly(
        val adsWatched: Int,
        val totalAds: Int,
    ) : RewardedTollState

    data class OfflineFallback(
        val requiredAds: Int,
        val totalSeconds: Int,
        val remainingSeconds: Int,
    ) : RewardedTollState

    data object Unlocked : RewardedTollState
}

/**
 * Pure, JVM-testable state machine governing escalating ad tolls (`N = dailyExitCount + 1`),
 * sequential reward verification, early dismissal rejection, and 60s * N offline fallback.
 */
class EarlyExitTollEngine {

    private var state: RewardedTollState = RewardedTollState.Idle
    private var totalRequiredAds: Int = 1
    private var adsWatched: Int = 0
    private var currentAttempt: Int = 1

    val currentState: RewardedTollState get() = state

    fun openConfirmation(dailyExitCount: Int): RewardedTollState {
        val required = (dailyExitCount + 1).coerceAtLeast(1)
        totalRequiredAds = required
        adsWatched = 0
        currentAttempt = 1
        state = RewardedTollState.Confirm(
            requiredAds = required,
            nextExitAds = required + 1,
        )
        return state
    }

    fun confirmStartWatching(): RewardedTollState {
        val current = state as? RewardedTollState.Confirm ?: return state
        totalRequiredAds = current.requiredAds
        adsWatched = 0
        currentAttempt = 1
        state = RewardedTollState.LoadingAd(
            currentAdNumber = 1,
            totalAds = totalRequiredAds,
            attempt = 1,
        )
        return state
    }

    fun onAdLoaded(): RewardedTollState {
        val currentAd = adsWatched + 1
        state = RewardedTollState.ReadyToWatch(
            currentAdNumber = currentAd,
            totalAds = totalRequiredAds,
        )
        return state
    }

    /**
     * Advances retry counter up to 2 retries (3 total load attempts).
     * After the 3rd failure, transitions into the unskippable 60s * N offline penalty countdown.
     */
    fun onAdLoadFailed(): RewardedTollState {
        if (currentAttempt < MAX_LOAD_ATTEMPTS) {
            currentAttempt++
            state = RewardedTollState.LoadingAd(
                currentAdNumber = adsWatched + 1,
                totalAds = totalRequiredAds,
                attempt = currentAttempt,
            )
        } else {
            val penaltySeconds = OFFLINE_PENALTY_SECONDS_PER_AD * totalRequiredAds
            state = RewardedTollState.OfflineFallback(
                requiredAds = totalRequiredAds,
                totalSeconds = penaltySeconds,
                remainingSeconds = penaltySeconds,
            )
        }
        return state
    }

    fun onStartShowingAd(): RewardedTollState {
        val ready = state as? RewardedTollState.ReadyToWatch ?: return state
        state = RewardedTollState.ShowingAd(
            currentAdNumber = ready.currentAdNumber,
            totalAds = ready.totalAds,
        )
        return state
    }

    /**
     * Evaluates completion of a single rewarded ad.
     * [rewardEarned] must ONLY be true when AdMob's OnUserEarnedRewardListener fired.
     */
    fun onAdFinished(
        rewardEarned: Boolean,
        nextAdAlreadyLoaded: Boolean,
    ): RewardedTollState {
        if (!rewardEarned) {
            state = RewardedTollState.DismissedEarly(
                adsWatched = adsWatched,
                totalAds = totalRequiredAds,
            )
            return state
        }

        adsWatched++
        if (adsWatched >= totalRequiredAds) {
            state = RewardedTollState.Unlocked
            return state
        }

        val nextAdNumber = adsWatched + 1
        currentAttempt = 1
        state = if (nextAdAlreadyLoaded) {
            RewardedTollState.ReadyToWatch(
                currentAdNumber = nextAdNumber,
                totalAds = totalRequiredAds,
            )
        } else {
            RewardedTollState.LoadingAd(
                currentAdNumber = nextAdNumber,
                totalAds = totalRequiredAds,
                attempt = 1,
            )
        }
        return state
    }

    /**
     * Recovers cleanly if AdMob delivers OnUserEarnedRewardListener slightly after
     * onAdDismissedFullScreenContent() transitioned the engine into DismissedEarly.
     */
    fun onLateRewardEarned(nextAdAlreadyLoaded: Boolean): RewardedTollState {
        if (state !is RewardedTollState.DismissedEarly) return state
        return onAdFinished(
            rewardEarned = true,
            nextAdAlreadyLoaded = nextAdAlreadyLoaded,
        )
    }

    fun onFallbackTick(): RewardedTollState {
        val fallback = state as? RewardedTollState.OfflineFallback ?: return state
        val nextRemaining = (fallback.remainingSeconds - 1).coerceAtLeast(0)
        state = if (nextRemaining <= 0) {
            RewardedTollState.Unlocked
        } else {
            fallback.copy(remainingSeconds = nextRemaining)
        }
        return state
    }

    fun onFallbackInterrupted(): RewardedTollState = resetToIdle()

    fun acknowledgeDismissedEarly(): RewardedTollState = resetToIdle()

    fun cancel(): RewardedTollState = resetToIdle()

    fun resetToIdle(): RewardedTollState {
        adsWatched = 0
        currentAttempt = 1
        state = RewardedTollState.Idle
        return state
    }

    companion object {
        const val MAX_LOAD_ATTEMPTS = 3 // initial attempt + 2 retries
        const val OFFLINE_PENALTY_SECONDS_PER_AD = 60
    }
}
