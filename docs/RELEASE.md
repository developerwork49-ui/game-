# Releasing on Google Play

This is the step-by-step checklist for the first release and for every content update after it.

## 0. One-time decisions (before the first upload)

| Item | Where | Notes |
|------|-------|-------|
| **Application ID** | `app/build.gradle.kts` → `applicationId` | Currently `com.oddoneout.brainpuzzle`. **It can never change after the first upload.** Use a domain you control, e.g. `com.yourstudio.oddoneout`. (The Kotlin `namespace` can stay as is.) |
| **App name** | `res/values/strings.xml` → `app_name` | Must match the Play listing closely. Check that the name isn't already taken by another app. |
| **Privacy policy URL** | `res/values/strings.xml` → `privacy_policy_url` | Host `docs/PRIVACY_POLICY.md` (for example with GitHub Pages) and paste the URL. Play requires one because the app shows ads. |
| **AdMob IDs** | `app/build.gradle.kts` (real IDs set) | See `ADS.md`. |

## 1. Create your upload key (once, keep it safe!)

Google Play App Signing holds the real app-signing key. You sign uploads with an *upload key*:

```bash
keytool -genkeypair -v -keystore upload-keystore.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Create `keystore.properties` in the project root. It is git-ignored, so **never commit it**:

```properties
storeFile=upload-keystore.jks
storePassword=••••••••
keyAlias=upload
keyPassword=••••••••
```

Back up the `.jks` file and its passwords somewhere safe, such as a password manager. If you lose the upload key,
Play support can reset it, but that takes time.

## 2. Set version numbers

In `app/build.gradle.kts`:

```kotlin
versionCode = 2        // +1 for EVERY upload, never reused
versionName = "1.1.0"  // what players see
```

Suggested scheme: `1.x.0` for content updates (new chapters) and `1.x.y` for fixes.

## 3. Build and verify

```bash
./gradlew clean testDebugUnitTest bundleRelease
```

* `testDebugUnitTest` validates all game logic **and every level in every content pack**.
* Output: `app/build/outputs/bundle/release/app-release.aab`. Upload this file.
* Keep `app/build/outputs/mapping/release/mapping.txt` and upload it in Play Console
  (App bundle explorer → Downloads → ReTrace mapping) for readable crash reports.

If the build prints `WARNING: building a release with Google TEST AdMob ids`, a test-ID override is still set in `~/.gradle/gradle.properties` or on the command line.

Optional local smoke test of the release build on a connected phone:

```bash
./gradlew installDebug      # debug build, uses test ads (safe to tap)
```

## 4. Play Console setup (first release)

1. **Create app** → Game → Free → accept declarations.
2. **Store listing:** copy the text from `STORE_LISTING.md`, then upload
   `docs/store/icon-512.png`, `docs/store/feature-graphic.png` and 2–8 phone screenshots
   (`docs/store/screenshots/`, or take your own on a phone).
3. **App content** (Policy → App content):
   * **Privacy policy:** your hosted URL.
   * **Ads:** "Yes, my app contains ads".
   * **App access:** "All functionality is available without special access".
   * **Content rating:** complete the IARC questionnaire (no violence, no user content, no purchases;
     expect *Everyone / PEGI 3*).
   * **Target audience and content:** pick the age groups. If you include **under 13**, the app
     falls under the **Families Policy**. The app is already built for it (see `ADS.md`):
     child-directed ad requests, G-rated ads, no Advertising ID, a parental gate before external links,
     and no personal data. Answer "Yes" to "appeals to children" only if it does. A mixed audience is fine.
   * **Data safety:** see the table below.
   * **Government apps / Financial features / Health:** not applicable.
4. **Testing.** New *personal* developer accounts must run a **closed test with at least 12 testers
   for 14 consecutive days** before they can apply for production access. Upload the AAB to the
   Closed testing track first. Organisation accounts can go straight to production.
5. **Production** → Create release → upload the AAB → roll out (consider a staged rollout of 20% → 100%).

### Data safety answers (verify against Google's current wording)

The game itself stores progress **only on the device** and collects nothing. The Google Mobile Ads SDK
collects some data to serve and measure ads. Check Google's official disclosure guide for the current list:
<https://developers.google.com/admob/android/privacy/play-data-disclosure>. Typically:

| Data type | Collected | Shared | Purpose |
|-----------|-----------|--------|---------|
| Approximate location (from IP) | Yes (by ads SDK) | Yes | Advertising, fraud prevention |
| App interactions / Diagnostics | Yes (by ads SDK) | Yes | Advertising, analytics, fraud prevention |
| Device or other IDs | Yes (by ads SDK, *not* the Advertising ID, which is removed) | Yes | Advertising, fraud prevention |

* Data is encrypted in transit: **Yes**.
* Users can request deletion: the game has no accounts. Progress is deleted by "Reset progress" or by uninstalling.

## 5. Every future content update (every 12–18 months)

1. Add the new pack JSON files (see `CONTENT_GUIDE.md`).
2. Bump `versionCode` and `versionName`.
3. Check that `targetSdk` still meets Play's **target API level requirement**. Play requires
   targeting an API level within about one year of the latest Android release, usually enforced each
   August. If Play Console warns about it, raise `compileSdk` and `targetSdk` in `app/build.gradle.kts`,
   update the Android Gradle Plugin (`gradle/libs.versions.toml`) and the Gradle wrapper, then build and test.
4. Update `play-services-ads` and the other libraries in `gradle/libs.versions.toml`. Google
   deprecates old Mobile Ads SDK versions over time.
5. `./gradlew clean testDebugUnitTest bundleRelease` → upload → write release notes
   ("12 new winter puzzles!").

## Build environment notes

* JDK 17 or newer, Android SDK Platform 36 and Build-Tools 36.x. Android Studio installs these automatically.
* The project uses the Gradle wrapper (`./gradlew`), so no separate Gradle install is needed.
* ARM64 Linux hosts only: Google ships `aapt2` for x86-64 Linux only. On such machines, add
  `android.aapt2FromMavenOverride=/path/to/aapt2-wrapper` to `~/.gradle/gradle.properties`, pointing
  to a script that runs the x86-64 binary through `qemu-x86_64-static`. Mac, Windows and x86-64 Linux need nothing.
