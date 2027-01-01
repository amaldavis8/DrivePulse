# DrivePulse — Project Context & Agent Rules

## Overview
- **App:** DrivePulse (`com.drivepulse.app`) — personal, 100% offline Android driving telematics & safety-scoring app.
- **Current version:** v1.7.1 (`versionCode = 16`, `versionName = "1.7.1"`).
- **Developer workflow:** Phone-only (no laptop). Source files live directly at the repository root (no `.zip` archives). Code changes are pushed to `main` on GitHub, where `.github/workflows/build-apk.yml` runs unit tests, compiles the debug APK (explicitly binding `signingConfigs.debug` to `DRIVEPULSE_KEYSTORE_PATH` from the `DRIVEPULSE_KEYSTORE_BASE64` secret and verifying the APK SHA-256 via `apksigner` before publishing), and publishes `DrivePulse-v<VERSION>.apk` directly to GitHub Releases.

## Tech Stack
- **Language & UI:** Kotlin 2.0.21, Jetpack Compose (BOM `2024.12.01`), Material 3 (dark-mode-first, Midnight Indigo & Violet theme).
- **Build:** AGP `8.7.3`, KSP `2.0.21-1.0.28`, Gradle `8.11.1`, Java 17, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`.
- **Database:** Room `2.6.1` (SQLite, DB name `drivepulse_db`, `version = 6` with `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`, and `MIGRATION_5_6`). Entities: `DriveSession` (incl. `note`, `stopCount`, `longestStopSeconds`), `Journey`, `DriveEvent`, `SavedPlace`.
- **Location & Car:** Play Services Location `21.3.0` (`FusedLocationProviderClient` at 1s cadence) + `androidx.car.app:app:1.4.0` (`CarConnection`).

## Repository Layout
- `app/` — Android application module (`com.drivepulse.app`)
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` — Gradle project configuration
- `.github/workflows/build-apk.yml` — CI workflow: runs `testDebugUnitTest assembleDebug`, publishes `DrivePulse-v<VERSION>.apk` to GitHub Releases, and uploads a debug APK artifact backup.

## Core Features Already Built (v1.7.1)
- **Background Tracking (`DriveTrackerService` / `TelemetryFilters` / `TripIdleTracker`):** ForegroundService (`START_NOT_STICKY`, ignoring `null` intents) auto-started via Paired Car Bluetooth + Android Auto (wired USB & wireless). Uses `CarConnectionReceiver` -> `DriveTrackerService.syncAndroidAutoState(context)` with a 45-second handshake window. Save-First persistence runs on `DrivePulseApp.appScope` (`NonCancellable` + `@Transaction` atomic DAO writes) with an `isSaving` guard reset in `finally`, rescuing partial trips in `onDestroy()`, and running reverse geocoding strictly *after* DB commit using the saved/merged coordinates. Safe `startForegroundService()`/`stop()` wrappers prevent background start/stop crashes. Start-of-drive & end-of-drive idle trimming (`TripIdleTracker`) anchors `startLat`/`startLng` to the first accurate GPS fix while deferring `startTimeMillis`, stop counts, traffic time, and unlock checks until rollout (`>= 5 km/h` or `>= 15 m`), and trims `endTimeMillis` back to `lastMovingTimeMillis` (`>= 5 km/h`) while rolling back any trailing parked stop time, count, and longest-stop impact. Distance accumulation uses a separate `lastAcceptedDistanceLocation` anchor (`<= 50m`, step `>= 1.5m`, implied speed `<= 60 m/s`), and `lastLocation` only updates on valid `<= 50m` fixes. Moving average speed counts samples `>= 5 km/h` (weighted by `movingSeconds` in aggregates), while `STOPPED_SPEED_THRESHOLD_KMH = 2 km/h` governs `stoppedSeconds` and `stopCount`. Screen-unlock distractions require `hasStartedMoving`, fresh GPS (`<= 3s`), a 3-second confirmation with `>= 15m` physical displacement (cancelled when tracking stops), and exclude the final 15-second grace window relative to the effective driving end. Tracks full stops (`< 2 km/h` for `>= 3s` after moving) and longest stop duration, and optionally auto-merges short pit stops (`<= 10 min`, skipping out-and-back round trips within 500m). Optional silent **Post-Drive Summary Notification** on a separate `"Trip Summaries"` channel posted after geocoding, deep-linking directly to `TripDetailScreen` via `EXTRA_TRIP_ID`. Uses monochrome `ic_stat_drivepulse` notification icon.
  - **IMPORTANT:** `ACTION_CAR_CONNECTION_UPDATED` carries no Intent extras; always query `CarConnection(context).type`.
- **Diagnostics Log (`DiagnosticsLog` / `DiagnosticsBuffer`):** 100% offline 60-entry ring buffer in local `SharedPreferences` logging BT/AA triggers, match/reject reasons, trip starts/finishes/skips/saves (with rounded coords and `trim=+Xm start / -Ym end` when idle was trimmed), auto-merges, per-endpoint geocoded places (`s=...(saved) e=...(nominatim)`), ignored/trimmed unlocks, and service errors. Viewable, copyable, and clearable inside `SettingsScreen`.
- **Event Detection (`MotionClassifier.classifyGpsDelta`):** Pure GPS-speedometer delta event detection: harsh brake `<= -3.2 m/s²`, rapid accel `>= +2.8 m/s²`, speed gate `>= 12 km/h`, GPS accuracy `<= 25 m`, 3s debounce. Auto-skips parked trips `< 0.2 km`. **Never re-introduce accelerometer desk-test fallbacks.**
- **Scoring (`SafetyScoreCalculator`):** Base `100`, `-5/10km` harsh brakes, `-3/10km` rapid accel, `-2` per screen unlock (`> 15 km/h`), normalized (`>= 1.0 km`) and clamped `[0, 100]`.
- **Saved Places, Geocoder & Trip Merging (`TripNameResolver` / `TripMerger`):** Checks user `SavedPlace` geofences (300 m radius, closest wins) first, skipping Nominatim on match. Falls back to OpenStreetMap Nominatim (`suburb ?: village ?: town ?: city ?: hamlet ?: neighbourhood ?: county ?: state`, never `road`), then offline Android `Geocoder` (`locality ?: subAdminArea ?: adminArea`, never `subLocality`). `formatTripTimeRangeSubtitle` renders `Wed, Dec 23 • 5:18 pm – 5:46 pm`; `TelemetryFilters.formatDurationMinutes` renders `>= 60 min` as `Xh Ym`; `TelemetryFilters.formatJourneyDateRange` collapses same-day journeys to `Dec 26`. `TripMerger` handles auto-merging short pit stops and manual chronological merging (`Merge into 1 Trip`).
- **Data Safety (`CsvExporter` / `BackupSerializer`):** Native `CreateDocument("text/csv")` direct save-to-Files CSV export + secondary Share CSV + CSV import; zero-dependency RFC 8259 full JSON backup & restore (`DriveSession` incl. coords/moving/stopped/stopCount/longestStopSeconds/note, `Journey`, `DriveEvent`, `SavedPlace`) with deduplication by trip start/end timestamps and place name + proximity.
- **Stealth 85/10/5 Midnight Violet UI (`DashboardScreen` / `SettingsScreen` / `PulseComponents`):** Full-bleed round adaptive launcher icon (`mipmap-anydpi-v26`), 2-page `HorizontalPager` with `BackHandler` (Trips search → multi-select → Trips → Overview → exit), neutral frosted slate controls/pills reserving Violet→Dusty Rose exclusively for the 24-bar Pulse meter, ambient hero glow, and circular Drive button rim. Dedicated full-screen `SettingsScreen` with primary Full Backup `.json`, Background Readiness pills, Auto-Drive & Notification toggles, and modal sub-pickers (Car Bluetooth, Saved Places + Save Current Location, Diagnostics Log). Collapsible Month sections + inline Quick Search in Trip Logbook, muted champagne-gold (`#D4AF6A`) accent bar on Journey rows, centered middle dots (`·`), neutral silver-white progress bars (amber `< 85%`), muted semantic tints (`SageMint` / `CoralMuted` / `QuietMutedGrey`), and pulsing Drive/Stop button with 1-tap confirmation dialog.
- **Trip Detail (`TripDetailScreen`):** Start–end time range top bar subtitle, inline edit pencil dialog for trip name, 1-line note, and `"Save Start/End as Place"` chips, editorial Pulse hero + 24-bar meter, unified 4-metric strip (`Xh Ym` when `>= 60m`), slim silver-white Moving vs. Traffic bar (`< 2 km/h` = stopped) with stop count & longest stop caption, strict GPS-first Route Intelligence (`startDist <= 500m && endDist <= 500m`, explicit `"A → B"` fallback only when coords missing), hairline-separated Driving Event Timeline with tappable Google Maps `geo:` pins, semantic Score Breakdown, and data-specific Coaching Insight.
- **Journey Detail (`JourneyDetailScreen`):** Multi-day clubbed road trips with collapsed same-day date subtitle, Pulse hero + 24-bar meter, unified 4-metric strip, and hairline-separated leg list.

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
