package com.example.dumbphone.data.preferences

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale

private val Context.dumbPhoneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dumb_phone_prefs",
)

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class LauncherMode {
    ALWAYS_ON,
    FOCUS_ONLY,
}

enum class FocusGoal(
    val title: String,
    val subtitle: String,
) {
    DEEP_WORK("Deep work", "Stay focused during study or work blocks"),
    LESS_SCROLLING("Less scrolling", "Break autopilot app-checking habits"),
    MINDFUL_EVENINGS("Calm evenings", "Wind down without screens before bed"),
    DIGITAL_DETOX("Full reset", "Keep only essentials within reach"),
}

/**
 * Immutable snapshot of persisted lock, toll, and launcher configuration state.
 */
data class LockState(
    val isLocked: Boolean = false,
    val lockEndElapsedRealtimeMs: Long = 0L,
    val remainingDurationMs: Long = 0L,
    val savedBootCount: Int = -1,
    val dailyExitCount: Int = 0,
    val lastResetEpochDay: Long = LocalDate.now().toEpochDay(),
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 0,
    val favoritePackages: List<String> = emptyList(),
    val essentialPackages: List<String> = emptyList(),
    val defaultDurationMinutes: Int = 60,
    val doubleTapDimEnabled: Boolean = true,
    val dailyTempPassCount: Int = 0,
    val tempPassPackage: String? = null,
    val tempPassEndElapsedRealtimeMs: Long = 0L,
    val tempPassBootCount: Int = -1,
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinutes: Int = 9 * 60,
    val scheduleEndMinutes: Int = 17 * 60,
    val scheduleDaysMask: Int = ScheduleMath.ALL_DAYS_MASK,
    val activeScheduleWindowKey: String? = null,
    val suppressedScheduleWindowKey: String? = null,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val launcherMode: LauncherMode = LauncherMode.ALWAYS_ON,
    val userName: String = "",
    val focusGoal: FocusGoal? = null,
) {
    /** Number of rewarded ads required for the next early exit attempt today. */
    val nextEarlyExitCost: Int get() = dailyExitCount + 1

    /** First emergency pass of the day is free; passes 2 and 3 cost 1 ad each. */
    val hasFreeTempPass: Boolean get() = dailyTempPassCount == 0

    val remainingTempPassesToday: Int
        get() = (MAX_DAILY_TEMP_PASSES - dailyTempPassCount).coerceAtLeast(0)

    val canRequestTempPass: Boolean
        get() = dailyTempPassCount < MAX_DAILY_TEMP_PASSES

    companion object {
        const val MAX_DAILY_TEMP_PASSES = 3
        const val TEMP_PASS_DURATION_MS = 5 * 60 * 1_000L
    }
}

/**
 * Pure, JVM-testable time, reboot, and midnight-reset math isolated from Android framework APIs.
 */
object LockTimerMath {

    /**
     * Computes remaining lock duration using monotonic [currentElapsedRealtimeMs] and [currentBootCount].
     * When [currentBootCount] differs from [savedBootCount] (after a device reboot where
     * `elapsedRealtime()` resets to 0), preserves [savedRemainingMs] so the lock survives reboots.
     */
    fun computeRemainingMs(
        isLocked: Boolean,
        lockEndElapsedRealtimeMs: Long,
        savedRemainingMs: Long,
        savedBootCount: Int,
        currentElapsedRealtimeMs: Long,
        currentBootCount: Int,
    ): Long {
        if (!isLocked) return 0L
        val rebootDetected =
            savedBootCount >= 0 && currentBootCount >= 0 && savedBootCount != currentBootCount
        return if (rebootDetected) {
            savedRemainingMs.coerceAtLeast(0L)
        } else {
            (lockEndElapsedRealtimeMs - currentElapsedRealtimeMs).coerceAtLeast(0L)
        }
    }

    /**
     * Computes remaining temporary pass duration. Reboots invalidate any active short-lived pass.
     */
    fun computeTempPassRemainingMs(
        tempPassPackage: String?,
        tempPassEndElapsedRealtimeMs: Long,
        tempPassBootCount: Int,
        currentElapsedRealtimeMs: Long,
        currentBootCount: Int,
    ): Long {
        if (tempPassPackage.isNullOrBlank()) return 0L
        val rebootDetected =
            tempPassBootCount >= 0 && currentBootCount >= 0 && tempPassBootCount != currentBootCount
        if (rebootDetected) return 0L
        return (tempPassEndElapsedRealtimeMs - currentElapsedRealtimeMs).coerceAtLeast(0L)
    }

    /**
     * Returns true strictly when [todayEpochDay] advances past [lastResetEpochDay],
     * preventing backward wall-clock changes from resetting the daily exit toll.
     */
    fun shouldResetDailyCounter(
        todayEpochDay: Long,
        lastResetEpochDay: Long,
    ): Boolean = todayEpochDay > lastResetEpochDay

    /**
     * Calculates delay in milliseconds until 00:00:05 local time on the next calendar day.
     */
    fun computeNextMidnightDelayMs(now: ZonedDateTime): Long {
        val nextTrigger = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusSeconds(5)
        return Duration.between(now, nextTrigger).toMillis().coerceAtLeast(1_000L)
    }

    /**
     * Formats milliseconds as `HH:MM:SS` rounded up to the next whole second while > 0.
     */
    fun formatCountdownHms(remainingMs: Long): String {
        if (remainingMs <= 0L) return "00:00:00"
        val totalSeconds = (remainingMs + 999L) / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    /**
     * Formats seconds as `MM:SS` for the offline penalty countdown.
     */
    fun formatMinutesSeconds(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val minutes = clamped / 60
        val seconds = clamped % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Single source of truth for persisted Dumb Phone state backed by Jetpack DataStore.
 */
class LockPreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_LOCKED = booleanPreferencesKey("is_locked")
        val LOCK_END_ELAPSED_MS = longPreferencesKey("lock_end_elapsed_ms")
        val REMAINING_DURATION_MS = longPreferencesKey("remaining_duration_ms")
        val SAVED_BOOT_COUNT = intPreferencesKey("saved_boot_count")
        val DAILY_EXIT_COUNT = intPreferencesKey("daily_exit_count")
        val LAST_RESET_EPOCH_DAY = longPreferencesKey("last_reset_epoch_day")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        val FAVORITE_PACKAGES = stringPreferencesKey("favorite_packages")
        val ESSENTIAL_PACKAGES = stringPreferencesKey("essential_packages")
        val DEFAULT_DURATION_MINUTES = intPreferencesKey("default_duration_minutes")
        val DOUBLE_TAP_DIM_ENABLED = booleanPreferencesKey("double_tap_dim_enabled")
        val DAILY_TEMP_PASS_COUNT = intPreferencesKey("daily_temp_pass_count")
        val TEMP_PASS_PACKAGE = stringPreferencesKey("temp_pass_package")
        val TEMP_PASS_END_ELAPSED_MS = longPreferencesKey("temp_pass_end_elapsed_ms")
        val TEMP_PASS_BOOT_COUNT = intPreferencesKey("temp_pass_boot_count")
        val SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
        val SCHEDULE_START_MINUTES = intPreferencesKey("schedule_start_minutes")
        val SCHEDULE_END_MINUTES = intPreferencesKey("schedule_end_minutes")
        val SCHEDULE_DAYS_MASK = intPreferencesKey("schedule_days_mask")
        val ACTIVE_SCHEDULE_WINDOW_KEY = stringPreferencesKey("active_schedule_window_key")
        val SUPPRESSED_SCHEDULE_WINDOW_KEY = stringPreferencesKey("suppressed_schedule_window_key")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAUNCHER_MODE = stringPreferencesKey("launcher_mode")
        val USER_NAME = stringPreferencesKey("user_name")
        val FOCUS_GOAL = stringPreferencesKey("focus_goal")
    }

    private val dataStore = context.dumbPhoneDataStore

    val stateFlow: Flow<LockState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> prefs.toLockState() }

    suspend fun getCurrentState(): LockState = stateFlow.first()

    /**
     * Starts a timed Dumb Phone lockdown session anchored to monotonic [SystemClock.elapsedRealtime].
     */
    suspend fun startLockSession(durationMs: Long) {
        val clampedDuration = durationMs.coerceAtLeast(60_000L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = readBootCount()
        val today = LocalDate.now().toEpochDay()
        dataStore.edit { prefs ->
            val lastReset = prefs[Keys.LAST_RESET_EPOCH_DAY] ?: today
            if (LockTimerMath.shouldResetDailyCounter(today, lastReset)) {
                prefs[Keys.DAILY_EXIT_COUNT] = 0
                prefs[Keys.DAILY_TEMP_PASS_COUNT] = 0
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
            }
            prefs[Keys.IS_LOCKED] = true
            prefs[Keys.LOCK_END_ELAPSED_MS] = nowElapsed + clampedDuration
            prefs[Keys.REMAINING_DURATION_MS] = clampedDuration
            prefs[Keys.SAVED_BOOT_COUNT] = bootCount
            prefs[Keys.TEMP_PASS_PACKAGE] = ""
            prefs[Keys.TEMP_PASS_END_ELAPSED_MS] = 0L
            prefs[Keys.ACTIVE_SCHEDULE_WINDOW_KEY] = ""
        }
    }

    /**
     * Starts an automatic scheduled focus session tied to [windowKey].
     */
    suspend fun startScheduledLockSession(durationMs: Long, windowKey: String) {
        val clampedDuration = durationMs.coerceAtLeast(10_000L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = readBootCount()
        val today = LocalDate.now().toEpochDay()
        dataStore.edit { prefs ->
            val lastReset = prefs[Keys.LAST_RESET_EPOCH_DAY] ?: today
            if (LockTimerMath.shouldResetDailyCounter(today, lastReset)) {
                prefs[Keys.DAILY_EXIT_COUNT] = 0
                prefs[Keys.DAILY_TEMP_PASS_COUNT] = 0
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
            }
            prefs[Keys.IS_LOCKED] = true
            prefs[Keys.LOCK_END_ELAPSED_MS] = nowElapsed + clampedDuration
            prefs[Keys.REMAINING_DURATION_MS] = clampedDuration
            prefs[Keys.SAVED_BOOT_COUNT] = bootCount
            prefs[Keys.TEMP_PASS_PACKAGE] = ""
            prefs[Keys.TEMP_PASS_END_ELAPSED_MS] = 0L
            prefs[Keys.ACTIVE_SCHEDULE_WINDOW_KEY] = windowKey
        }
    }

    /**
     * Checkpoints remaining lock duration every ~15s so reboots preserve accurate lock time.
     */
    suspend fun updateRemainingDuration(remainingMs: Long) {
        dataStore.edit { prefs ->
            if (prefs[Keys.IS_LOCKED] == true) {
                prefs[Keys.REMAINING_DURATION_MS] = remainingMs.coerceAtLeast(0L)
            }
        }
    }

    /**
     * Completes a lock session naturally when the countdown reaches zero. Does not affect [dailyExitCount].
     */
    suspend fun unlockNaturally() {
        com.example.dumbphone.service.LockGuardService.notifyTempPassCleared()
        dataStore.edit { prefs ->
            prefs[Keys.IS_LOCKED] = false
            prefs[Keys.LOCK_END_ELAPSED_MS] = 0L
            prefs[Keys.REMAINING_DURATION_MS] = 0L
            prefs[Keys.TEMP_PASS_PACKAGE] = ""
            prefs[Keys.TEMP_PASS_END_ELAPSED_MS] = 0L
            prefs[Keys.ACTIVE_SCHEDULE_WINDOW_KEY] = ""
        }
    }

    /**
     * Unlocks early after completing either N rewarded ads or the 60s * N offline penalty.
     * If unlocked during a scheduled window, suppresses re-locking for that window only.
     */
    suspend fun unlockEarlyAndIncrementExitCount() {
        com.example.dumbphone.service.LockGuardService.notifyTempPassCleared()
        val today = LocalDate.now().toEpochDay()
        dataStore.edit { prefs ->
            val lastReset = prefs[Keys.LAST_RESET_EPOCH_DAY] ?: today
            val currentCount = if (LockTimerMath.shouldResetDailyCounter(today, lastReset)) {
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
                prefs[Keys.DAILY_TEMP_PASS_COUNT] = 0
                0
            } else {
                prefs[Keys.DAILY_EXIT_COUNT] ?: 0
            }
            val activeWindow = prefs[Keys.ACTIVE_SCHEDULE_WINDOW_KEY].orEmpty()
            if (activeWindow.isNotBlank()) {
                prefs[Keys.SUPPRESSED_SCHEDULE_WINDOW_KEY] = activeWindow
            }
            prefs[Keys.IS_LOCKED] = false
            prefs[Keys.LOCK_END_ELAPSED_MS] = 0L
            prefs[Keys.REMAINING_DURATION_MS] = 0L
            prefs[Keys.TEMP_PASS_PACKAGE] = ""
            prefs[Keys.TEMP_PASS_END_ELAPSED_MS] = 0L
            prefs[Keys.ACTIVE_SCHEDULE_WINDOW_KEY] = ""
            prefs[Keys.DAILY_EXIT_COUNT] = currentCount + 1
        }
    }

    /**
     * Grants a temporary 5-minute pass for a single non-essential package while locked.
     */
    suspend fun grantTemporaryPass(
        packageName: String,
        durationMs: Long = LockState.TEMP_PASS_DURATION_MS,
    ): Boolean {
        val today = LocalDate.now().toEpochDay()
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = readBootCount()
        var granted = false

        dataStore.edit { prefs ->
            val lastReset = prefs[Keys.LAST_RESET_EPOCH_DAY] ?: today
            val currentPassCount = if (LockTimerMath.shouldResetDailyCounter(today, lastReset)) {
                prefs[Keys.DAILY_EXIT_COUNT] = 0
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
                0
            } else {
                prefs[Keys.DAILY_TEMP_PASS_COUNT] ?: 0
            }

            if (currentPassCount >= LockState.MAX_DAILY_TEMP_PASSES) {
                granted = false
                return@edit
            }

            prefs[Keys.TEMP_PASS_PACKAGE] = packageName
            prefs[Keys.TEMP_PASS_END_ELAPSED_MS] = nowElapsed + durationMs.coerceAtLeast(1_000L)
            prefs[Keys.TEMP_PASS_BOOT_COUNT] = bootCount
            prefs[Keys.DAILY_TEMP_PASS_COUNT] = currentPassCount + 1
            granted = true
        }
        return granted
    }

    suspend fun clearTemporaryPass() {
        com.example.dumbphone.service.LockGuardService.notifyTempPassCleared()
        dataStore.edit { prefs ->
            prefs[Keys.TEMP_PASS_PACKAGE] = ""
            prefs[Keys.TEMP_PASS_END_ELAPSED_MS] = 0L
        }
    }

    /**
     * Reconciles persisted lock deadline after a device reboot when `elapsedRealtime()` resets to 0.
     * Returns true if the device remains locked and enforcement should be running.
     */
    suspend fun restoreAfterRebootIfNeeded(): Boolean {
        val currentBoot = readBootCount()
        val nowElapsed = SystemClock.elapsedRealtime()
        var stillLocked = false

        dataStore.edit { prefs ->
            val isLocked = prefs[Keys.IS_LOCKED] ?: false
            if (!isLocked) {
                stillLocked = false
                return@edit
            }
            val savedBoot = prefs[Keys.SAVED_BOOT_COUNT] ?: -1
            val savedRemaining = prefs[Keys.REMAINING_DURATION_MS] ?: 0L
            val lockEnd = prefs[Keys.LOCK_END_ELAPSED_MS] ?: 0L

            val remaining = LockTimerMath.computeRemainingMs(
                isLocked = true,
                lockEndElapsedRealtimeMs = lockEnd,
                savedRemainingMs = savedRemaining,
                savedBootCount = savedBoot,
                currentElapsedRealtimeMs = nowElapsed,
                currentBootCount = currentBoot,
            )

            if (remaining <= 0L) {
                prefs[Keys.IS_LOCKED] = false
                prefs[Keys.LOCK_END_ELAPSED_MS] = 0L
                prefs[Keys.REMAINING_DURATION_MS] = 0L
                prefs[Keys.SAVED_BOOT_COUNT] = currentBoot
                stillLocked = false
            } else {
                if (savedBoot != currentBoot) {
                    prefs[Keys.LOCK_END_ELAPSED_MS] = nowElapsed + remaining
                    prefs[Keys.SAVED_BOOT_COUNT] = currentBoot
                }
                stillLocked = true
            }
        }
        return stillLocked
    }

    /**
     * Resets [dailyExitCount] back to 0 when the local calendar date advances past [lastResetEpochDay].
     */
    suspend fun checkAndPerformMidnightReset(): Boolean {
        val today = LocalDate.now().toEpochDay()
        var didReset = false
        dataStore.edit { prefs ->
            val lastReset = prefs[Keys.LAST_RESET_EPOCH_DAY]
            if (lastReset == null) {
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
            } else if (LockTimerMath.shouldResetDailyCounter(today, lastReset)) {
                prefs[Keys.DAILY_EXIT_COUNT] = 0
                prefs[Keys.DAILY_TEMP_PASS_COUNT] = 0
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
                didReset = true
            }
        }
        return didReset
    }

    suspend fun completeOnboarding(
        essentials: List<String>,
        userName: String = "",
        focusGoal: FocusGoal? = null,
        defaultDurationMinutes: Int? = null,
    ) {
        val today = LocalDate.now().toEpochDay()
        val encoded = encodePackageList(essentials.take(6))
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.ONBOARDING_STEP] = 0
            prefs[Keys.ESSENTIAL_PACKAGES] = encoded
            prefs[Keys.FAVORITE_PACKAGES] = encoded
            prefs[Keys.USER_NAME] = userName.trim().take(32)
            prefs[Keys.FOCUS_GOAL] = focusGoal?.name.orEmpty()
            if (defaultDurationMinutes != null) {
                prefs[Keys.DEFAULT_DURATION_MINUTES] = defaultDurationMinutes.coerceIn(1, 24 * 60)
            }
            if (prefs[Keys.LAST_RESET_EPOCH_DAY] == null) {
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
            }
        }
    }

    suspend fun setUserProfile(name: String, goal: FocusGoal?) {
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim().take(32)
            prefs[Keys.FOCUS_GOAL] = goal?.name.orEmpty()
        }
    }

    suspend fun setOnboardingStep(step: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_STEP] = step.coerceIn(0, 4)
        }
    }

    suspend fun resetOnboarding() {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = false
            prefs[Keys.ONBOARDING_STEP] = 0
        }
    }

    suspend fun skipOnboarding(
        defaultEssentials: List<String>,
    ) {
        val today = LocalDate.now().toEpochDay()
        val encoded = encodePackageList(defaultEssentials.take(6))
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.ONBOARDING_STEP] = 0
            if (prefs[Keys.ESSENTIAL_PACKAGES].isNullOrEmpty() && encoded.isNotEmpty()) {
                prefs[Keys.ESSENTIAL_PACKAGES] = encoded
            }
            if (prefs[Keys.FAVORITE_PACKAGES].isNullOrEmpty() && encoded.isNotEmpty()) {
                prefs[Keys.FAVORITE_PACKAGES] = encoded
            }
            if (prefs[Keys.LAST_RESET_EPOCH_DAY] == null) {
                prefs[Keys.LAST_RESET_EPOCH_DAY] = today
            }
        }
    }

    suspend fun setFavoritePackages(packages: List<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.FAVORITE_PACKAGES] = encodePackageList(packages.take(8))
        }
    }

    suspend fun setEssentialPackages(packages: List<String>) {
        val encoded = encodePackageList(packages.take(6))
        dataStore.edit { prefs ->
            prefs[Keys.ESSENTIAL_PACKAGES] = encoded
            prefs[Keys.FAVORITE_PACKAGES] = encoded
        }
    }

    suspend fun setDefaultDurationMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DURATION_MINUTES] = minutes.coerceIn(1, 24 * 60)
        }
    }

    suspend fun setDoubleTapDimEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DOUBLE_TAP_DIM_ENABLED] = enabled
        }
    }

    suspend fun updateSchedule(
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
    ) {
        val normStart = ((startMinutes % 1440) + 1440) % 1440
        var normEnd = ((endMinutes % 1440) + 1440) % 1440
        if (normEnd == normStart) {
            normEnd = (normStart + 15) % 1440
        }
        val safeMask = (daysMask and ScheduleMath.ALL_DAYS_MASK).let {
            if (it == 0) ScheduleMath.ALL_DAYS_MASK else it
        }
        dataStore.edit { prefs ->
            prefs[Keys.SCHEDULE_ENABLED] = enabled
            prefs[Keys.SCHEDULE_START_MINUTES] = normStart
            prefs[Keys.SCHEDULE_END_MINUTES] = normEnd
            prefs[Keys.SCHEDULE_DAYS_MASK] = safeMask
            // Clear suppression when user explicitly updates schedule hours/toggle.
            prefs[Keys.SUPPRESSED_SCHEDULE_WINDOW_KEY] = ""
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLauncherMode(mode: LauncherMode) {
        dataStore.edit { prefs ->
            prefs[Keys.LAUNCHER_MODE] = mode.name
        }
    }

    fun currentBootCount(): Int = readBootCount()

    private fun readBootCount(): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) {
        -1
    }

    private fun Preferences.toLockState(): LockState {
        val today = LocalDate.now().toEpochDay()
        return LockState(
            isLocked = this[Keys.IS_LOCKED] ?: false,
            lockEndElapsedRealtimeMs = this[Keys.LOCK_END_ELAPSED_MS] ?: 0L,
            remainingDurationMs = this[Keys.REMAINING_DURATION_MS] ?: 0L,
            savedBootCount = this[Keys.SAVED_BOOT_COUNT] ?: -1,
            dailyExitCount = this[Keys.DAILY_EXIT_COUNT] ?: 0,
            lastResetEpochDay = this[Keys.LAST_RESET_EPOCH_DAY] ?: today,
            onboardingCompleted = this[Keys.ONBOARDING_COMPLETED] ?: false,
            onboardingStep = (this[Keys.ONBOARDING_STEP] ?: 0).coerceIn(0, 4),
            favoritePackages = decodePackageList(this[Keys.FAVORITE_PACKAGES]),
            essentialPackages = decodePackageList(this[Keys.ESSENTIAL_PACKAGES]),
            defaultDurationMinutes = this[Keys.DEFAULT_DURATION_MINUTES] ?: 60,
            doubleTapDimEnabled = this[Keys.DOUBLE_TAP_DIM_ENABLED] ?: true,
            dailyTempPassCount = this[Keys.DAILY_TEMP_PASS_COUNT] ?: 0,
            tempPassPackage = this[Keys.TEMP_PASS_PACKAGE]?.takeIf { it.isNotBlank() },
            tempPassEndElapsedRealtimeMs = this[Keys.TEMP_PASS_END_ELAPSED_MS] ?: 0L,
            tempPassBootCount = this[Keys.TEMP_PASS_BOOT_COUNT] ?: -1,
            scheduleEnabled = this[Keys.SCHEDULE_ENABLED] ?: false,
            scheduleStartMinutes = this[Keys.SCHEDULE_START_MINUTES] ?: (9 * 60),
            scheduleEndMinutes = this[Keys.SCHEDULE_END_MINUTES] ?: (17 * 60),
            scheduleDaysMask = this[Keys.SCHEDULE_DAYS_MASK] ?: ScheduleMath.ALL_DAYS_MASK,
            activeScheduleWindowKey = this[Keys.ACTIVE_SCHEDULE_WINDOW_KEY]?.takeIf { it.isNotBlank() },
            suppressedScheduleWindowKey = this[Keys.SUPPRESSED_SCHEDULE_WINDOW_KEY]?.takeIf { it.isNotBlank() },
            themeMode = this[Keys.THEME_MODE]?.let { raw ->
                runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
            } ?: ThemeMode.DARK,
            launcherMode = this[Keys.LAUNCHER_MODE]?.let { raw ->
                runCatching { LauncherMode.valueOf(raw) }.getOrDefault(LauncherMode.ALWAYS_ON)
            } ?: LauncherMode.ALWAYS_ON,
            userName = this[Keys.USER_NAME].orEmpty(),
            focusGoal = this[Keys.FOCUS_GOAL]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { FocusGoal.valueOf(raw) }.getOrNull()
            },
        )
    }

    private fun encodePackageList(packages: List<String>): String =
        packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")

    private fun decodePackageList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
}
