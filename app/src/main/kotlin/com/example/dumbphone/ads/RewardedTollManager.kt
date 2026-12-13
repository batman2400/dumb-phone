package com.example.dumbphone.ads

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.dumbphone.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * Coordinates AdMob RewardedAd loading, background preloading of ad `i + 1`,
 * strict reward verification, and the 60s * N offline penalty fallback.
 */
class RewardedTollManager(
    private val context: Context,
    private val canRequestAds: () -> Boolean = { true },
    private val ensureAdsInitialized: () -> Unit = {},
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine = EarlyExitTollEngine()

    private val _stateFlow = MutableStateFlow<RewardedTollState>(RewardedTollState.Idle)
    val stateFlow: StateFlow<RewardedTollState> = _stateFlow.asStateFlow()

    private val _purposeFlow = MutableStateFlow<TollPurpose>(TollPurpose.EarlyExit)
    val purposeFlow: StateFlow<TollPurpose> = _purposeFlow.asStateFlow()

    private var activityRef: WeakReference<Activity>? = null
    private var currentAd: RewardedAd? = null
    private var preloadedNextAd: RewardedAd? = null
    private var isPreloadingNext: Boolean = false

    private var retryJob: Job? = null
    private var fallbackJob: Job? = null
    private var dismissGraceJob: Job? = null

    private var activeAdSessionId: Long = 0L
    private var rewardEarnedSessionId: Long = -1L
    private var dismissedSessionId: Long = -1L

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    fun detachActivity(activity: Activity) {
        if (activityRef?.get() === activity) {
            activityRef = null
        }
    }

    fun openConfirmation(dailyExitCount: Int) {
        cancelJobsAndClearAds()
        _purposeFlow.value = TollPurpose.EarlyExit
        _stateFlow.value = engine.openConfirmation(dailyExitCount)
    }

    fun openTempPassConfirmation(packageName: String, appLabel: String) {
        cancelJobsAndClearAds()
        _purposeFlow.value = TollPurpose.TemporaryPass(packageName, appLabel)
        _stateFlow.value = engine.openConfirmation(dailyExitCount = 0)
    }

    fun startTollSequence() {
        val next = engine.confirmStartWatching()
        _stateFlow.value = next
        if (next is RewardedTollState.LoadingAd) {
            loadCurrentAdWithRetry(attempt = next.attempt)
        }
    }

    fun showCurrentAd() {
        val ready = _stateFlow.value as? RewardedTollState.ReadyToWatch ?: return
        val activity = activityRef?.get() ?: return
        val adToShow = currentAd

        if (adToShow == null) {
            // Unexpectedly null: re-enter loading for this ad slot.
            _stateFlow.value = engine.confirmStartWatching()
            loadCurrentAdWithRetry(attempt = 1)
            return
        }

        // Preload ad i + 1 while ad i plays when more ads remain.
        if (ready.currentAdNumber < ready.totalAds && preloadedNextAd == null && !isPreloadingNext) {
            preloadNextAd()
        }

        val sessionId = ++activeAdSessionId
        rewardEarnedSessionId = -1L
        dismissedSessionId = -1L
        dismissGraceJob?.cancel()
        _stateFlow.value = engine.onStartShowingAd()
        Log.d(TAG, "Showing ad ${ready.currentAdNumber}/${ready.totalAds} (session=$sessionId)")

        adToShow.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Ad dismissed (session=$sessionId, earned=${rewardEarnedSessionId == sessionId})")
                currentAd = null
                dismissedSessionId = sessionId
                if (rewardEarnedSessionId == sessionId) {
                    dismissGraceJob?.cancel()
                    handleAdClosed(rewardEarned = true)
                } else {
                    // Grace window: some AdMob SDK/adapter versions fire OnUserEarnedRewardListener
                    // right after onAdDismissedFullScreenContent.
                    dismissGraceJob?.cancel()
                    dismissGraceJob = scope.launch {
                        delay(REWARD_GRACE_MS)
                        if (activeAdSessionId == sessionId &&
                            dismissedSessionId == sessionId &&
                            rewardEarnedSessionId != sessionId &&
                            _stateFlow.value is RewardedTollState.ShowingAd
                        ) {
                            handleAdClosed(rewardEarned = false)
                        }
                    }
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Ad failed to show: ${adError.message}")
                currentAd = null
                dismissGraceJob?.cancel()
                handleAdClosed(rewardEarned = false)
            }
        }

        adToShow.show(activity) {
            // Increments/unlocks ONLY inside AdMob's OnUserEarnedRewardListener.
            Log.d(TAG, "Reward earned (session=$sessionId)")
            rewardEarnedSessionId = sessionId
            if (dismissedSessionId == sessionId) {
                dismissGraceJob?.cancel()
                if (_stateFlow.value is RewardedTollState.DismissedEarly) {
                    handleLateRewardEarned()
                } else if (_stateFlow.value is RewardedTollState.ShowingAd) {
                    handleAdClosed(rewardEarned = true)
                }
            }
        }
    }

    fun cancelSequence() {
        cancelJobsAndClearAds()
        _stateFlow.value = engine.cancel()
    }

    fun acknowledgeDismissedEarly() {
        cancelJobsAndClearAds()
        _stateFlow.value = engine.acknowledgeDismissedEarly()
    }

    fun onFallbackLeftScreen() {
        if (_stateFlow.value is RewardedTollState.OfflineFallback) {
            cancelJobsAndClearAds()
            _stateFlow.value = engine.onFallbackInterrupted()
        }
    }

    fun acknowledgeUnlocked() {
        cancelJobsAndClearAds()
        _stateFlow.value = engine.resetToIdle()
    }

    private fun handleAdClosed(rewardEarned: Boolean) {
        val hasPreloaded = rewardEarned && preloadedNextAd != null
        if (hasPreloaded) {
            currentAd = preloadedNextAd
            preloadedNextAd = null
        } else if (!rewardEarned) {
            preloadedNextAd = null
        }

        val next = engine.onAdFinished(
            rewardEarned = rewardEarned,
            nextAdAlreadyLoaded = hasPreloaded,
        )
        _stateFlow.value = next

        if (next is RewardedTollState.LoadingAd) {
            loadCurrentAdWithRetry(attempt = next.attempt)
        }
    }

    private fun handleLateRewardEarned() {
        val hasPreloaded = preloadedNextAd != null
        if (hasPreloaded) {
            currentAd = preloadedNextAd
            preloadedNextAd = null
        }
        val next = engine.onLateRewardEarned(nextAdAlreadyLoaded = hasPreloaded)
        _stateFlow.value = next
        if (next is RewardedTollState.LoadingAd) {
            loadCurrentAdWithRetry(attempt = next.attempt)
        }
    }

    private fun loadCurrentAdWithRetry(attempt: Int) {
        retryJob?.cancel()
        val cannotLoadAd = !isNetworkAvailable() || !canRequestAds()
        if (cannotLoadAd) {
            // Fast fail through retries so user reaches the 60s * N fallback cleanly without hanging.
            retryJob = scope.launch {
                delay(350L)
                val next = engine.onAdLoadFailed()
                _stateFlow.value = next
                when (next) {
                    is RewardedTollState.LoadingAd -> loadCurrentAdWithRetry(next.attempt)
                    is RewardedTollState.OfflineFallback -> startOfflineFallbackTicker()
                    else -> Unit
                }
            }
            return
        }

        ensureAdsInitialized()
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            context,
            BuildConfig.ADMOB_REWARDED_AD_UNIT_ID,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (_stateFlow.value !is RewardedTollState.LoadingAd) return
                    currentAd = ad
                    _stateFlow.value = engine.onAdLoaded()
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    if (_stateFlow.value !is RewardedTollState.LoadingAd) return
                    val next = engine.onAdLoadFailed()
                    _stateFlow.value = next
                    when (next) {
                        is RewardedTollState.LoadingAd -> {
                            retryJob = scope.launch {
                                val backoffMs = if (attempt == 1) 1_200L else 2_000L
                                delay(backoffMs)
                                if (_stateFlow.value is RewardedTollState.LoadingAd) {
                                    loadCurrentAdWithRetry(next.attempt)
                                }
                            }
                        }
                        is RewardedTollState.OfflineFallback -> startOfflineFallbackTicker()
                        else -> Unit
                    }
                }
            },
        )
    }

    private fun preloadNextAd() {
        if (!isNetworkAvailable() || !canRequestAds()) return
        ensureAdsInitialized()
        isPreloadingNext = true
        RewardedAd.load(
            context,
            BuildConfig.ADMOB_REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isPreloadingNext = false
                    if (_stateFlow.value is RewardedTollState.ShowingAd ||
                        _stateFlow.value is RewardedTollState.ReadyToWatch
                    ) {
                        preloadedNextAd = ad
                    } else if (_stateFlow.value is RewardedTollState.LoadingAd) {
                        currentAd = ad
                        _stateFlow.value = engine.onAdLoaded()
                    }
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    isPreloadingNext = false
                }
            },
        )
    }

    private fun startOfflineFallbackTicker() {
        fallbackJob?.cancel()
        fallbackJob = scope.launch {
            while (isActive && _stateFlow.value is RewardedTollState.OfflineFallback) {
                delay(1_000L)
                val updated = engine.onFallbackTick()
                _stateFlow.value = updated
                if (updated is RewardedTollState.Unlocked) {
                    break
                }
            }
        }
    }

    private fun cancelJobsAndClearAds() {
        retryJob?.cancel()
        fallbackJob?.cancel()
        dismissGraceJob?.cancel()
        activeAdSessionId++
        currentAd = null
        preloadedNextAd = null
        isPreloadingNext = false
    }

    companion object {
        private const val TAG = "RewardedToll"
        private const val REWARD_GRACE_MS = 350L
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
