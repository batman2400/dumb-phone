# Architecture Plan: Minimalist Timed Dumb-Phone Launcher (Android)

## 1. Product & Technical Overview

**Dumb Phone** (`com.example.dumbphone`) is a strict, AMOLED-black minimalist Android home launcher paired with a tamper-resistant **Timed Dumb Phone Mode**. When unlocked, it serves as an everyday text-only launcher with zero icons, zero badges, and an A–Z searchable drawer. When locked, it restricts the device exclusively to user-selected Essential Apps and emergency calling for a defined duration—enforced without `AccessibilityService`—and gates early exits behind an escalating AdMob Rewarded Ad toll (`1, 2, 3, ...` ads per exit, resetting daily at `00:00` local time).

### Core Engineering Invariants
1. **Zero `AccessibilityService`:** Enforces app blocking solely via `CATEGORY_HOME`, `UsageStatsManager.queryEvents()`, `FOREGROUND_SERVICE_SPECIAL_USE`, and `SYSTEM_ALERT_WINDOW`—eliminating Google Play policy risk and banking/wallet security warnings.
2. **Monotonic Time & Reboot Survival:** Active lockdown expiration never trusts `System.currentTimeMillis()`. Countdown deadlines use `SystemClock.elapsedRealtime()` backed by `Settings.Global.BOOT_COUNT` and periodic `remainingDurationMs` checkpoints.
3. **Forward-Only Midnight Reset:** Daily exit counts reset only when `LocalDate.now().toEpochDay() > lastResetEpochDay`, preventing backward system-clock exploits.
4. **Strict Reward Gating & Offline Fairness:** Early exit increments `adsWatched` strictly inside AdMob's `OnUserEarnedRewardListener`. Offline or no-fill conditions never grant a free bypass; after 2 retries fail, they fall back to an unskippable `60s × N` penalty countdown.
5. **Pure Minimalism:** `#000000` AMOLED background, `#FFFFFF` primary text, `#888888` muted text, `#222222` hairlines, `#FF5555` destructive accents, zero icons, zero gradients, and zero elevation shadows.

### Target Platform & SDK Configuration
* **Application ID / Package:** `com.example.dumbphone`
* **App Name:** `Dumb Phone`
* **Language:** 100% Kotlin
* **SDK Targets:** `minSdk = 26` (Android 8.0+), `compileSdk = 36`, `targetSdk = 35`
* **Java / JVM Target:** JDK 17

---

## 2. High-Level System Architecture

The application follows **MVVM + Unidirectional Data Flow (UDF)** with pure domain logic extracted into framework-free Kotlin objects (`LockTimerMath`, `LockGuardPolicy`, `EarlyExitTollEngine`) so core anti-cheat and toll behaviors are 100% unit-testable on the JVM.

```mermaid
flowchart TD
    UI["Jetpack Compose UI (MainActivity)\nOnboarding | Normal Home | Locked Mode | Early Exit | Settings"]
    VM["LauncherViewModel (StateFlow / UDF)"]
    REPO["LockPreferencesRepository (DataStore Preferences)"]
    APPS["InstalledAppsRepository (PackageManager)"]
    PERM["PermissionChecker (Home / UsageStats / Overlay / Notifications)"]
    ADS["RewardedTollManager (AdMob RewardedAd + Offline 60s x N Fallback)"]
    SVC["LockGuardService (ForegroundService specialUse)\n400ms UsageStats Polling + 15s Checkpoint + Overlay Shield"]
    BOOT["BootReceiver (BOOT_COMPLETED / DATE_CHANGED / TIME_SET)"]
    WORK["MidnightResetWorker (WorkManager)"]

    UI <--> VM
    VM --> REPO
    VM --> APPS
    VM --> PERM
    VM --> ADS
    VM --> SVC
    SVC --> REPO
    SVC --> PERM
    BOOT --> REPO
    BOOT --> SVC
    BOOT --> WORK
    WORK --> REPO
```

### Layer Responsibilities
* **UI Layer (`ui/`):** Stateless Jetpack Compose screens consuming `StateFlow<LauncherUiState>` and dispatching user intents to `LauncherViewModel`.
* **Presentation Layer (`LauncherViewModel`):** Combines persisted DataStore state, live 1-second clock/countdown ticks, installed apps, permission health, and early-exit toll state into a single immutable UI state.
* **Data & System Layer (`data/`):** Owns DataStore persistence, `PackageManager` queries (text-only app metadata), and live permission checks/intents.
* **Enforcement & Scheduling Layer (`service/`):** Owns the foreground app-blocker loop, transient `#000000` overlay shield, reboot restoration, and local-midnight `WorkManager` chaining.
* **Monetization / Toll Layer (`ads/`):** Owns the escalating `N`-ad state machine, AdMob preloading/display lifecycle, and `60s × N` offline fallback countdown.

---

## 3. Package & File Structure

```text
app/src/main/java/com/example/dumbphone/
├── DumbPhoneApp.kt                          # Application entry: MobileAds init, repo graph, WorkManager scheduling
├── MainActivity.kt                          # SingleTask HOME host, edge-to-edge #000000 window, Back guard, Activity ad binding
├── data/
│   ├── preferences/
│   │   └── LockPreferencesRepository.kt     # DataStore schema, LockState, LockTimerMath, atomic state mutations
│   ├── apps/
│   │   └── InstalledAppsRepository.kt       # Launchable text-only AppInfo list, package monitor, dialer/SMS detection
│   └── permissions/
│       └── PermissionChecker.kt             # Live checks & settings Intents for Home, Usage Access, Overlay, Notifications
├── service/
│   ├── LockGuardPolicy.kt                   # Pure package allowlist / hard-block evaluator
│   ├── LockGuardService.kt                  # specialUse ForegroundService, 400ms UsageStats poll, 15s checkpoint, #000000 shield
│   ├── BootReceiver.kt                      # BOOT_COMPLETED recovery + DATE_CHANGED / TIME_SET midnight checks
│   └── MidnightResetWorker.kt               # Chained local-midnight OneTimeWorkRequest resetting dailyExitCount
├── ads/
│   ├── RewardedTollState.kt                 # Sealed toll states & pure EarlyExitTollEngine state machine
│   └── RewardedTollManager.kt               # AdMob RewardedAd loader/preloader, reward listener, 2-retry + 60s*N offline fallback
└── ui/
    ├── LauncherViewModel.kt                 # Central StateFlow coordinator & action dispatcher
    ├── theme/
    │   ├── Theme.kt                         # Strict #000000 AMOLED color palette (no dynamicColor)
    │   ├── Type.kt                          # System 12h/24h monospace tabular numerals + clean sans-serif typography
    │   └── Components.kt                    # Zero-shadow, zero-icon monochrome buttons, dividers, and pills
    ├── onboarding/
    │   └── OnboardingScreen.kt              # State 0: 3-step permission checklist + initial Favorites/Essentials picker
    ├── home/
    │   ├── HomeScreen.kt                    # State 1: Clock, exit-cost pill, favorites, swipe-up drawer, double-tap Quick-Dim
    │   ├── AppDrawerOverlay.kt              # Full-screen A-Z searchable text drawer with auto-focused search input
    │   └── StartLockBottomSheet.kt          # Presets (30m, 1h, 2h, 4h, Custom HH:MM) & permission-gated [ LOCK NOW ]
    ├── locked/
    │   ├── LockedHomeScreen.kt              # State 2: Live HH:MM:SS countdown, Essential Apps only, muted [ Exit Early ]
    │   └── EarlyExitFlowScreen.kt           # State 3: Confirm disclosure, Ad X of N progress, early-dismissal notice, 60s*N fallback
    └── settings/
        └── SettingsScreen.kt                # Unlocked-only: Favorites, Essentials, default duration, Quick-Dim toggle, permissions
```

---

## 4. State Machines

### A. App Navigation & Lockdown State Machine

```mermaid
stateDiagram-v2
    [*] --> State0_Onboarding: "onboardingCompleted == false"
    [*] --> State1_NormalHome: "onboardingCompleted == true and isLocked == false"
    [*] --> State2_DumbPhoneMode: "isLocked == true"

    State0_Onboarding --> State1_NormalHome: "Complete setup or Skip for now"
    State1_NormalHome --> AppDrawer: "Swipe up or tap Apps"
    AppDrawer --> State1_NormalHome: "Back, swipe down, or launch app"
    State1_NormalHome --> Settings: "Tap Settings"
    Settings --> State1_NormalHome: "Back"
    State1_NormalHome --> QuickDim: "Double-tap empty space (if enabled)"
    QuickDim --> State1_NormalHome: "Single tap anywhere"
    State1_NormalHome --> StartLockSheet: "Tap [ ENTER DUMB PHONE MODE ]"
    StartLockSheet --> State1_NormalHome: "Dismiss sheet"
    StartLockSheet --> State2_DumbPhoneMode: "All 3 permissions granted + [ LOCK NOW ]"

    State2_DumbPhoneMode --> State1_NormalHome: "elapsedRealtime >= lockEndElapsedRealtimeMs"
    State2_DumbPhoneMode --> State3_EarlyExit: "Tap [ Exit Early ]"
    State3_EarlyExit --> State2_DumbPhoneMode: "Stay Locked, Dismissed Early, or Leave Offline Fallback"
    State3_EarlyExit --> State1_NormalHome: "N ads rewarded OR 60s x N fallback completed"
```

### B. Early-Exit Rewarded-Ad & Offline Fallback State Machine

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Confirm: "Tap [ Exit Early ] (N = dailyExitCount + 1)"
    Confirm --> Idle: "Tap [ Stay Locked ]"
    Confirm --> LoadingAd: "Tap [ Start Watching (N Ads) ] (attempt = 1)"

    LoadingAd --> ReadyToWatch: "Ad loaded (currentAd = 1..N)"
    LoadingAd --> LoadingAd: "Load failed & attempt <= 2 (retry with backoff)"
    LoadingAd --> OfflineFallback: "3rd load attempt failed or offline (60s x N)"

    ReadyToWatch --> ShowingAd: "Tap [ Watch Ad X ]"
    ShowingAd --> DismissedEarly: "Ad closed & rewardEarned == false"
    ShowingAd --> ReadyToWatch: "rewardEarned == true & adsWatched < N (preloaded ready)"
    ShowingAd --> LoadingAd: "rewardEarned == true & adsWatched < N (preload pending)"
    ShowingAd --> Unlocked: "rewardEarned == true & adsWatched == N"

    DismissedEarly --> Idle: "Return to State 2 (dailyExitCount unchanged)"
    OfflineFallback --> Idle: "ON_PAUSE / screen off / Back (timer reset)"
    OfflineFallback --> Unlocked: "Countdown reaches 0s"
    Unlocked --> Idle: "isLocked = false, dailyExitCount += 1, stop LockGuardService"
```

---

## 5. Data Layer & Persistence Schema

All durable state is stored atomically in Jetpack `DataStore` (`dumb_phone_prefs`). Order-sensitive app lists (Favorites and Essentials) are stored as delimiter-separated package strings (e.g., `|`-joined, deduplicated) rather than `Set<String>` so the user's chosen list order is strictly preserved.

### DataStore Keys & Defaults

| Key | Type | Default | Purpose |
| :--- | :--- | :--- | :--- |
| `is_locked` | `Boolean` | `false` | Active Dumb Phone Mode flag |
| `lock_end_elapsed_ms` | `Long` | `0L` | `SystemClock.elapsedRealtime() + durationMs` deadline |
| `remaining_duration_ms` | `Long` | `0L` | Checkpointed remaining ms (updated every `15s` + on transitions) |
| `saved_boot_count` | `Int` | `-1` | `Settings.Global.BOOT_COUNT` snapshot to detect device reboots |
| `daily_exit_count` | `Int` | `0` | Successful early exits completed today (`00:00`–`23:59` local) |
| `last_reset_epoch_day` | `Long` | `LocalDate.now().toEpochDay()` | Epoch day of last counter reset |
| `onboarding_completed` | `Boolean` | `false` | Whether initial setup or skip occurred |
| `favorite_packages` | `String` | `""` | Ordered `|`-delimited Normal Mode favorites (up to 8; 6 during onboarding) |
| `essential_packages` | `String` | `""` | Ordered `|`-delimited Locked Mode essentials (up to 6; 4 during onboarding) |
| `default_duration_minutes` | `Int` | `60` | Default preset highlighted in Start Lock Sheet |
| `double_tap_dim_enabled` | `Boolean` | `true` | Enables double-tap AMOLED Quick-Dim on Normal Home Screen |

### Pure Domain Separations for Unit Testing
* **`LockTimerMath`:**
  * `computeRemainingMs(...)`: Computes `max(0L, lockEndElapsedRealtimeMs - currentElapsedRealtimeMs)` in the same boot session, or returns `savedRemainingMs` when `currentBootCount != savedBootCount` (before recalculating `lockEndElapsedRealtimeMs`).
  * `shouldResetDailyCounter(todayEpochDay, lastResetEpochDay)`: Returns `true` strictly when `todayEpochDay > lastResetEpochDay`.
* **`LockGuardPolicy`:** Evaluates package allow/block rules purely on strings.
* **`EarlyExitTollEngine`:** Pure deterministic state-transition engine driving confirmation, sequential `N`-ad progression, early-dismissal abort, retry counting, and `60s × N` fallback completion.

---

## 6. System Enforcement & Anti-Cheat Engineering

### 1. Non-Accessibility Foreground App Blocker (`LockGuardService`)
* **Service Type:** `android:foregroundServiceType="specialUse"` with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Focus timer enforcement and non-whitelisted app blocking during active Dumb Phone Mode." />`.
* **Notification:** Low-importance silent ongoing notification (`"Dumb Phone Mode Active"` with remaining time updated at 15-second checkpoints).
* **Polling Loop (`400ms`):**
  1. Reconciles remaining lock duration against `SystemClock.elapsedRealtime()`. If `<= 0`, executes `unlockNaturally()`, launches `MainActivity` to transition cleanly to State 1, and calls `stopSelf()`.
  2. Every ~15 seconds (37 ticks), writes `remainingDurationMs` to DataStore.
  3. Checks `LocalDate.now().toEpochDay()` for midnight rollover.
  4. Queries `UsageStatsManager.queryEvents(now - 5000L, now)` (advancing lookback cursor) for `ACTIVITY_RESUMED` / `MOVE_TO_FOREGROUND` events and updates `lastKnownForegroundPackage`. Maintaining `lastKnownForegroundPackage` avoids empty-event blind spots when a user remains inside a blocked app across poll ticks.
  5. Evaluates `LockGuardPolicy.isPackageAllowed(...)`.

### 2. Package Allowlist & Explicit Hard-Block Override
* **Explicit Hard-Block Override (evaluated first):**
  * `com.android.settings` (blocks changing Default Home app, force-stopping the service, or revoking Usage/Overlay permissions)
  * `com.android.vending` (Play Store)
  * `com.android.packageinstaller` & `com.google.android.packageinstaller`
* **Allowed Packages during Lockdown:**
  1. Own `applicationId` (`com.example.dumbphone` — also hosts `com.google.android.gms.ads.AdActivity` inside the same package for rewarded ads)
  2. User-selected **Essential Apps**
  3. Default Dialer & Emergency Calling stack (`TelecomManager.getDefaultDialerPackage()`, `com.android.server.telecom`, `com.android.phone`, `com.android.incallui`, `com.google.android.dialer`, `com.samsung.android.incallui`, `com.android.emergency`)
  4. `com.android.systemui` (lock screen, volume panel, status bar) and active IME keyboard package
* **All other packages** (browsers, social apps, third-party launchers, non-essential utilities) are blocked.

### 3. Instant `#000000` Anti-Flicker Overlay Shield + Bring-to-Front
When a blocked package is detected:
1. `LockGuardService` immediately attaches a full-screen `#000000` `TYPE_APPLICATION_OVERLAY` shield view via `WindowManager` (requires `SYSTEM_ALERT_WINDOW`), preventing the blocked app from rendering or accepting fast taps.
2. Simultaneously fires `MainActivity` with `Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP` (permitted under Android 10–15 Background Activity Launch exemptions because the app holds `SYSTEM_ALERT_WINDOW`).
3. A `500ms` timer (or `MainActivity.onResume` broadcast/callback) cleanly removes the overlay shield so the user lands seamlessly on `LockedHomeScreen`.
4. A `500ms` relaunch debounce prevents tight-loop intent storms during activity transition.

### 4. Tamper-Proof Timer & Reboot Survival (`BootReceiver`)
* **`BootReceiver`** listens for `ACTION_BOOT_COMPLETED`, `android.intent.action.QUICKBOOT_POWERON`, `ACTION_DATE_CHANGED`, `ACTION_TIME_CHANGED`, and `ACTION_TIMEZONE_CHANGED`.
* Uses `goAsync()` + coroutine IO scope:
  * Always runs `checkAndPerformMidnightReset()` and re-ensures `MidnightResetWorker` is scheduled.
  * On boot, reads `Settings.Global.BOOT_COUNT` and `isLocked`. If `isLocked && remainingDurationMs > 0`, updates `lockEndElapsedRealtimeMs = SystemClock.elapsedRealtime() + remainingDurationMs`, updates `savedBootCount`, starts `LockGuardService` (`startForegroundService`), and launches `MainActivity`.
  * **Secondary Defense:** Even if an OEM delays or suppresses `BOOT_COMPLETED`, `LockPreferencesRepository` checks `currentBootCount != savedBootCount` on any initial read (e.g., as soon as the user unlocks their phone and hits the default HOME launcher) and automatically restores `lockEndElapsedRealtimeMs` and starts `LockGuardService`.

### 5. Midnight Reset (`MidnightResetWorker`)
* Schedules a unique `OneTimeWorkRequest` (`ExistingWorkPolicy.REPLACE`) with `initialDelay` computed to `LocalDate.now().plusDays(1).atStartOfDay().plusSeconds(5)` in `ZoneId.systemDefault()`.
* On execution, updates `dailyExitCount = 0`, `dailyTempPassCount = 0`, and `lastResetEpochDay = LocalDate.now().toEpochDay()`, then immediately schedules the next day's worker.
* Paired with synchronous `checkAndPerformMidnightReset()` checks in `DumbPhoneApp.onCreate()`, `MainActivity.onResume()`, `LockGuardService` loop, and `BootReceiver` (`DATE_CHANGED` / `TIME_SET`).

### 6. Temporary App Pass (1 Free Emergency + 2 Ad-Unlocked 5m Passes / Day)
* Users may unlock **one** non-essential app for **5 minutes** (`TEMP_PASS_DURATION_MS = 300_000L`) during active lockdown without ending Dumb Phone Mode:
  * **1st pass of the day (`dailyTempPassCount == 0`):** Free emergency pass (0 ads). Immediately stores `tempPassPackage` + monotonic `tempPassEndElapsedRealtimeMs` and launches the app.
  * **2nd & 3rd passes of the day (`dailyTempPassCount in 1..2`):** User-initiated **1 Rewarded Ad** (or `60s` offline fallback) via `TollPurpose.TemporaryPass` in `EarlyExitFlowScreen`. Grants the 5-minute pass solely inside `OnUserEarnedRewardListener`.
  * **Daily Cap (`MAX_DAILY_TEMP_PASSES = 3`):** Prevents infinite ad-farming of blocked apps; resets to `0` at `00:00` local time.
* **Anti-Cheat Guarantee:** `LockGuardPolicy.isHardBlocked` permanently excludes `com.android.settings`, Play Store, and package installers from both the picker UI and temporary allowlist checks. Once the 5-minute monotonic timer expires (or on reboot), `LockGuardService` clears `tempPassPackage` and snaps focus back to `LockedHomeScreen`.

### 7. Daily Scheduled Dumb Phone Mode (`ScheduleMath` + `ScheduleStartWorker`)
* Users can enable a recurring **Daily Dumb Phone Schedule** in Settings (`scheduleStartMinutes`, `scheduleEndMinutes`, `scheduleDaysMask` Mon–Sun bitmask) supporting both same-day (`09:00–17:00`) and overnight (`22:00–07:00`) windows.
* `ScheduleStartWorker` schedules the next start window via `WorkManager` (`ExistingWorkPolicy.REPLACE`) and is also evaluated on app startup, reboot (`BootReceiver`), `MainActivity.onResume()`, and closing Settings.
* If the user pays an Early Exit toll during an active scheduled window, `suppressedScheduleWindowKey` prevents re-locking for the remainder of that specific window only; future windows activate normally.

---

## 7. AdMob Compliance & Offline Penalty Fallback

### AdMob Policy & Configuration
* **BuildConfig IDs (Debug / Development):**
  * App ID: `ca-app-pub-3940256099942544~3347511713`
  * Rewarded Ad Unit ID: `ca-app-pub-3940256099942544/5224354917`
* **Neutral Disclosure Rules:**
  * Before ad playback starts, displays:
    * `"Watch N ads to end Dumb Phone Mode early"` (or `"Watch 1 ad..."` when `N == 1`)
    * `"Next early exit today will require N + 1 ads. Counter resets at 12:00 AM."`
  * During multi-ad sequences (`N >= 2`), displays a clear `Ad X of N` header with an explicit `[ Watch Next Ad ]` tap between ads while ad `i + 1` preloads in the background.
  * Contains zero promotional/begging language (no *"support the developer"* or *"keep this app free"*).

### Strict Reward Verification & Early Dismissal
* A local `rewardEarnedForCurrentAd` boolean starts `false` before `rewardedAd.show(activity, listener)`.
* It becomes `true` **only** inside `OnUserEarnedRewardListener`.
* Inside `FullScreenContentCallback.onAdDismissedFullScreenContent()`:
  * If `!rewardEarnedForCurrentAd`: immediately cancels the remaining sequence, clears any preloaded ad, emits `DismissedEarly` (`"Ad closed early — phone remains locked"`), and returns to State 2 with `dailyExitCount` unchanged.
  * If `rewardEarnedForCurrentAd`: increments `adsWatched`. When `adsWatched == N`, calls `unlockEarlyAndIncrementExitCount()`, stops `LockGuardService`, and returns to State 1.

### Offline / No-Fill Time-Penalty Fallback (`60s × N`)
* If `RewardedAd.load()` fails (due to Airplane Mode, disabled data/Wi-Fi, or no-fill), `RewardedTollManager` retries up to **2 times** (3 total attempts with `1.5s` / `3.0s` delay; skips waiting if `ConnectivityManager` reports no active internet capability).
* Once retries are exhausted, transitions to `OfflineFallback(requiredAds = N, totalSeconds = 60 * N, remainingSeconds = 60 * N)`:
  * `EarlyExitFlowScreen` attaches `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` to prevent idle screen timeout during legitimate waiting.
  * Observing `Lifecycle.Event.ON_PAUSE` (user navigates away, opens recents, or manually presses power to lock screen) or pressing Back cancels the fallback timer, resets progress, and returns immediately to State 2.
  * When `remainingSeconds` hits `0`, unlocks the phone (`isLocked = false`, `dailyExitCount += 1`), stops `LockGuardService`, and transitions to State 1.

---

## 8. UI/UX Monochrome Design System

### Color Tokens
Supports **Dark** (`#000000` AMOLED, default), **Light** (`#FFFFFF` high-contrast e-ink monochrome), and **System** appearance modes via `MonoTheme.colors`, with matching dynamic status/navigation bar styles and overlay shield colors:

| Token | Dark Hex | Light Hex | Usage |
| :--- | :--- | :--- | :--- |
| `background` | `#000000` | `#FFFFFF` | Screen, sheet, drawer, and system bar backgrounds |
| `foreground` | `#FFFFFF` | `#000000` | Clock, primary app labels, primary borders, active text |
| `muted` | `#888888` | `#666666` | Date, exit-cost pill, secondary hints, muted `[ Exit Early ]` |
| `hairline` | `#222222` | `#DDDDDD` | 1dp dividers, subtle outlines, inactive chip borders |
| `alert` | `#FF5555` | `#CC2222` | Early-exit confirmation warning, early-dismissal notice, missing permission alert |

### Launcher Modes (`Always-On` vs `Focus-Only`)
* **`Always-On`:** Replaces the system Default Home App 24/7 (`ROLE_HOME`). Unlocked `Exit` opens Android's Home App switcher.
* **`Focus-Only`:** Keeps the user's regular phone launcher as Android's Default Home App (requiring only Usage Access + Display Over Other Apps). While a timer or schedule is active, `LockGuardService` blocks the regular launcher too; as soon as the timer ends or early exit completes, Dumb Phone stops guarding and automatically returns the user to their regular launcher.

### Typography & Component Rules
* **Clock & Timers:** `FontFamily.Monospace` with `fontFeatureSettings = "tnum"` (tabular numerals) so countdown digits never jitter horizontally; clock respects `DateFormat.is24HourFormat(context)`.
* **App Names & Controls:** Clean `FontFamily.SansSerif`, generous `20dp–24dp` vertical touch spacing, zero icons anywhere in the launcher, zero shadows (`elevation = 0.dp`), zero gradients.
* **Gestures:**
  * Vertical drag up on Normal Home Screen → opens A–Z App Drawer with auto-focused monochrome search bar.
  * Double-tap empty space on Normal Home Screen → toggles **AMOLED Quick-Dim** (`#000000` overlay lowering `window.attributes.screenBrightness = 0.01f`; single tap restores brightness and dismisses).
  * System Back button on Normal Home / Locked Home → consumed (no-op) so Android never animates back to another launcher.

---

## 9. Known Platform Edge Cases & Mitigations

| Edge Case | Mitigation |
| :--- | :--- |
| **User has 0 Essential Apps configured** | `LockedHomeScreen` always guarantees a fallback `Phone` entry launching the default dialer/emergency dialer so emergency calls remain 1-tap accessible. |
| **Android 10+ Background Activity Launch (BAL) restrictions** | Holding `SYSTEM_ALERT_WINDOW` grants BAL exemption for `LockGuardService` to launch `MainActivity`; the `#000000` overlay shield covers any transition delay. |
| **OEM aggressive battery killers** | `LockGuardService` runs as `specialUse` foreground service + `START_STICKY`; onboarding/settings can optionally surface battery-unrestricted status without blocking functionality. |
| **User drags notification shade to tap a notification while locked** | `com.android.systemui` is permitted while pulling the shade; the moment the tapped notification opens a non-essential app (e.g., WhatsApp/Instagram), `UsageStatsManager` reports that package within `<= 400ms` and `LockGuardService` snaps the screen back to `MainActivity`. |
| **User taps an AdMob ad CTA to open Play Store / Browser during early exit** | `MainActivity` is paused without reward earned; if user closes/backgrounds ad before earning reward, reward is not granted and `LockGuardService` blocks the external app if they linger or return without completing the ad. |
