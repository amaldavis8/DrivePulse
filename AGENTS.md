# DrivePulse — Project Context & Agent Rules

## Overview
- **App:** DrivePulse (`com.drivepulse.app`) — personal, 100% offline Android driving telematics & safety-scoring app.
- **Current version:** v1.5.3 (`versionCode = 9`, `versionName = "1.5.3"`).
- **Developer workflow:** Phone-only (no laptop). Source files live directly at the repository root (no `.zip` archives). Code changes are pushed to `main` on GitHub, where `.github/workflows/build-apk.yml` runs unit tests, compiles the debug APK (explicitly binding `signingConfigs.debug` to `DRIVEPULSE_KEYSTORE_PATH` from the `DRIVEPULSE_KEYSTORE_BASE64` secret and verifying the APK SHA-256 via `apksigner` before publishing), and publishes `DrivePulse-v<VERSION>.apk` directly to GitHub Releases.

## Tech Stack
- **Language & UI:** Kotlin 2.0.21, Jetpack Compose (BOM `2024.12.01`), Material 3 (dark-mode-first, Midnight Indigo & Violet theme).
- **Build:** AGP `8.7.3`, KSP `2.0.21-1.0.28`, Gradle `8.11.1`, Java 17, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`.
- **Database:** Room `2.6.1` (SQLite, DB name `drivepulse_db`, `version = 4` with `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4`). Entities: `DriveSession` (incl. `note`), `Journey`, `DriveEvent`.
- **Location & Car:** Play Services Location `21.3.0` (`FusedLocationProviderClient` at 1s cadence) + `androidx.car.app:app:1.4.0` (`CarConnection`).

## Repository Layout
- `app/` — Android application module (`com.drivepulse.app`)
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` — Gradle project configuration
- `.github/workflows/build-apk.yml` — CI workflow: runs `testDebugUnitTest assembleDebug`, publishes `DrivePulse-v<VERSION>.apk` to GitHub Releases, and uploads a debug APK artifact backup.

## Core Features Already Built (v1.5.0)
- **Background Tracking (`DriveTrackerService`):** ForegroundService auto-started via Paired Car Bluetooth + Android Auto (wired USB & wireless). Uses `CarConnectionReceiver` -> `DriveTrackerService.syncAndroidAutoState(context)` with a 45-second handshake window.
  - **IMPORTANT:** `ACTION_CAR_CONNECTION_UPDATED` carries no Intent extras; always query `CarConnection(context).type`.
- **Event Detection (`MotionClassifier.classifyGpsDelta`):** Pure GPS-speedometer delta event detection: harsh brake `<= -3.2 m/s²`, rapid accel `>= +2.8 m/s²`, speed gate `>= 12 km/h`, GPS accuracy `<= 25 m`, 3s debounce. Auto-skips parked trips `< 0.2 km`. **Never re-introduce accelerometer desk-test fallbacks.**
- **Scoring (`SafetyScoreCalculator`):** Base `100`, `-5/10km` harsh brakes, `-3/10km` rapid accel, `-2` per screen unlock (`> 15 km/h`), normalized (`>= 1.0 km`) and clamped `[0, 100]`.
- **Data Safety (`CsvExporter` / `BackupSerializer`):** Native `CreateDocument("text/csv")` direct save-to-Files CSV export + secondary Share CSV + CSV import; zero-dependency RFC 8259 full JSON backup & restore (`DriveSession` incl. coords/moving/stopped/note, `Journey`, `DriveEvent`) with deduplication by trip start/end timestamps.
- **Midnight Violet UI (`DashboardScreen` / `PulseComponents`):** 2-page `HorizontalPager` (Page 0: Overview with 30D/6M/1Y/All pills, radial-glow Pulse hero + 24-bar segmented meter, unified Trip Computer strip, unwrapped Longest Trip, Habit Breakdown, 3-trip preview; Page 1: edge-to-edge Trips Logbook grouped by date with score edge bars, Road Trip/Club toolbar, All/Road Trips/<90 filters), floating pill dock, and pulsing circular Drive/Stop button with 1-tap confirmation dialog.
- **Trip Detail (`TripDetailScreen`):** Inline edit pencil dialog for trip name & 1-line note, editorial Pulse hero + 24-bar meter, unified 4-metric strip, slim Moving vs. Traffic bar (`< 2 km/h` = stopped), Route Intelligence (`>= 2` trips within 500m Haversine start/end or same route name), hairline-separated Driving Event Timeline with tappable Google Maps `geo:` pins, Score Breakdown, and Coaching Insight.
- **Journey Detail (`JourneyDetailScreen`):** Multi-day clubbed road trips with Pulse hero + 24-bar meter, unified 4-metric strip, and hairline-separated leg list.

## Hard Constraints (Always Follow)
- **100% offline, zero API keys, zero cloud services, low battery overhead.**
- **Database migrations:** Never use `fallbackToDestructiveMigration()`. Always write explicit Room `Migration`s and bump both `versionCode` and `versionName` in `app/build.gradle.kts` when releasing.
- **Out of scope — Do NOT suggest or add:**
  - Streaks
  - Trend charts/graphs
  - "Where Did I Park?"
  - Embedded Maps SDK route playback
  - Home/Work auto-labels
  - Petrol/fuel spend tracking
  - Simulator/demo buttons

## Verification
Before pushing changes, run:
```bash
gradle testDebugUnitTest assembleDebug --no-daemon
```
