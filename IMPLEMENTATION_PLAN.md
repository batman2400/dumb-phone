# Implementation Plan: Minimalist Timed Dumb-Phone Launcher (Android)

## 1. Locked-In Product & Engineering Decisions

All open design questions have been resolved and locked in:

| Area | Decision |
| :--- | :--- |
| **App Identity & SDK** | App name `"Dumb Phone"`, package/applicationId `com.example.dumbphone`, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 35` |
| **Permission Gating** | State 0 guided 3-step checklist (Default Home, Usage Access, Display Over Other Apps + API 33+ Notifications) with a muted `"Skip for now"`, while `[ LOCK NOW ]` is **hard-blocked** until all 3 core permissions are granted |
| **App Blocking Visuals** | Instant `#000000` `TYPE_APPLICATION_OVERLAY` shield (~500ms) + immediate `MainActivity` bring-to-front (zero flicker, blocks fast taps in Settings) |
| **Early-Exit Ad Flow** | Preload ad `i + 1` in background; show `Ad X of N` progress screen with explicit `[ Watch Next Ad ]` tap; unbounded daily escalation (`1, 2, 3, 4...`) |
| **Offline Fallback (`60s × N`)** | Keep screen awake (`FLAG_KEEP_SCREEN_ON`) while viewing the fallback screen; manually locking or leaving the screen (`ON_PAUSE`) resets the timer and returns to Locked Mode |
| **Double-Tap Gesture** | **AMOLED Quick-Dim** overlay (pure `#000000` screen at minimum brightness, single tap to wake; zero extra permissions, toggleable in Settings) |
| **Clock & Typography** | Follow system 12h/24h setting (crisp `HH:mm` / `h:mm`), monospace tabular numerals (`tnum`) for clock & timers, clean geometric `FontFamily.SansSerif` for app names |
| **Verification Scope** | Full JVM unit tests + `assembleDebug` + boot `Pixel_9_Pro` emulator to install, verify UI/flows, and capture screenshots |

---

## 2. Tech Stack & Exact Dependencies

* **Build System:** Gradle Kotlin DSL (`build.gradle.kts`) + Version Catalog (`gradle/libs.versions.toml`) + Gradle Wrapper (`8.x` / JDK 17)
* **Core Libraries:**
  * `androidx.core:core-ktx`
  * `androidx.activity:activity-compose`
  * `androidx.lifecycle:lifecycle-runtime-compose` & `androidx.lifecycle:lifecycle-viewmodel-compose`
  * Jetpack Compose BOM + `androidx.compose.ui:ui`, `androidx.compose.foundation:foundation`, `androidx.compose.material3:material3`
  * `androidx.datastore:datastore-preferences`
  * `androidx.work:work-runtime-ktx`
  * `com.google.android.gms:play-services-ads` (AdMob Rewarded Ads)
* **Testing Libraries:**
  * `junit:junit`
  * `org.jetbrains.kotlinx:kotlinx-coroutines-test`

---

## 3. Phased Build Breakdown

### Phase 0: Repository Setup & Gradle Project Scaffold
**Files to create:**
* `.gitignore` (standard Android/Gradle/IDE ignores, keeping Gradle wrapper intact)
* `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat`
* `gradle/libs.versions.toml`
* `settings.gradle.kts` & `build.gradle.kts`
* `gradle.properties` (AndroidX, Kotlin style, Compose non-transitive R classes)
* `app/build.gradle.kts` (defines `BuildConfig.ADMOB_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"` and manifest placeholder/value for `ca-app-pub-3940256099942544~3347511713`)
* `app/src/main/AndroidManifest.xml`
* `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml` (`Theme.DumbPhone` pure `#000000` splash/window background)

**Manifest Requirements:**
* Permissions: `PACKAGE_USAGE_STATS` (`tools:ignore="ProtectedPermissions"`), `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `QUERY_ALL_PACKAGES`, `INTERNET`, `ACCESS_NETWORK_STATE`.
* `<queries>` block for `ACTION_MAIN` + `CATEGORY_LAUNCHER` (and `ACTION_DIAL`).
* `MainActivity`: `launchMode="singleTask"`, `clearTaskOnLaunch="true"`, `stateNotNeeded="true"`, `excludeFromRecents="true"`, `windowSoftInputMode="adjustResize"`, intent filters for `HOME`+`DEFAULT` and `LAUNCHER`.
* `LockGuardService`: `exported="false"`, `foregroundServiceType="specialUse"`, `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" ... />`.
* `BootReceiver`: `exported="true"` with `BOOT_COMPLETED`, `QUICKBOOT_POWERON`, `DATE_CHANGED`, `TIME_SET`, `TIMEZONE_CHANGED`.

**Acceptance Criteria:** Empty Compose skeleton compiles cleanly with `./gradlew assembleDebug`.

---

### Phase 1: Data, Preferences & Permissions Layer
**Files to create:**
* `app/src/main/java/com/example/dumbphone/data/preferences/LockPreferencesRepository.kt`
  * Defines `LockState` immutable model.
  * Defines pure `LockTimerMath` object (`computeRemainingMs`, `shouldResetDailyCounter`, `formatCountdownHms`).
  * Implements DataStore persistence with order-preserving `|`-delimited package lists.
  * Implements atomic mutations: `startLockSession`, `updateRemainingDuration`, `unlockNaturally`, `unlockEarlyAndIncrementExitCount`, `restoreAfterRebootIfNeeded`, `checkAndPerformMidnightReset`, `completeOnboarding`, `setFavoritePackages`, `setEssentialPackages`, `setDefaultDurationMinutes`, `setDoubleTapDimEnabled`.
* `app/src/main/java/com/example/dumbphone/data/apps/InstalledAppsRepository.kt`
  * Defines `AppInfo(packageName: String, label: String)` (strictly zero icon bitmaps/drawables).
  * Queries `PackageManager.queryIntentActivities` for launchable apps, excludes self, deduplicates, sorts A–Z case-insensitively.
  * Exposes `appsFlow: StateFlow<List<AppInfo>>` auto-refreshed on package install/remove/change broadcasts.
  * Resolves default Dialer (`TelecomManager`), default SMS (`Telephony.Sms`), Camera, and Maps defaults for onboarding pre-selection.
  * Implements `launchApp(packageName)` and `launchEmergencyDialer()`.
* `app/src/main/java/com/example/dumbphone/data/permissions/PermissionChecker.kt`
  * Defines `PermissionStatus(isDefaultHome, hasUsageAccess, hasOverlayPermission, hasNotificationPermission)` with computed `allCoreGranted`.
  * Implements live checks and system `Intent` builders (`ACTION_HOME_SETTINGS`, `ACTION_USAGE_ACCESS_SETTINGS`, `ACTION_MANAGE_OVERLAY_PERMISSION`).

**Acceptance Criteria:** Repository state persists across process death; `LockTimerMath` passes all unit tests; `PermissionChecker` accurately reflects live Android permission toggles.

---

### Phase 2: Lockdown Guard, Reboot Survival & Midnight Reset
**Files to create:**
* `app/src/main/java/com/example/dumbphone/service/LockGuardPolicy.kt`
  * Pure `isPackageAllowed(packageName, ownPackage, essentialPackages, defaultDialerPackage, activeImePackage): Boolean`.
  * Enforces explicit hard-block override (`com.android.settings`, `com.android.vending`, `com.android.packageinstaller`, `com.google.android.packageinstaller`) before allowlist checks.
* `app/src/main/java/com/example/dumbphone/service/LockGuardService.kt`
  * Persistent `specialUse` Foreground Service with low-importance notification channel.
  * `400ms` coroutine polling loop:
    1. Checks `LockTimerMath.computeRemainingMs`; unlocks and stops service at `0`.
    2. Checkpoints `remainingDurationMs` every `15s` (~37 ticks) and updates notification text.
    3. Polls `UsageStatsManager.queryEvents()` updating `lastKnownForegroundPackage`.
    4. On blocked package detection (debounced 500ms), displays transient `#000000` `TYPE_APPLICATION_OVERLAY` shield (~500ms) and fires `MainActivity` to front (`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_SINGLE_TOP`).
  * Registers dynamic `ACTION_DATE_CHANGED` / `ACTION_TIME_CHANGED` receiver for immediate midnight reset checks.
  * Cleans up overlay shield and coroutines deterministically in `onDestroy()`.
* `app/src/main/java/com/example/dumbphone/service/BootReceiver.kt`
  * Uses `goAsync()` + coroutine IO scope to run `checkAndPerformMidnightReset()`, schedule `MidnightResetWorker`, and call `restoreAfterRebootIfNeeded()`—restarting `LockGuardService` + `MainActivity` if `isLocked == true`.
* `app/src/main/java/com/example/dumbphone/service/MidnightResetWorker.kt`
  * `CoroutineWorker` executing `checkAndPerformMidnightReset()` and chaining the next `OneTimeWorkRequest` to `00:00:05` next local day (`ExistingWorkPolicy.REPLACE`).

**Acceptance Criteria:** Opening `Settings` or any non-essential app during Dumb Phone Mode triggers the `#000000` shield and snaps back to `MainActivity` within ~400ms; rebooting while locked resumes the exact remaining duration.

---

### Phase 3: AdMob Rewarded Toll Engine & Offline Fallback
**Files to create:**
* `app/src/main/java/com/example/dumbphone/ads/RewardedTollState.kt`
  * Sealed `RewardedTollState` (`Idle`, `Confirm`, `LoadingAd`, `ReadyToWatch`, `ShowingAd`, `DismissedEarly`, `OfflineFallback`, `Unlocked`).
  * Pure `EarlyExitTollEngine` state machine driving `N = dailyExitCount + 1`, retry tracking (max 2 retries = 3 attempts), preloaded-ad readiness, `OnUserEarnedReward` strict gating, early-dismissal abort, and `60s × N` fallback completion/reset.
* `app/src/main/java/com/example/dumbphone/ads/RewardedTollManager.kt`
  * Manages `RewardedAd.load()` with `BuildConfig.ADMOB_REWARDED_AD_UNIT_ID`.
  * Preloads ad `i + 1` in background while ad `i` plays.
  * Hooks `FullScreenContentCallback` + `OnUserEarnedRewardListener`.
  * Checks `ConnectivityManager` to fail fast into retry/offline fallback when Airplane Mode or no network is active.
  * Drives the `60s × N` fallback 1-second ticker and exposes `onFallbackPaused()` so `ON_PAUSE` resets the timer and returns to State 2.

**Acceptance Criteria:** AdMob test rewarded ads play sequentially (`Ad 1 of N`, `Ad 2 of N`, ...); early close returns to State 2 without unlocking; Airplane Mode enters the `60s × N` fallback and resets if backgrounded/locked.

---

### Phase 4: Strict Monochrome Theme & ViewModel
**Files to create:**
* `app/src/main/java/com/example/dumbphone/ui/theme/Theme.kt` (AMOLED `#000000` / `#FFFFFF` / `#888888` / `#222222` / `#FF5555` tokens, `DumbPhoneTheme`)
* `app/src/main/java/com/example/dumbphone/ui/theme/Type.kt` (tabular monospace numerals + sans-serif text styles)
* `app/src/main/java/com/example/dumbphone/ui/theme/Components.kt` (`MonoPrimaryButton`, `MonoOutlinedButton`, `MonoMutedAction`, `MonoHairlineDivider`, `MonoStatusPill`)
* `app/src/main/java/com/example/dumbphone/ui/LauncherViewModel.kt`
  * Exposes `uiState: StateFlow<LauncherUiState>`.
  * Runs 1-second ticker for clock (`DateFormat.is24HourFormat`) and locked countdown.
  * Coordinates onboarding completion, app launching, lock start (with permission gate), early exit sequence, settings mutations, and Quick-Dim toggle.
* `app/src/main/java/com/example/dumbphone/DumbPhoneApp.kt`
  * Initializes `MobileAds.initialize(this)`, constructs singleton repositories & `RewardedTollManager`, schedules `MidnightResetWorker`, and triggers initial midnight reset check.

---

### Phase 5: UI Flows (States 0, 1, 2, 3 & Settings)
**Files to create:**
* `app/src/main/java/com/example/dumbphone/ui/onboarding/OnboardingScreen.kt` (State 0)
  * Monochrome 3-step permission checklist + Android 13+ notification toggle + Favorites (up to 6) and Essentials (up to 4) multi-select pickers + `[ Continue ]` / muted `Skip for now`.
* `app/src/main/java/com/example/dumbphone/ui/home/HomeScreen.kt` (State 1)
  * Clock (`HH:mm`), Date (`EEE, MMM d`), `Next early exit cost: N ad(s)` pill, vertical plain-text pinned favorites (5–8), `[ ENTER DUMB PHONE MODE ]`, `Apps`, `Settings`, swipe-up gesture for drawer, double-tap empty space for **AMOLED Quick-Dim** overlay.
* `app/src/main/java/com/example/dumbphone/ui/home/AppDrawerOverlay.kt`
  * Full-screen `#000000` A–Z app list with auto-focused monochrome search bar and letter section headers.
* `app/src/main/java/com/example/dumbphone/ui/home/StartLockBottomSheet.kt`
  * Duration chips (`30m`, `1h`, `2h`, `4h`, `Custom HH:MM`), inline hour/minute stepper, permission status warning with inline grant buttons if any of the 3 core permissions are missing, and `[ LOCK NOW ]`.
* `app/src/main/java/com/example/dumbphone/ui/locked/LockedHomeScreen.kt` (State 2)
  * Live `HH:MM:SS remaining` countdown + current clock, Essential Apps plain-text list (plus guaranteed fallback `Phone` button if empty), and muted `[ Exit Early ]`.
* `app/src/main/java/com/example/dumbphone/ui/locked/EarlyExitFlowScreen.kt` (State 3)
  * Neutral AdMob-compliant confirmation view, `Ad X of N` progress screen with `[ Watch Next Ad ]` / loading state, early-dismissal notice (`"Ad closed early — phone remains locked"`), and unskippable `60s × N` offline penalty view (`FLAG_KEEP_SCREEN_ON` + `ON_PAUSE` reset observer).
* `app/src/main/java/com/example/dumbphone/ui/settings/SettingsScreen.kt`
  * Unlocked-only monochrome screen to edit Favorites (up to 8), Essentials (up to 6), Default Duration, Double-Tap Quick-Dim toggle, and live Permission Health diagnostics.
* `app/src/main/java/com/example/dumbphone/MainActivity.kt`
  * Edge-to-edge pure `#000000` status/navigation bars, `OnBackPressedCallback` consuming Back on root launcher screens, `onResume()` permission + midnight reset + lock-service sync, and `Activity` binding for `RewardedTollManager`.

---

### Phase 6: Automated JVM Unit Tests
**Files to create under `app/src/test/java/com/example/dumbphone/`:**
1. **`LockTimerMathTest.kt`**
   * Remaining time calculated via `elapsedRealtime` ignores forward/backward wall-clock changes.
   * Reboot detection (`currentBootCount != savedBootCount`) restores from `savedRemainingMs` instead of resetting or prematurely expiring.
   * Midnight rollover resets `dailyExitCount` only when `todayEpochDay > lastResetEpochDay`, never on backward clock manipulation.
2. **`LockGuardPolicyTest.kt`**
   * Allows own package, user essentials, default dialer, telecom, `com.android.systemui`, and active IME.
   * Hard-blocks `com.android.settings`, `com.android.vending`, package installers, Chrome/browsers, and non-essential apps—even if accidentally passed in lists.
3. **`EarlyExitTollEngineTest.kt`**
   * Escalation math: `dailyExitCount = 0 -> 1 ad`, `1 -> 2 ads`, `2 -> 3 ads`.
   * Early dismissal aborts without incrementing `dailyExitCount`.
   * Full `N` rewards unlock and increment `dailyExitCount`.
   * 3 consecutive load failures enter `OfflineFallback(60 * N)`; `ON_PAUSE` reset cancels fallback without unlocking; completing countdown unlocks and increments `dailyExitCount`.

---

### Phase 7: Build & `Pixel_9_Pro` Emulator Verification
1. **Run unit tests and build APK:**
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
2. **Boot & deploy to `Pixel_9_Pro` AVD:**
   * Start emulator via `android emulator start` (`Pixel_9_Pro`).
   * Install `app\build\outputs\apk\debug\app-debug.apk` via `android install`.
   * Grant Usage Access & Overlay permissions via Settings UI (or `adb shell appops`) and set Dumb Phone as Default Home.
3. **Verify live flows & capture screenshots (`android screen capture` + `android layout`):**
   * **State 0 (Onboarding):** Checklist + initial selection.
   * **State 1 (Normal Home):** Clock, exit-cost pill, favorites, swipe-up A–Z drawer search, Start Lock bottom sheet, double-tap Quick-Dim.
   * **State 2 (Locked Mode):** Live countdown, restricted Essentials, launch `Settings` via `adb` / shade and verify `LockGuardService` snaps back to `MainActivity` within ~400ms.
   * **State 3 (Early Exit):** Confirm disclosure, test Google AdMob test rewarded ad playback + early dismissal, and Airplane Mode `60s × N` fallback + `ON_PAUSE` reset.
   * **Midnight & Reboot Checks:** Verify `LockPreferencesRepository` reboot recovery via simulated boot or `adb reboot` and date-change reset check.

---

### Phase 8: Git & GitHub Workflow (`origin` Connected)
Remote `origin` (`https://github.com/batman2400/dumb-phone.git`) is already configured on branch `main`. Recommended commit cadence during implementation:
1. `docs: add architecture and implementation plan` (`ARCHITECTURE.md`, `IMPLEMENTATION_PLAN.md`)
2. `chore: scaffold Kotlin Jetpack Compose Android project` (Phase 0)
3. `feat(data): add LockPreferencesRepository, InstalledAppsRepository, and PermissionChecker` (Phase 1)
4. `feat(service): add LockGuardService, BootReceiver, and MidnightResetWorker` (Phase 2)
5. `feat(ads): add escalating RewardedTollManager and 60s*N offline fallback` (Phase 3)
6. `feat(ui): implement pure AMOLED monochrome launcher, lockdown, and early-exit screens` (Phases 4–5)
7. `test: add JVM unit tests for timer math, guard policy, and ad-toll state machine` (Phase 6)

---

## 4. Final Verification Checklist

- [ ] Zero `AccessibilityService` usage anywhere in manifest or Kotlin source
- [ ] Pure `#000000` AMOLED monochrome theme with zero app icons, zero gradients, and zero shadows
- [ ] Onboarding guides Default Home, Usage Access, Overlay, Notifications + up to 6 Favorites & 4 Essentials
- [ ] `[ LOCK NOW ]` hard-blocked until all 3 core permissions are granted
- [ ] Normal Launcher supports 5–8 Favorites, swipe-up A–Z auto-focused drawer, Settings, and double-tap Quick-Dim
- [ ] `LockGuardService` (`specialUse`) polls every `400ms`, checkpoints every `15s`, and shields + blocks `Settings` / non-essentials
- [ ] `elapsedRealtime()` + `BOOT_COUNT` survives device reboots and ignores clock tampering
- [ ] Midnight reset (`00:00` local) resets `dailyExitCount = 0` and `dailyTempPassCount = 0` via `WorkManager`, lifecycle, and broadcast checks
- [ ] Temporary App Pass grants 1 free 5-minute emergency pass/day + up to 2 single-ad 5-minute passes/day while keeping `Settings` / Play Store hard-blocked
- [ ] Daily Scheduled Dumb Phone Mode auto-activates during configured hours & days (same-day or overnight) and suppresses re-lock only for the current window after an early exit
- [ ] Appearance supports monochrome Dark (`#000000`), Light (`#FFFFFF`), and System modes; Launcher Mode supports Always-On and Focus-Only (auto-exiting to regular launcher when timer ends)
- [ ] Early exit discloses `N = dailyExitCount + 1` neutrally, enforces sequential rewarded ads (`Ad X of N`), aborts on early dismiss, and falls back to `60s × N` (`FLAG_KEEP_SCREEN_ON`, `ON_PAUSE` reset) when offline
- [ ] All JVM unit tests pass and `Pixel_9_Pro` emulator verification completes cleanly
