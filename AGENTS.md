# DrivePulse — Project Context & Agent Rules

## Overview
- **App:** DrivePulse (`com.drivepulse.app`) — personal, 100% offline Android driving telematics & safety-scoring app.
- **Current version:** v1.4.0 (`versionCode = 5`, `versionName = "1.4.0"`).
- **Developer workflow:** Phone-only (no laptop). Source files live directly at the repository root (no `.zip` archives). Code changes are pushed to `main` on GitHub, where `.github/workflows/build-apk.yml` runs unit tests, compiles the debug APK, and publishes `DrivePulse-v<VERSION>.apk` directly to GitHub Releases.

## Tech Stack
- **Language & UI:** Kotlin 2.0.21, Jetpack Compose (BOM `2024.12.01`), Material 3 (dark-mode-first).
- **Build:** AGP `8.7.3`, KSP `2.0.21-1.0.28`, Gradle `8.11.1`, Java 17, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`.
- **Database:** Room `2.6.1` (SQLite, DB name `drivepulse_db`, `version = 3` with `MIGRATION_1_2` and `MIGRATION_2_3`). Entities: `DriveSession`, `Journey`, `DriveEvent`.
- **Location & Car:** Play Services Location `21.3.0` (`FusedLocationProviderClient` at 1s cadence) + `androidx.car.app:app:1.4.0` (`CarConnection`).

## Repository Layout
- `app/` — Android application module (`com.drivepulse.app`)
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` — Gradle project configuration
- `.github/workflows/build-apk.yml` — CI workflow: runs `testDebugUnitTest assembleDebug`, publishes `DrivePulse-v<VERSION>.apk` to GitHub Releases, and uploads a debug APK artifact backup.

## Core Features Already Built (v1.4.0)
- **Background Tracking (`DriveTrackerService`):** ForegroundService auto-started via Paired Car Bluetooth + Android Auto (wired USB & wireless). Uses `CarConnectionReceiver` -> `DriveTrackerService.syncAndroidAutoState(context)` with a 45-second handshake window.
  - **IMPORTANT:** `ACTION_CAR_CONNECTION_UPDATED` carries no Intent extras; always query `CarConnection(context).type`.
- **Event Detection (`MotionClassifier.classifyGpsDelta`):** Pure GPS-speedometer delta event detection: harsh brake `<= -3.2 m/s²`, rapid accel `>= +2.8 m/s²`, speed gate `>= 12 km/h`, GPS accuracy `<= 25 m`, 3s debounce. Auto-skips parked trips `< 0.2 km`. **Never re-introduce accelerometer desk-test fallbacks.**
- **Scoring (`SafetyScoreCalculator`):** Base `100`, `-5/10km` harsh brakes, `-3/10km` rapid accel, `-2` per screen unlock (`> 15 km/h`), normalized (`>= 1.0 km`) and clamped `[0, 100]`.
- **Dashboard (`DashboardScreen` / `DashboardViewModel`):** 30D/6M/1Y/All toggles, Hero Safety Score ring, 3-card Stats row, tappable Longest Trip card, Habit Breakdown, Recent Drives feed with Road Trip (auto-clubbing) & multi-select Club grouping, header Drive/Stop button, and Gear Settings sheet (CSV Export/Import, Car Bluetooth Picker, Android Auto toggle, Background Readiness).
- **Trip Detail (`TripDetailScreen`):** Geocoder trip naming, 2x2 metrics, Moving vs. Stopped (Traffic) Time bar (`< 2 km/h` = stopped), Route Intelligence card (auto-matches `>= 2` trips within 500m Haversine start/end or same route name), chronological Driving Event Timeline with tappable cyan map pins that open Google Maps via `geo:` intent, Score Breakdown, and Coaching Insight.
- **Journey Detail (`JourneyDetailScreen`):** Multi-day clubbed road trips with combined stats and leg list.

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
