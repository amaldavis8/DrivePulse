# DrivePulse (Android • Kotlin • Jetpack Compose • Material 3)

Offline, zero-cloud driving analytics and safety habit tracker using Room (SQLite), Android Sensors, `FusedLocationProviderClient`, and `CarConnection`.

## Quick Start (Android Studio)
1. Unzip `DrivePulse.zip` and open the `DrivePulse` folder in **Android Studio Ladybug (2024.2+)** or newer.
2. Wait for Gradle Sync to finish (no API keys or cloud configuration required).
3. Click **Run** on an Android Emulator or physical Android device (Android 8.0 / API 26+).
4. Tap **Simulate 15-min Commute** (bottom-right button) to run a 5-second simulated trip and watch the 30-day score, habit bars, and recent trips list update live.

## Module Overview
- `data/local/` — Room `DriveSession` entity, `DriveDao`, `MonthlyMetrics`, and `DrivePulseDatabase` (seeded with 3 sample trips on first launch).
- `domain/SafetyScoreCalculator.kt` — Local 0–100 scoring math (-5/harsh brake per 10 km, -3/rapid accel per 10 km, -2/screen unlock).
- `domain/DriveSimulator.kt` — 5-second simulated 15-minute commute generator for instant testing.
- `service/DriveTrackerService.kt` — Persistent Foreground Service using `TYPE_LINEAR_ACCELERATION` (3s debounce), `FusedLocationProviderClient` (4s / 10m), and screen unlock detection above 15 km/h.
- `receiver/CarConnectionReceiver.kt` — Auto-starts/stops tracking on Car Bluetooth or Android Auto connection updates.
- `ui/dashboard/` — Dark-mode-first Jetpack Compose Material 3 telematics dashboard.
