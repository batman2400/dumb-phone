# Google Play Store Publishing Guide — Dumb Phone (`dev.uvaram.dumbphone`)

Your codebase is prepped for Google Play (`applicationId = "dev.uvaram.dumbphone"`, `targetSdk = 36`, R8 minification, release upload keystore, Google UMP GDPR consent, and `QUERY_ALL_PACKAGES` removed).

Follow these **6 steps in order** to go live on Google Play.

---

## Step 1 — Back Up Your Release Keystore (Critical!)

A release upload keystore was generated at:
- `keystore/dumbphone-upload.jks`
- Credentials are stored in `release.properties`

Both are gitignored so secrets never leak. **Copy `keystore/dumbphone-upload.jks` and `release.properties` to a secure backup** (password manager or encrypted cloud drive). If you lose the keystore, you will have to request a Play App Signing upload-key reset from Google Support before you can push future app updates.

---

## Step 2 — Host Your Privacy Policy (Free via GitHub Pages)

Google Play **requires** a live, public Privacy Policy URL before submission. A ready-to-host page is already at `docs/privacy-policy.html`.

1. Open `docs/privacy-policy.html` and replace both occurrences of `[YOUR_SUPPORT_EMAIL]` with your real support email address.
2. Push this project to a **public GitHub repository** (remember: `keystore/` and `release.properties` are already ignored by `.gitignore`).
3. On GitHub: go to your repo **Settings → Pages**:
   - **Source**: `Deploy from a branch`
   - **Branch**: `main` (or `master`), folder: `/docs`
   - Click **Save**.
4. Wait ~1–2 minutes until GitHub shows your live URL, e.g.:
   `https://<your-username>.github.io/<repo-name>/privacy-policy.html`
5. Open `release.properties` and paste that URL into `PRIVACY_POLICY_URL=...`.

---

## Step 3 — Set Up Google AdMob & Paste Real Ad IDs

Right now `release.properties` uses Google's **test AdMob IDs** so you can build and verify locally. You **must** replace them with your real AdMob IDs before uploading to Play Store.

1. Go to [admob.google.com](https://admob.google.com/) and sign in with your Google account.
2. Click **Apps → Add app**:
   - Platform: **Android**
   - Is the app listed on a supported app store?: **No** (you'll link it after publishing)
   - App name: `Dumb Phone`
3. Copy your **AdMob App ID** (looks like `ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY`).
4. Inside your new app in AdMob, go to **Ad units → Add ad unit → Rewarded**:
   - Name it e.g. `Early Exit Rewarded`
   - Copy the **Ad unit ID** (looks like `ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ`).
5. **Configure GDPR Consent (required for EEA/UK/Switzerland):**
   - In AdMob left sidebar, go to **Privacy & messaging → GDPR (European regulations) → Create message**.
   - Select your `Dumb Phone` app, paste your Privacy Policy URL from Step 2, and publish the message. (The UMP SDK is already wired into the app and will automatically show this form in EEA/UK/Switzerland!)
6. Open `release.properties` and replace the two test IDs:
   ```properties
   ADMOB_APP_ID=ca-app-pub-YOUR_REAL_APP_ID
   ADMOB_REWARDED_AD_UNIT_ID=ca-app-pub-YOUR_REAL_REWARDED_UNIT_ID
   PRIVACY_POLICY_URL=https://<your-username>.github.io/<repo-name>/privacy-policy.html
   ```
7. *(Optional, recommended once live)* Create `docs/app-ads.txt` with the single line AdMob gives you under **Apps → View all apps → app-ads.txt** so advertisers verify your inventory.

---

## Step 4 — Build Your Final Signed Release `.aab`

Run this command in the project root after updating `release.properties`:

```powershell
.\gradlew.bat bundleRelease
```

Check the build output:
- Confirm the **"WARNING: Release build is using Google TEST AdMob IDs"** message is **no longer printed**.
- Your uploadable Android App Bundle is at:
  `app\build\outputs\bundle\release\app-release.aab`
- Keep `app\build\outputs\mapping\release\mapping.txt` if you want to upload/archive symbols (Play Console also embeds metadata or lets you upload the mapping file under Release → App bundle details for deobfuscated crash stack traces).

---

## Step 5 — Fill Out Google Play Console

Go to [play.google.com/console](https://play.google.com/console/) → **Create app**:
- **App name**: `Dumb Phone`
- **Default language**: English (United States)
- **App or game**: App
- **Free or paid**: Free
- Accept Developer Program Policies and US export laws → **Create app**.

Then complete every section under **Dashboard / App content**:

### 5.1 App Content Forms
1. **Privacy policy**: Paste your live URL from Step 2.
2. **App access**: Select **"All functionality in my app is available without any access restrictions"** (no login required).
   - Also add **Reviewer Instructions** in the release notes / reviewer box:
     > "To test Dumb Phone Mode: complete onboarding (or tap Skip setup), tap 'Start Dumb Phone Mode' on Home, grant Usage Access and Display Over Other Apps, select a duration, and tap 'Lock Now'. To exit early during testing: tap 'End Early' at the bottom of the locked screen and either watch the rewarded ad(s) or use the offline 60-second wait fallback."
3. **Ads**: Select **"Yes, my app contains ads"**.
4. **Content rating (IARC)**: Fill out the questionnaire (Utility/Productivity app, no violence/sexual/gambling/user-generated content → typically rated **Everyone / PEGI 3**).
5. **Target audience and content**: Select **13–15, 16–17, and 18 and over** (or **18 and over** only) — **do NOT select under 13**, or Google Families Policy will restrict AdMob.
6. **News app / COVID-19 / Financial / Government / Health**: Select **No** for all.

### 5.2 Data Safety Form
- **Does your app collect or share any of the required user data types?** → **Yes** (because Google AdMob SDK collects standard ad/diagnostic data).
- **Is all of the user data collected by your app encrypted in transit?** → **Yes**.
- **Do you provide a way for users to request that their data is deleted?** → Explain that no account or server data is stored; uninstalling/clearing app data deletes all local data (or select "No user accounts" where prompted).
- **Data types to declare (for Google AdMob SDK)**:
  - **Location → Approximate location**: Collected, Shared, Ephemeral/Analytics/Advertising.
  - **App activity → App interactions**: Collected, Shared, Analytics/Advertising.
  - **App info and performance → Crash logs** & **Diagnostics**: Collected, Shared, Analytics.
  - **Device or other IDs → Device or other IDs**: Collected, Shared, Advertising/Analytics.
- **Note**: Your Usage Access checks, Essential Apps list, schedule, and profile name stay **100% on-device** and are **never** collected or shared off the device.

### 5.3 Foreground Service (`specialUse`) Declaration
Because `LockGuardService` uses `foregroundServiceType="specialUse"`, Play Console will show a **Foreground service permissions** form:
- **Use case description (copy/paste)**:
  > "Dumb Phone uses a specialUse foreground service only during active, user-initiated focus lock sessions to monitor the current foreground app locally via UsageStatsManager and redirect distracting non-essential apps back to the minimalist focus screen while showing a persistent countdown notification."
- **Video link**: Record a ~30-second phone screen recording (upload to YouTube as **Unlisted** or Google Drive with link access) showing:
  1. Tapping **Start Dumb Phone Mode → Lock Now**.
  2. The **persistent countdown notification** in the shade (`Dumb Phone Mode Active`).
  3. Opening a non-essential app and Dumb Phone immediately blocking it and returning to the locked screen.
  4. Exiting Dumb Phone Mode early (or timer ending) and the foreground service stopping.

### 5.4 Store Listing Assets & Copy
Go to **Grow users → Store presence → Main store listing**:
- **App name**: `Dumb Phone`
- **Short description (76 / 80 chars)**:
  `Minimalist monochrome launcher & app blocker for calm, distraction-free focus.`
- **Full description**:
  ```text
  Turn your smartphone into a calm, distraction-free dumb phone.

  Dumb Phone is a minimalist monochrome launcher and focus locker built to help you break autopilot scrolling and stay present.

  KEY FEATURES
  • Distraction-Free Monochrome Home: Clean text-only interface with clock, date, and up to 6 Essential Apps—no colorful icons or noisy feeds.
  • Focus Lock Sessions: Lock out non-essential apps for 30m, 1h, 2h, 4h, or a custom duration.
  • Daily Focus Schedule: Automatically activate Dumb Phone Mode during work, study, or evening wind-down hours.
  • Always-On or Focus-Only Mode: Use Dumb Phone as your everyday minimalist home launcher, or keep your regular launcher and switch only during focus sessions.
  • Mindful Friction for Early Exit: Need to unlock early or take a 5-minute temporary pass? Complete an escalating rewarded-ad toll (or 60s × N calm wait fallback when offline) so impulsive exits require real intention.
  • AMOLED Quick-Dim: Double-tap empty space on Home for an instant pure-black screen rest.
  • Private by Design: Your app usage checks, schedules, and Essential Apps never leave your device.
  ```
- **App icon (512×512 PNG)**: Upload `app/src/main/ic_launcher-playstore.png`.
- **Feature graphic (1024×500 PNG/JPG)**: Create a clean black-and-white 1024×500 banner with "Dumb Phone" and a minimalist tagline (Canva/Figma works great).
- **Phone screenshots (at least 2, recommended 4–6)**: Capture screenshots on your phone/emulator of:
  1. Onboarding / Minimalist Home screen
  2. Start Dumb Phone Mode sheet
  3. Locked Home screen with countdown
  4. Daily Schedule & Settings screen

---

## Step 6 — Closed Testing & Production Launch

1. Under **Testing → Closed testing**, create a track and upload `app\build\outputs\bundle\release\app-release.aab` (also upload `app\build\outputs\mapping\release\mapping.txt` if prompted for deobfuscation).
2. **If your Google Play Developer account is a personal account created after Nov 2023**:
   - Google requires **12 testers opted-in continuously for 14 days** in Closed Testing before unlocking **Apply for Production**.
   - Share your Closed Testing opt-in link with 12+ friends/testers (using a Google Group or email list) and ask them to install and open the app.
3. Once Closed Testing meets Google's requirement (or immediately if you have an organization/older account), go to **Production → Create new release**, promote or upload your verified `.aab`, and submit for Google Play review (usually 1–7 days).
