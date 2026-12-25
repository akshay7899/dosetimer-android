# DoseTimer

Offline Android medicine and eye-drop reminder app built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Room**.

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-akextensions-FFDD00?logo=buymeacoffee&logoColor=black)](https://buymeacoffee.com/akextensions)
![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-24-blue)
![Offline Only](https://img.shields.io/badge/Storage-100%25%20Offline-0A6369)

DoseTimer is built around a strict **one-time alarm** model: every time you tap **GIVEN**, it logs the exact timestamp and schedules **one single alarm** for the next dose calculated from that tap time. Alarms never repeat automatically and never mark a dose as given on their own.

---

## How the One-Time Alarm Workflow Works

```text
9:20 AM   Tap GIVEN on a 2-hour eye drop  ──▶  Schedules 1 alarm for 11:20 AM
11:20 AM  Alarm rings once                ──▶  Does NOT mark given, does NOT repeat
11:45 AM  Give drop late & tap GIVEN      ──▶  Schedules 1 fresh alarm for 1:45 PM
Final     Complete daily target (e.g. 6/6)──▶  Clears pending alarm, stops for today
```

---

## Features

- **Strict one-time alarms per medicine** — Each medicine or eye drop maintains its own independent pending alarm. Editing, pausing, or deleting one never affects the others.
- **Full-screen ringing alarm** — Uses `AlarmManager.setAlarmClock(...)` and a foreground media-playback service (`AlarmRingingService`) to loop the alarm ringtone, vibrate, and wake the screen over the lock screen (`AlarmRingingActivity`) with **GIVEN**, **Snooze**, and **Stop alarm (don't mark given)** controls.
- **Daily dose counter & progress** — Tracks doses given and remaining per calendar day (e.g., `1/6`, `5 left today`, `All 6 done today`) with a progress bar on both medicine cards and the ringing alarm screen.
- **Stops after the final dose of the day** — When a medicine reaches its daily target (e.g., `6/6`), DoseTimer deletes any pending alarm, skips scheduling the next interval, shows **Done today / No more alarms**, and offers a **Log extra dose** action if needed.
- **Snooze without logging** — Optional snooze creates a separate one-time snooze reminder without marking the dose as given. Default snooze duration is configurable in Settings.
- **Accidental tap protection (Undo)** — Snackbars after **GIVEN** include an **Undo** action that removes the logged record and restores the previous pending alarm state.
- **Dose history** — Filterable log of **Given**, **Missed**, and **Skipped** entries stored locally on device.
- **First-launch permission setup** — Guided dialog prompts new users through **Notifications**, **Exact alarms**, **Full-screen ringing alarm**, and **Battery optimization** with live status checkmarks.
- **Reboot & clock-change recovery** — `BootCompletedReceiver` restores future pending alarms after device restarts, app updates, manual clock changes, and time-zone changes.
- **Test tools in Settings** — Built-in **Test ringing alarm** and **Send test notification** buttons to verify sound, lock-screen behavior, and notification delivery without logging a dose.
- **100% offline & private** — No accounts, no cloud sync, no ads, and no analytics. All data stays on the device in Room and DataStore.

---

## Frequency & Intervals

Suggested starting intervals are editable to match a doctor's instructions:

| Frequency | Suggested Interval (Editable) |
| --- | --- |
| 2 times/day | 6 hours |
| 4 times/day | 3 hours |
| 6 times/day | 2 hours |
| Custom | Exact prescribed hours/minutes + optional daily target |

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3 (Edge-to-Edge, adaptive Navigation Bar / Navigation Rail)
- **Architecture:** MVVM with `ViewModel`, `StateFlow`, and Kotlin Coroutines/Flow
- **Persistence:** Room (SQLite) + Jetpack DataStore (Preferences)
- **Navigation:** Navigation Compose
- **Alarms & Foreground Service:** `AlarmManager.setAlarmClock`, `AlarmRingingService`, `AlarmRingingActivity`, `BroadcastReceiver`
- **Testing:** JUnit 4, `kotlinx-coroutines-test`, Robolectric
- **SDKs:** `minSdk = 24`, `targetSdk = 37`, `compileSdk = 37`, Java 11

---

## Android Permissions

| Permission | Purpose |
| --- | --- |
| `POST_NOTIFICATIONS` | Display medicine reminder notifications on Android 13+. |
| `SCHEDULE_EXACT_ALARM` | Fire one-time reminders at the exact calculated minute. |
| `USE_FULL_SCREEN_INTENT` | Show the ringing alarm screen over the lock screen when a dose is due. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep the alarm ringtone playing reliably until stopped. |
| `VIBRATE` | Vibrate during ringing alarms. |
| `WAKE_LOCK` | Keep the alarm active briefly so it rings reliably (with an auto-stop safety cap). |
| `RECEIVE_BOOT_COMPLETED` | Restore pending one-time alarms after reboot, app update, or clock/time-zone change. |

> Battery optimization guidance in the app opens Android's system **Ignore battery optimization settings** screen (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).

---

## Getting Started

### Prerequisites

- Android Studio (latest stable supporting Gradle / AGP in this repo)
- JDK 11+
- Android device or emulator running API 24+

### Build Locally

1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/dosetimer-android.git
   cd dosetimer-android
   ```
2. Open the project in Android Studio.
3. **Debug keystore note:** `app/build.gradle.kts` points the `debugConfig` signing config to `debug.keystore` at the project root (not committed to Git). Before building locally, either:
   - Copy or generate a `debug.keystore` file in the project root:
     ```bash
     keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
     ```
   - Or comment out `signingConfig = signingConfigs.getByName("debugConfig")` inside `buildTypes.debug` in `app/build.gradle.kts` to use Android Studio's default debug keystore.
4. Sync Gradle and run the `app` configuration on your device or emulator.

### Build Debug APK via CLI

```bash
./gradlew :app:assembleDebug
```

The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Run Unit & Robolectric Tests

```bash
./gradlew :app:testDebugUnitTest
```

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # App entry point & notification deep-link handling
├── DoseTimerApplication.kt          # App-wide repository, DB, and notification channel setup
├── AlarmRingingActivity.kt          # Full-screen lock-screen alarm UI (GIVEN / Snooze / Stop)
├── alarm/                           # AlarmManager scheduler, receivers, notifications & ringing service
│   ├── AlarmReceiver.kt
│   ├── AlarmRingingService.kt
│   ├── BootCompletedReceiver.kt
│   ├── NotificationActionReceiver.kt
│   ├── NotificationHelper.kt
│   └── OneTimeAlarmScheduler.kt
├── data/                            # Room entities, DAO, DB, DataStore prefs, repository & time utils
│   ├── DoseTimerDao.kt
│   ├── DoseTimerDatabase.kt
│   ├── DoseTimerRepository.kt
│   ├── MedicineEntity.kt
│   ├── SettingsDataStore.kt
│   └── TimeUtils.kt
└── ui/
    ├── DoseTimerApp.kt              # Navigation shell, snackbars & first-launch permission setup
    ├── components/                  # Status badges, permission setup dialog, reliability helpers
    ├── screens/                     # Home, Add/Edit Medicine, History & Settings screens
    ├── theme/                       # Material 3 color schemes, typography & shapes
    └── viewmodel/                   # DoseTimerViewModel & UI state/events

app/src/test/java/com/example/
└── DoseTimerRepositoryTest.kt       # One-time alarm lifecycle, final-dose stop, snooze, undo & reboot tests
```

---

## Medical Safety Note

DoseTimer is strictly a reminder and dose-recording tool. It does not diagnose, recommend medicines, adjust prescribed doses, or advise what to do after a missed dose. Always follow your doctor's or pharmacist's instructions.

---

## Support

If DoseTimer helps with daily care, you can support development here:

**[Buy Me a Coffee](https://buymeacoffee.com/akextensions)**
