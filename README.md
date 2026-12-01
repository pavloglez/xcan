# XCan - Vehicle Diagnostics & Telemetry Dashboard

XCan is an offline-first and reactive Android application designed for real-time vehicle maintenance and OBD2 diagnostic operations.

|  |  |
| ------------- | ------------- |
| <img width="1272" height="2772" alt="Screenshot_2026-09-15-16-06-47-06_25b065d89fc63dcc79b4748f92127b83" src="https://github.com/user-attachments/assets/ce44567a-f890-422b-890f-4bf4a5c2a5db" /> | <img width="1272" height="2772" alt="Screenshot_2026-09-15-16-07-03-82_25b065d89fc63dcc79b4748f92127b83" src="https://github.com/user-attachments/assets/b84d963e-b241-4761-acb0-fe83f57544b1" /> | 
<img width="1272" height="2772" alt="Screenshot_2026-09-15-16-06-54-75_25b065d89fc63dcc79b4748f92127b83" src="https://github.com/user-attachments/assets/a86219ce-5ac2-489d-b16d-8a8ede911505" />  | <img width="1272" height="2772" alt="Screenshot_2026-09-15-16-07-10-73_25b065d89fc63dcc79b4748f92127b83" src="https://github.com/user-attachments/assets/9a4e0d03-884f-4139-a0d0-d060d0a63fb6" />  |





## Architecture

This project follows a clean multi-module architecture adhering to MVI (Model-View-Intent) principles. State flows unidirectionally, with `ViewModel`s exposing a single `StateFlow` and accepting discrete intents.

### Modules (14 Total)

**Core Infrastructure:**
- [`:app`](app/README.md) - Application root, SQLCipher + Hilt setup, type-safe Navigation Compose, persistent chrome.
- [`:core:model`](core/model/README.md) - Pure Kotlin domain models, SAE J1979 PID decoders, track math, coroutine dispatchers (zero Android imports).
- [`:core:can`](core/can/README.md) - CAN frame parser, ISO-TP reassembler, UDS codec, 8-shard filter planner, TX safety policy.
- [`:core:bluetooth`](core/bluetooth/README.md) - Kable BLE GATT transport, ELM327/STN parser, OBD-II polling, CAN bus snooping.
- [`:core:database`](core/database/README.md) - SQLCipher v6 encrypted Room DB, 10 entities, 7 DAOs, Keystore passphrase.
- [`:core:data`](core/data/README.md) - Repositories, foreground `LoggingService`, DataStore, WorkManager, GPS/IMU sources.
- [`:core:network`](core/network/README.md) - Retrofit API, maintenance sync DTO, offline-first background sync.
- [`:core:ui`](core/ui/README.md) - Telemetry Spec-01 Zero-Glass theme, Space Mono font, `ChassisPanel`, `TactileKey`, `OscilloscopeTrace`, `XCanSprings`.

**Feature Modules:**
- [`:feature:dashboard`](feature/dashboard/README.md) - Live 6-instrument Bento cockpit, Track Mode lap timer, BLE scanner, PID selector.
- [`:feature:canbus`](feature/canbus/README.md) - 4-tab CAN analyzer (SCAN/SNIFF/TX/UDS/LOGS), ECU discovery, 4-gate TX console, candump/CSV export.
- [`:feature:diagnostics`](feature/diagnostics/README.md) - Mode 03/07/0A DTC scanner, Mode 02 freeze-frame, Mode 0101 readiness grid, 1.2s Mode 04 clear.
- [`:feature:logging`](feature/logging/README.md) - Telemetry archive, synchronized `OscilloscopeTrace` playback analyzer, SAF CSV export.
- [`:feature:maintenance`](feature/maintenance/README.md) - Service interval `SegmentedMeter`, maintenance logbook, live PID 01A6 odometer sync.
- [`:feature:config`](feature/config/README.md) - Metric/Imperial toggle, ISO 15765-4 protocol selector, BLE adapter plate, feature launch keys.

**Documentation:**
- **Start Here:** [`NAVIGATION.md`](NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops), global invariants.
- **Each Module:** `<module>/NAVIGATION.md` (internal dependency flow + public contracts) + `<module>/README.md` (detailed architecture).
- **Design System:** [`DESIGN.md`](DESIGN.md) — Telemetry Spec-01 tokens, typography, Zero-Glass (no glassmorphism), mechanical UI kit.

## Technology Stack

- **Language:** Kotlin 2.2.10
- **Android Gradle Plugin (AGP):** 9.4.0 (compileSdk 36, minSdk 33, targetSdk 36)
- **UI Toolkit:** Jetpack Compose (Material 3) with Compose BOM 2026.02.01
- **Visual Effects:** Zero-Glass hardware aesthetic with Telemetry Spec-01 tokens (no blur/glassmorphism)
- **Telemetry Charting:** Vico Compose (v2.1.2)
- **Navigation:** Jetpack Navigation Compose (v2.8.0) with Kotlinx Serialization type-safe routes
- **Dependency Injection:** Dagger Hilt (v2.60.1)
- **Local Persistence & Security:** Room Database (v2.6.1) encrypted with SQLCipher (v4.6.1) and AndroidX Security Crypto MasterKey (AES256_GCM)
- **User Preferences:** Jetpack DataStore Preferences (v1.0.0)
- **Bluetooth LE:** Kable (v0.30.0)
- **Background Work & Services:** Android Foreground Service (`LoggingService`) & WorkManager (v2.9.0)
- **Networking:** Retrofit (v2.11.0) & OkHttp (v4.12.0)

## Setup & Building

1. Ensure you have Android Studio (Koala Feature Drop or newer) installed with JDK 11+.
2. Clone this repository:
   ```bash
   git clone https://github.com/pavloglez/carSync.git
   ```
3. Open the project in Android Studio.
4. Sync Gradle.
5. Run unit tests to verify system integrity:
   ```bash
   ./gradlew test
   ```
6. Build debug APK:
   ```bash
   ./gradlew assembleDebug
   ```

## Features

- **Real-Time Telemetry Dials:** Custom-drawn Compose Canvas gauges (Speed, RPM, Boost, Coolant, Load) running at 60+ FPS with zero jank.
- **Dynamic Sensor Discovery:** Discovers ECU-supported OBD-II PIDs dynamically via SAE J1979 discovery bitmasks (`0100`, `0120`, `0140`, etc.).
- **Priority Command Scheduling:** `ObdCommandScheduler` intelligently interleaves high-priority telemetry (RPM/Speed) with low-frequency sensor queries (temperatures).
- **Persistent Background Telemetry:** Background `LoggingService` records live sensor frames to the database even when the app is in the background or device is locked.
- **Interactive Session Visualizer:** Multi-metric Vico timeseries charts for analyzing recorded drives, peak RPM, and sensor telemetry.
- **DTC Diagnostic Scanner:** Scans Stored, Pending, and Permanent Fault Codes with safe-clearing confirmation dialogs.
- **Hardware-Level Encryption:** SQLCipher 256-bit AES-GCM database encryption with keys secured in Android Keystore via `EncryptedSharedPreferences`.
- **Multi-Car Management & Preference System:** Seamless car profile switching with dynamic Metric/Imperial unit conversions.

## Design

XCan follows **Telemetry Spec-01** (Stitch `projects/14137609550034891572`), a retro-futuristic automotive instrument aesthetic inspired by Dieter Rams industrial design and Teenage Engineering hardware. The UI features:

- **Zero-Glass Discipline:** No blurred glassmorphism. Depth conveyed through `1dp` hairline borders, inner cutouts, and `3dp` mechanical key lips.
- **Hardware Metaphor:** Anodized graphite chassis (`#0D0E0F`–`#343536`), silkscreened Chalk bezels (`#E8E8E6`), Vermilion (`#FF4400`), and LED Amber (`#FFB800`).
- **Tabular Monospace:** Bundled offline **Space Mono** (`tnum` tabular figures) for jitter-free high-frequency CAN/OBD polling readouts.
- **Tactile Interaction:** Mechanical `TactileKey` pushbuttons, `XCanSprings` motion physics, and Emil Kowalski spring-interpolated animations.
- **Custom Hardware Components:** `ChassisPanel`, `SegmentedMeter`, `OscilloscopeTrace` (dot-matrix waveform scope), and `GhostReadout` LCD-style displays.

See [`DESIGN.md`](DESIGN.md) for detailed design tokens and component specifications.

## License

See [LICENSE](LICENSE) for full details.

