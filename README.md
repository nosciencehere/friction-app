# Friction

An Android app that adds intentional delay every time you unlock your phone — making you pause before mindlessly scrolling.

## How it works

Every time you unlock your phone, Friction shows a full-screen countdown timer you must wait through before accessing anything.

| Unlock | Wait  |
|--------|-------|
| 1st    | 5s    |
| 2nd    | 7s    |
| 3rd    | 9s    |
| 4th    | 11s   |
| ...    | +2s each |

The counter resets at midnight.

## Screenshots

*Coming soon*

## Install

### From APK (sideload)

1. Download the latest APK from [Releases](../../releases)
2. On your phone, enable **Settings > Install unknown apps** for your browser
3. Open the downloaded `.apk` and install

### From source

1. Clone this repo
2. Open in Android Studio
3. Build and run on your device

## Setup

1. Open the Friction app
2. Grant the **"Display over other apps"** permission when prompted
3. Allow notifications (needed for the background service)
4. Tap **Enable Friction**

The app runs a lightweight background service that detects screen unlocks. A small persistent notification confirms it's active.

## Permissions

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Display the countdown overlay on top of other apps |
| `FOREGROUND_SERVICE` | Keep the unlock detector running in the background |
| `POST_NOTIFICATIONS` | Show the "Friction is active" notification (required for foreground services on Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | Restart the service after phone reboot |

## Tech

- Kotlin
- Min SDK 26 (Android 8.0+)
- No third-party dependencies beyond AndroidX

## License

[MIT](LICENSE)
