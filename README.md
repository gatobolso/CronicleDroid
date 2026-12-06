# CronicleDroid

Native Android client built with **Jetpack Compose** and **Material 3** for self-hosted [Cronicle](https://github.com/jhuckaby/Cronicle) and [cronicle-edge](https://github.com/cronicle-edge/cronicle-edge) task schedulers.

## Features

- **Home Dashboard**: Monitor active jobs, upcoming scheduled runs, and toggle the global scheduler state.
- **Live Updates & Job Logs**: Real-time job and cluster state updates over Socket.IO, plus live ANSI-colored job output streaming, progress, CPU/memory metrics, and abort controls.
- **Schedule Management**:
  - Search and group events by category, plugin, target server group, or flat list.
  - Persistent collapsed/expanded group state.
  - Interactive schedule dependency graph view.
  - Run with custom parameters/options, clone, toggle, delete, or view event history.
  - **Backup & Restore**: Export and import schedules via clipboard or `.json` files (`Storage Access Framework`).
- **Full Event Editor**: Create and edit events with timing schedules, intervals, repeats, limits, chains, notifications, and dynamic plugin parameters.
- **Completed & Error History**: Browse completed jobs, inspect event-specific history, and query failed executions.
- **My Account**: View and update profile details and password, or connect via API Key.
- **Full Admin Panel**:
  - **Activity Log** (paginated audit trail with quick navigation targets)
  - **Configs**, **Secrets**, **API Keys**
  - **Categories** and **Plugins** (including JSON import/export)
  - **Servers & Server Groups** (live CPU/RAM stats, manager status, restart/shutdown actions)
  - **Users** and role-based privileges (RBAC)
- **Android Experience**: Light, Dark, and System themes, pull-to-refresh across screens, internal navigation back-stack history, and adaptive monochrome/day/night launcher icon.

## Requirements

- A self-hosted **Cronicle** or **cronicle-edge** instance reachable over HTTP (including LAN addresses) or HTTPS.
- A valid Cronicle user account or API Key.
- Android 7.0 (API 24) or higher.

## Privacy & Network Access

- CronicleDroid does not include analytics, telemetry, ads, or proprietary Google Play Services libraries.
- All scheduling and administration requests go directly to the Cronicle server URL you configure.
- When signed in with a user account, profile avatars may be fetched from [Gravatar](https://en.gravatar.com/) using the MD5 hash of the account's email address, matching Cronicle's web UI.

## Building from Source

### Prerequisites

- JDK 17+ (project Android Studio toolchain uses JDK 25, Gradle 9.9.3, AGP 9.5.3)
- Android SDK (compileSdk 37, minSdk 24, targetSdk 37)

### Commands

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build unsigned release APK (F-Droid compatible, dependenciesInfo disabled)
./gradlew :app:assembleRelease
```

## F-Droid Preparation

This repository includes the files required for F-Droid inclusion:

- [`LICENSE`](LICENSE): MIT License.
- [`app/build.gradle.kts`](app/build.gradle.kts): `dependenciesInfo` is disabled (`includeInApk = false`, `includeInBundle = false`) so release APKs contain no Play Store dependency metadata blobs.
- [`fastlane/metadata/android/`](fastlane/metadata/android/): Store metadata (`title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/2.txt`, and 512x512 `images/icon.png`) for `en-US` and `es-ES`.
- [`fdroid/com.gatobolso.cronicledroid.yml`](fdroid/com.gatobolso.cronicledroid.yml): Ready-to-submit recipe template for `fdroiddata`.

### Steps to Submit to F-Droid

1. Commit all changes and push to `https://github.com/gatobolso/CronicleDroid`.
2. Create and push the release tag matching `versionName` (`1.0`) and `versionCode` (`2`):
   ```bash
   git tag v1.0
   git push origin v1.0
   ```
3. Optional: add device screenshots under `fastlane/metadata/android/en-US/images/phoneScreenshots/` before tagging.
4. Fork [`fdroid/fdroiddata`](https://gitlab.com/fdroid/fdroiddata), copy [`fdroid/com.gatobolso.cronicledroid.yml`](fdroid/com.gatobolso.cronicledroid.yml) to `metadata/com.gatobolso.cronicledroid.yml`, test with `fdroid lint` / `fdroid build`, and open a Merge Request.

## License

Released under the [MIT License](LICENSE).
