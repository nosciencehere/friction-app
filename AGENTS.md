# AGENTS.md — friction-app

Context for OpenCode sessions in this repo. Everything below was checked against the files at the time of writing (base commit `f4bd3fe`, cloned from upstream).

## 1. Project Overview and Fork Purpose

Android app (Kotlin, package/applicationId `com.friction.app`) that shows a full-screen countdown after every phone unlock, to add intentional friction before mindless scrolling. Wait = `BASE_WAIT_SECONDS + unlockCount * INCREMENT_SECONDS` (5s, 7s, 9s, ...), reset at local midnight.

This is a **personal fork** of `rogercollell/friction-app` (remote `upstream`). Goals:
- Fix the upstream bugs listed in section 4 and make the delay configurable.
- Build APKs through **GitHub Actions** on the personal fork (no local Android toolchain, see section 5).

Current working mode: **environment setup only**. Do not change Kotlin/XML/Gradle/README/workflow files unless the user asks.

## 2. Codebase Map

Single module `:app`. Sources are in `app/src/main/java/com/friction/app/`:

| File | Role |
|---|---|
| `MainActivity.kt` | Launcher UI. Toggle button, status/stats text. Requests `POST_NOTIFICATIONS` (API 33+) and `SYSTEM_ALERT_WINDOW` (via `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`, `startActivityForResult`). Starts/stops `FrictionService` and sets `prefs.serviceEnabled`. |
| `FrictionService.kt` | Foreground service (`START_STICKY`). Creates channel `friction_service_channel`, notification id `1`, and dynamically registers a `ScreenUnlockReceiver` for `ACTION_USER_PRESENT`. Unregisters it in `onDestroy`. |
| `ScreenUnlockReceiver.kt` | On `ACTION_USER_PRESENT`, if `serviceEnabled`, starts `LockScreenActivity` with `NEW_TASK \| CLEAR_TOP \| SINGLE_TOP`. |
| `LockScreenActivity.kt` | Full-screen black countdown (`CountDownTimer`, 50ms tick). Uses `FLAG_SHOW_WHEN_LOCKED`, `FLAG_TURN_SCREEN_ON`, `FLAG_KEEP_SCREEN_ON`. Overrides `onBackPressed()` as a no-op. Calls `prefs.recordUnlock()` then `finish()` in `onFinish()`. |
| `BootReceiver.kt` | On `BOOT_COMPLETED`, restarts `FrictionService` if `serviceEnabled`. |
| `FrictionPrefs.kt` | `SharedPreferences` wrapper (`friction_prefs`). Holds the wait formula, `unlockCount`, `serviceEnabled`, and the midnight reset (`LocalDate.now()`). |

Manifest: `app/src/main/AndroidManifest.xml`.

Gradle:
- `settings.gradle.kts`: plugin repos, `rootProject.name = "FrictionApp"`, `include(":app")`.
- `build.gradle.kts` (root): AGP `8.2.0` and Kotlin `1.9.22` plugin versions, both `apply false`.
- `app/build.gradle.kts`: namespace/applicationId `com.friction.app`, `compileSdk 34`, `minSdk 26`, `targetSdk 34`, `versionCode 1`, `versionName "1.0"`, Java/Kotlin target 1.8, `isMinifyEnabled = false`. Dependencies: `androidx.core:core-ktx:1.12.0`, `androidx.appcompat:appcompat:1.6.1`, `com.google.android.material:material:1.11.0`, `androidx.constraintlayout:constraintlayout:2.1.4`.
- `gradle.properties`: `-Xmx2048m`, `android.useAndroidX=true`, `kotlin.code.style=official`, `android.nonTransitiveRClass=true`.

Resources (`app/src/main/res/`):
- `layout/activity_main.xml`, `layout/activity_lock_screen.xml`: ConstraintLayouts with hardcoded text/colors.
- `values/strings.xml`: only `app_name` = "Friction".
- `values/themes.xml`: `Theme.FrictionApp` (MaterialComponents DayNight NoActionBar) and `Theme.FrictionApp.Overlay` (opaque black).
- `values/colors.xml`: `black`, `white`, `dark_bg`.
- `drawable/progress_bar.xml`, `drawable/ic_launcher_foreground.xml`, `mipmap-anydpi-v26/ic_launcher.xml`.

Other: `README.md`, `LICENSE` (MIT), `.gitignore` (ignores `*.apk`, `*.aab`, `*.jks`, `*.keystore`, `local.properties`, build dirs). There is **no** `.github/` directory, **no** `gradlew`, **no** `gradle/` wrapper, and no tests.

## 3. Security and Privacy Audit Summary

Audited by reading every source, manifest, and Gradle file.

- **No accessibility API use.** No `BIND_ACCESSIBILITY_SERVICE`, no `AccessibilityService`, no accessibility config XML.
- **No `INTERNET` permission.** The app cannot make network calls. The only `http` strings in the repo are XML namespace URLs.
- **No network, tracking, or analytics SDKs.** Dependencies are limited to the four AndroidX/Material libraries above.
- **`isMinifyEnabled = false`** for release (no R8/ProGuard shrinking or obfuscation).
- No release signing config. `*.jks` and `*.keystore` are gitignored.

**Declared permissions (5):**

| Permission | Use |
|---|---|
| `FOREGROUND_SERVICE` | Keep `FrictionService` running |
| `FOREGROUND_SERVICE_SPECIAL_USE` | FGS type `specialUse` (Android 14+) |
| `POST_NOTIFICATIONS` | Foreground-service notification (Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | `BootReceiver` |
| `SYSTEM_ALERT_WINDOW` | Granted by the user, used to allow background launch of `LockScreenActivity` (no overlay window is actually created) |

The README permission table omits `FOREGROUND_SERVICE_SPECIAL_USE`.

**Components and exported flags:**

| Component | `exported` | Notes |
|---|---|---|
| `MainActivity` | `true` | LAUNCHER |
| `LockScreenActivity` | `false` | `singleInstance`, `taskAffinity=""`, `excludeFromRecents`, theme `Theme.FrictionApp.Overlay` |
| `FrictionService` | `false` | `foregroundServiceType="specialUse"` |
| `ScreenUnlockReceiver` | `false` | manifest filter for `USER_PRESENT` |
| `BootReceiver` | **`true`** | filter for `BOOT_COMPLETED`. Low risk, since it only acts if `serviceEnabled`, only starts the app's own service, and checks `intent.action`. Other apps can still send it intents. |

`<application android:allowBackup="true">` is set, so prefs can be extracted via `adb backup` / cloud backup. The data is only a counter, a date, and a boolean.

**`SharedPreferences` file `friction_prefs`** (`MODE_PRIVATE`):

| Key | Type | Meaning |
|---|---|---|
| `unlock_count` | Int | completed unlocks today |
| `last_date` | String | ISO `LocalDate` of last reset |
| `service_enabled` | Boolean | user toggle, also gates the receivers and boot start |

## 4. Architecture and Known Upstream Bugs / Gotchas

### Unlock detection flow

```
MainActivity (toggle on, prefs.serviceEnabled = true)
  -> FrictionService.onCreate: startForeground + registerReceiver(ScreenUnlockReceiver, ACTION_USER_PRESENT)
  -> user unlocks device -> system broadcasts ACTION_USER_PRESENT
  -> ScreenUnlockReceiver.onReceive: if prefs.serviceEnabled -> startActivity(LockScreenActivity)
  -> LockScreenActivity: wait = FrictionPrefs.currentWaitSeconds(); CountDownTimer
  -> onFinish(): FrictionPrefs.recordUnlock(); finish()
```

After reboot: `BootReceiver` -> `startForegroundService(FrictionService)` -> same flow.

### Build issues

- `settings.gradle.kts` declares `dependencyResolution { ... }`, which is **not a valid Gradle settings block**. It should be `dependencyResolutionManagement { repositories { ... } }`. Expect the build to fail until this is fixed. (A fix is planned, not yet applied.)
- **No Gradle wrapper** (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`). CI must use `gradle/actions/setup-gradle` with an explicit Gradle version, or the wrapper must be generated. AGP 8.2.0 needs Gradle 8.2+ (8.2.1 or similar is fine).
- AGP **8.2.0** / Kotlin **1.9.22** / compileSdk **34** / minSdk **26** / targetSdk **34** require **JDK 17** to run Gradle. Source and target compatibility is Java 1.8, which is separate from the JDK used to build.

### Functional / security bugs (upstream, unfixed)

1. **Home/Recents bypass.** `LockScreenActivity` is a normal Activity (not a `TYPE_APPLICATION_OVERLAY` window), so the user can press Home or switch apps and skip the wait. `recordUnlock()` only runs in `onFinish()`, so a bypass is not counted and the next wait does not grow.
2. **Duplicate `ScreenUnlockReceiver` registration.** It is declared in the manifest and also registered dynamically in `FrictionService.registerUnlockReceiver()`. On API 26+ the manifest copy is generally not delivered for `USER_PRESENT` (implicit broadcast limits), so the dynamic one does the work. It is redundant and risks double-launch if both ever fire.
3. **Deprecated `onBackPressed()`** in `LockScreenActivity`. With `targetSdk 34` and predictive back / gesture navigation on Android 13+, the override is not reliable as the only block.
4. **Missing `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.** `FrictionService` is `foregroundServiceType="specialUse"`, but there is no `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="..."/>` inside `<service>`. Android 14+ requires this for `specialUse`, and Play review expects it.
5. **Background Activity Launch (BAL) fragility.** `ScreenUnlockReceiver` calls `startActivity` from a receiver and relies on `SYSTEM_ALERT_WINDOW` as the exemption. This is increasingly restricted on Android 10 through 15+ and on OEM ROMs. There is no full-screen-intent notification fallback.
6. **Rotation restarts the countdown.** `LockScreenActivity` has no `configChanges` or saved state, so rotating recreates it and resets the timer.
7. **Hardcoded values.** `BASE_WAIT_SECONDS = 5` and `INCREMENT_SECONDS = 2` live in `FrictionPrefs`, and nothing is user-configurable. UI and README text is also hardcoded and will drift if the constants change:
   - `activity_main.xml`: "Each unlock adds 2 seconds...", "Next unlock wait: 5s"
   - `activity_lock_screen.xml`: "Unlock #1 today", "5"
   - `MainActivity.kt` / `LockScreenActivity.kt`: inline strings
   - `README.md`: wait table
8. **Uncapped wait growth.** `currentWaitSeconds()` is linear with no maximum.
9. **`allowBackup="true"`**, see section 3.

Smaller things noticed:
- The manifest uses `android:showOnLockScreen="true"` on `LockScreenActivity`. This does not appear to be a real platform attribute (the real one is `showWhenLocked`). The window flag in code is what actually works.
- `README.md` says "No third-party dependencies beyond AndroidX", but `com.google.android.material` is used.
- `registerReceiver` in `FrictionService` passes no `RECEIVER_*` flag. This is OK for the system `USER_PRESENT` broadcast.

## 5. Dev Environment and Build Constraints (LXC 106)

- `/dev-projects` is a ZFS dataset (`tank/sicora-fileshare`) mounted with `noacl,caseinsensitive`. `/dev-projects/friction-app` lives on it.
  - `chmod` returns `EPERM`. Do not rely on file modes or executable bits (e.g. a future `gradlew` cannot be `chmod +x`'d here. Set the mode with `git update-index --chmod=+x gradlew` or set it in CI).
  - Keep these in `.git/config`: `core.filemode = false`, `core.symlinks = false`, `core.ignorecase = true`. Do not change them.
  - Keep files **root-owned** inside 106. Do not `chown`.
  - Case-insensitive FS: avoid filenames that differ only by case.
- **LXC 106 currently has no JDK 17 and no Android SDK** (nothing under `/usr/lib/jvm` or `/opt`). Local `./gradlew` or `gradle` builds will not work as-is. Planned path: build the APK in **GitHub Actions** on the personal fork (`actions/setup-java` Temurin 17, Android SDK on `ubuntu-latest`, Gradle via `gradle/actions/setup-gradle`). Optionally install JDK 17 + Android cmdline-tools / platform 34 later if local builds are wanted.
- **Remotes convention:**
  - `upstream` = `https://github.com/rogercollell/friction-app.git` (configured today, and `main` tracks it).
  - `origin` = the user's personal fork, `nosciencehere/friction-app`, **not created/added yet**. Add it only after the fork exists.
  - Do not push to `upstream`.
- Git identity is configured globally in 106. Do not set or change `user.name` / `user.email`.
- Default branch is `main`. Commit directly to `main` for repo-meta changes like this file.
