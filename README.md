# NightWhitelist

[![Build & Release APK](https://github.com/PepikXD/NightWhitelist/actions/workflows/build-apk.yml/badge.svg)](https://github.com/PepikXD/NightWhitelist/actions/workflows/build-apk.yml)

A personal-use native Android application built in **Kotlin** and **Jetpack Compose (Material 3)** that keeps your phone in **Vibrate** mode during the day/night while allowing incoming calls from whitelisted numbers to ring loudly during a configured schedule window, then automatically restoring your previous ringer mode once the call ends.

## Download on Your Phone

- **Direct APK download (latest):** [NightWhitelist.apk](https://github.com/PepikXD/NightWhitelist/releases/latest/download/NightWhitelist.apk)
- **GitHub Releases page:** [Latest Release](https://github.com/PepikXD/NightWhitelist/releases/latest)

Open the direct `.apk` link in your phone browser, tap to install, and see the Android 13/14+ restricted settings steps below if prompted.

## Architecture Overview

- `app/src/main/java/com/personal/nightwhitelist/receiver/CallReceiver.kt`
  Intercepts `android.intent.action.PHONE_STATE`, ignores the duplicate `EXTRA_STATE_RINGING` broadcast lacking `EXTRA_INCOMING_NUMBER`, verifies the master toggle, time window, and caller match, and restores state on `EXTRA_STATE_OFFHOOK` / `EXTRA_STATE_IDLE`.
- `app/src/main/java/com/personal/nightwhitelist/audio/RingerController.kt`
  Captures the pre-override `ringerMode`, `STREAM_RING` / `STREAM_ALARM` volumes, and DND interruption filter into `SharedPreferences` via synchronous `.commit()`, switches to `RINGER_MODE_NORMAL` at 85% volume, manages the fallback `MediaPlayer`, and handles the 3-second test mode.
- `app/src/main/java/com/personal/nightwhitelist/audio/FallbackRingerService.kt`
  `mediaPlayback` foreground service that plays the default ringtone on `AudioAttributes.USAGE_ALARM` so whitelisted calls still sound audibly on OEMs that ignore mid-call ringer mode switches.
- `app/src/main/java/com/personal/nightwhitelist/data/PreferencesManager.kt`
  `SharedPreferences` storage for schedule, master toggle, fallback ringer settings, JSON-serialized whitelist, and synchronous override snapshot persistence.
- `app/src/main/java/com/personal/nightwhitelist/util/TimeWindowHelper.kt`
  `java.time.LocalTime` evaluator supporting overnight (e.g., `22:00`–`07:00`), same-day (e.g., `09:00`–`17:00`), and 24-hour schedules.
- `app/src/main/java/com/personal/nightwhitelist/util/PhoneNumberMatcher.kt`
  Matches numbers across formatting differences and country prefixes using `PhoneNumberUtils.areSamePhoneNumber` (API 31+) with `PhoneNumberUtils.compare` fallback.
- `app/src/main/java/com/personal/nightwhitelist/MainActivity.kt` & `ui/`
  Single-screen Material 3 dashboard with live status card, missing-permissions checklist, 24-hour TimePickers, contact picker / manual add dialog, and a 3-second test ringer.

## Opening & Building in Android Studio

1. Open the `NightWhitelist` folder in **Android Studio** (Ladybug or newer recommended).
2. Let Gradle sync (note: when opening in Android Studio, Android Studio automatically provisions or uses its Gradle wrapper; if building from CLI, run `gradle wrapper` once or open in Android Studio to generate `gradle/wrapper/gradle-wrapper.jar`).
3. Connect your phone via USB Debugging or build an APK via **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## Important Note for Sideloaded APKs (Android 13 / 14+)

On Android 13+, sideloaded APKs restrict `READ_CALL_LOG` and Notification Policy (Do Not Disturb) access by default:
1. Install the APK and open **NightWhitelist**.
2. If **Grant** for Phone & Call Log is blocked or grayed out in system settings:
   - Open **App Info** (there is a shortcut button in the Permissions card).
   - Tap the **⋮** menu in the top-right corner.
   - Tap **Allow restricted settings**.
3. Return to **NightWhitelist** and grant:
   - **Phone, Call Log & Notifications**
   - **Do Not Disturb / Ringer Policy Access**
   - **Unrestricted Battery Usage** (recommended so the OS does not kill the receiver or foreground fallback service overnight)
