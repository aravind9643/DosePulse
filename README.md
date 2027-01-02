# MedTrack — Medicine Tracker for Android

<p align="center">
  <img src="store-assets/icon.png" alt="MedTrack app icon" width="128" />
</p>

![MedTrack Feature Graphic](store-assets/feature-graphic.png)

MedTrack is an offline-first Android medicine tracker built with **Jetpack Compose** and **Material 3**. Each day is laid out like a blister pack: press a pill when you've taken it, press again to undo.

## Screenshots

| First launch | Today | Medicines | History | Dark theme |
| :---: | :---: | :---: | :---: | :---: |
| ![First launch](store-assets/screenshot-1-onboarding.png) | ![Today](store-assets/screenshot-2-today.png) | ![Medicines](store-assets/screenshot-3-medicines.png) | ![History](store-assets/screenshot-4-history.png) | ![Dark theme](store-assets/screenshot-5-dark.png) |

These are rendered from the app's own code by `ScreenshotTest`, with sample data.

## Features

- **A short tour on first launch**
  - Five pages: press a pill on a real blister pack to try the one gesture MedTrack is built on, then reminders, history and refills, and last the reminders switch and your first name
  - Replay it any time from Settings > About > Tutorial
- **Today**
  - Doses grouped by time, with the group that's due highlighted and labelled when it's late
  - One press to log a dose, **Take all** for a whole group, and Undo
  - Tap a dose's name to set the exact time, add a note, or skip it
  - As-needed medicines with a daily limit and minimum gap; MedTrack asks before logging a dose past either
  - Look back over earlier weeks and fill in what you missed
- **Medicines**
  - Sorted by what needs attention: running low, expiring, expired
  - Supply shown as days left as well as a count
  - Three-step setup: the medicine, its schedule, its supply
- **History**
  - 7, 30 or 90 days as a calendar, by time of day and by medicine
  - Counts only doses that were due since the medicine was added
  - CSV report to share with your doctor
- **Accessible by design**
  - Status uses colour and shape rather than red and green
  - Layouts adapt to 200% text, small phones and tablets; follows the 12/24-hour setting
- **Home-screen widget** with the next dose and today's count
- **In-app updates**
  - Checks this repository's latest GitHub release once a day (can be turned off in Settings) and shows what's new
  - Uses the shared updater from [android-core](https://github.com/aravind9643/android-core): the download must match the checksum GitHub publishes, be MedTrack, and carry the same signing key; Android then asks before installing
  - The only thing that uses the network; nothing about you or your medicines is sent
- **Privacy, App Lock & Data Portability**
  - 100% offline Room SQLite database (v2 with safe `MIGRATION_1_2` and exported schemas)
  - Optional **App lock** (fingerprint, face or screen lock) from android-core's `core-lock`; it locks again when you leave the app
  - Save & restore full **JSON backups** via Android Storage Access Framework, share JSON, and export **clinical CSV adherence reports** for doctor visits
- **Reliable Local Reminders**
  - Scheduled `AlarmManager` notifications with Android 12+ exact alarm fallback and deterministic slot IDs
  - Direct **Mark taken** and **Snooze** notification actions; notifications dismiss automatically when logged in-app
  - Automatic rescheduling after device reboot (`BOOT_COMPLETED`) and timezone changes

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| UI | Jetpack Compose, Material 3 Expressive, Glance; theme, pages, components, intro, motion, formatting and updater from [android-core](https://github.com/aravind9643/android-core) (`1.1.0`) |
| Architecture | MVVM, Kotlin Coroutines & StateFlow |
| Database | Room (schema v2 with exported JSON schemas) + KSP |
| Security | android-core `core-lock` |
| Reminders | `AlarmManager`, `NotificationCompat`, `BroadcastReceiver` |
| Build | android-core's `io.aravind9643.android-app` plugin and `core` version catalog (SDK levels, JDK 21, R8, signing, APK names) |

## Project Structure

Follows the "App structure" standard in [android-core's README](https://github.com/aravind9643/android-core#app-structure):

```
io.aravind9643.medtrack
├── MedTrackApplication.kt, MainActivity.kt
├── app/         AppRoot (navigation), MainViewModel, UI state
├── data/        local (Room), model, prefs, repository
├── feature/     today, medicines, medicine, history, settings, intro — each Screen + components/
├── service/     reminders, notifications, boot receiver, widget/
├── ui/          shared MedTrack components and theme
└── util/        formatting and parsing
```
| CI / Releases | GitHub Actions (`@v5` actions) with optional keystore signing secrets |

## Installation

Download the latest APK from the [Releases](https://github.com/aravind9643/medtrack-android/releases) page and install it on any Android 8.0+ (API 26+) device.

**Coming from an older build (app ID `com.dosepulse.app`)?** This one is `io.aravind9643.medtrack`, so it installs as a separate app and can't update the old one. In the old app, use Settings > Your data > Save a backup; install this one, restore the backup there, then uninstall the old version.

## Publishing a Release

1. Raise `versionCode` in `app/build.gradle.kts` every time (phones compare this number), and `versionName` when the version changes.
2. Write `.github/release-notes/v<version>.md`; it becomes the release notes the app shows as "what's new".
3. Push a `v<version>` tag. CI runs android-core's shared release workflow, which signs and publishes `MedTrack-<version>-{arm64-v8a,armeabi-v7a,x86,x86_64,universal}.apk`.

## Release Signing

Release builds shrink and optimize with R8. Without a keystore, local release builds are unsigned; tagged releases fail unless the release key is configured. To sign releases with your own upload keystore, configure these GitHub repository secrets:

- `RELEASE_KEYSTORE_BASE64` — base64-encoded `.jks` / `.keystore` file
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

## Tests

```bash
gradle testDebugUnitTest
```

Runs on the JVM with Robolectric, no emulator needed: calculator and formatting tests, interaction tests for each flow, an end-to-end test against the real activity and database, and a render of every screen into `app/build/screens`.

## Building Locally

```bash
git clone https://github.com/aravind9643/medtrack-android.git
cd medtrack-android
gradle testDebugUnitTest assembleDebug
```

## License

MIT License — see [LICENSE](LICENSE).
