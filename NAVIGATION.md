# XCan Codebase Navigation Index

Master architectural and file-routing index for **XCan** (offline-first Android OBD-II telemetry, diagnostics, CAN-bus analyzer, and maintenance platform). Start here to locate the right module and entrypoint in ≤2 hops instead of scanning the repository.

---

## 1. Module Topology (14 Gradle Modules)

```text
:app ──┬──► :feature:dashboard   ──► :core:{ui, model, data, bluetooth}
       ├──► :feature:canbus      ──► :core:{ui, model, data, bluetooth, can}
       ├──► :feature:diagnostics ──► :core:{ui, model, data, bluetooth}
       ├──► :feature:logging     ──► :core:{ui, model, data}
       ├──► :feature:maintenance ──► :core:{ui, model, data, bluetooth}
       ├──► :feature:config      ──► :core:{ui, model, data, bluetooth}
       └──► :core:{ui, model, data, bluetooth, can}

:core:data ──────► :core:{model, can, database, network, bluetooth}
:core:bluetooth ─► :core:{model, can}
:core:can ───────► :core:model
:core:database ──► :core:model
:core:network ───► :core:model
:core:ui ────────► (leaf UI module — zero project dependencies)
:core:model ─────► (leaf domain module — zero project/Android dependencies)
```

| Module | Doc | One-Line Scope |
| :--- | :--- | :--- |
| `:app` | [`app/README.md`](app/README.md) | `XCanApplication` (SQLCipher + Hilt), `MainActivity`, `XCanAppShell`, type-safe `NavHost`. |
| `:core:model` | [`core/model/README.md`](core/model/README.md) | Pure Kotlin domain models, `StandardPid` decoders, `TrackSessionTracker`, `DispatcherProvider`. |
| `:core:can` | [`core/can/README.md`](core/can/README.md) | Pure Kotlin CAN frame parser, 8-shard filter planner, ISO-TP reassembler, UDS codec, `TxSafetyPolicy`. |
| `:core:bluetooth` | [`core/bluetooth/README.md`](core/bluetooth/README.md) | Kable BLE GATT transport (`KableElmTransport`), OBD-II polling (`BleDataSource`), CAN engines (`CanBusDataSource`). |
| `:core:database` | [`core/database/README.md`](core/database/README.md) | SQLCipher-encrypted Room DB (`XCanDatabase` v6), 10 entities, 7 DAOs, Keystore passphrase setup. |
| `:core:data` | [`core/data/README.md`](core/data/README.md) | Repositories, foreground `LoggingService`, DataStore preferences, `SyncWorker`, Android GPS/IMU sources. |
| `:core:network` | [`core/network/README.md`](core/network/README.md) | Retrofit `XCanApiService` and `MaintenanceLogDto` for background maintenance sync. |
| `:core:ui` | [`core/ui/README.md`](core/ui/README.md) | `Telemetry Spec-01` Zero-Glass theme, `Space Mono` type, `XCanSprings`, hardware Compose kit (`ChassisPanel`, `TactileKey`, `OscilloscopeTrace`). |
| `:feature:dashboard` | [`feature/dashboard/README.md`](feature/dashboard/README.md) | Live 6-instrument Bento telemetry cockpit, Track Mode lap timer, BLE scanner dialog, PID selector sheet. |
| `:feature:canbus` | [`feature/canbus/README.md`](feature/canbus/README.md) | 4-tab CAN analyzer (`SCAN`, `SNIFF`, `TX/UDS`, `LOGS`), ECU discovery map, 4-gate TX console, `candump`/CSV export. |
| `:feature:diagnostics` | [`feature/diagnostics/README.md`](feature/diagnostics/README.md) | Mode `03`/`07`/`0A` DTC scanner, `1.2s` hold-to-clear Mode `04`, Mode `02` freeze-frame, Mode `0101` readiness grid. |
| `:feature:logging` | [`feature/logging/README.md`](feature/logging/README.md) | Telemetry session archive, synchronized `OscilloscopeTrace` waveform playback analyzer, SAF CSV export. |
| `:feature:maintenance` | [`feature/maintenance/README.md`](feature/maintenance/README.md) | Service interval `SegmentedMeter` tracker, maintenance logbook, live PID `01A6` odometer sync. |
| `:feature:config` | [`feature/config/README.md`](feature/config/README.md) | Metric/Imperial toggle, ISO 15765-4 protocol selector, live BLE adapter plate, Maintenance/CAN launch keys. |

---

## 2. Task-to-Code Routing Table

| Task / Area | Primary Files to Read First |
| :--- | :--- |
| **Add or modify an OBD-II PID** | `core/model/.../StandardPid.kt` -> `ObdConstants.kt` -> `core/data/.../repository/SensorRepositoryImpl.kt` -> `core/bluetooth/.../ObdParser.kt` |
| **BLE GATT connect / AT framing / ELM vs STN init** | `core/bluetooth/.../internal/KableElmTransport.kt`, `GattProfileResolver.kt`, `ElmLineAssembler.kt`, `BleLink.kt` |
| **Live OBD polling loop / link voltage / RTT** | `core/bluetooth/.../internal/BleDataSourceImpl.kt`, `ObdCommandScheduler.kt` |
| **DTC scan / Mode 0101 readiness / Mode 02 freeze-frame** | `core/bluetooth/.../DtcParser.kt`, `ReadinessParser.kt`, `FreezeFrameParser.kt` -> `feature/diagnostics/.../DiagnosticsViewModel.kt` |
| **CAN bus sniffing, sharded sweep, or ECU UDS discovery** | `core/can/.../CanFrameParser.kt`, `CanShardPlanner.kt`, `IsoTpReassembler.kt`, `UdsCodec.kt` -> `core/bluetooth/.../internal/CanMonitorSession.kt`, `EcuDiscoveryEngine.kt` |
| **CAN / UDS transmit safety gates & audit trail** | `core/can/.../TxSafetyPolicy.kt` -> `core/bluetooth/.../internal/CanTransmitter.kt`, `UdsClient.kt` -> `feature/canbus/.../CanBusViewModel.kt` |
| **Room tables, migrations, or SQLCipher encryption** | `core/database/.../XCanDatabase.kt`, `di/DatabaseModule.kt`, `dao/*`, `entity/*` |
| **Background telemetry recording or CSV/candump export** | `core/data/.../LoggingService.kt`, `LoggingRepository.kt`, `repository/CanBusRepositoryImpl.kt` -> `core/can/.../CandumpFormatter.kt` |
| **Track Mode lap timing, GPS gates, or G-force IMU** | `core/model/.../TrackTelemetryModels.kt` -> `core/data/.../telemetry/AndroidLocationSource.kt`, `AndroidMotionSource.kt` -> `feature/dashboard/.../ui/TrackModeContent.kt` |
| **Design tokens, springs, haptics, or hardware widgets** | [`DESIGN.md`](DESIGN.md) -> `core/ui/.../theme/{Color,Type,Motion,XCanTokens}.kt` -> `core/ui/.../components/{TelemetryHardwareKit,OscilloscopeTrace,HwNavigationChrome}.kt` |
| **Top-level navigation, routes, or persistent chrome** | `app/.../AppNavigation.kt`, `XCanAppShell.kt`, `MainActivity.kt` |
| **Architecture & module doc guardrails** | `app/src/test/java/com/pavloglez/xcan/KonsistArchitectureTest.kt` |

---

## 3. Global Architectural Invariants

1. **Pure Domain & CAN Cores:** `:core:model` and `:core:can` must have **zero** `android.*` or `androidx.*` imports (enforced by `KonsistArchitectureTest`).
2. **Unidirectional State (MVI):** All `ViewModel` classes must reside in `..presentation..`, keep `MutableStateFlow` private, and expose only immutable `StateFlow` (plus optional `val effect: Flow<...>`). Never pass `ViewModel` instances below `*Route` composables.
3. **Injected Dispatchers:** Inject `DispatcherProvider` (`:core:model`, bound in `:core:data/di/DispatchersModule.kt`); never hardcode `Dispatchers.IO` or `Dispatchers.Default` in repositories, services, or ViewModels.
4. **Serialized Hardware Access:** `KableElmTransport` is the sole owner of the active BLE peripheral (`commandMutex`). Pause background OBD polling (`BleDataSource.setPollingPaused`) during multi-command diagnostics or CAN sessions, and restore adapter defaults inside `withContext(NonCancellable)`.
5. **Zero-Glass Hardware UI (`Telemetry Spec-01`):** Follow [`DESIGN.md`](DESIGN.md) — anodized graphite surfaces (`#0D0E0F`..`#343536`), silkscreened `Chalk` (`#E8E8E6`), `Vermilion` (`#FF4400`), `Amber` (`#FFB800`), offline `Space Mono` (`tnum`), `1dp` hairline borders, `3dp` mechanical key lips, and `XCanSprings`. Do **not** introduce blur/glassmorphism libraries.
6. **Module Documentation Sync:** Every production `.kt` file in `src/main` must be listed in its module's `README.md` (enforced by `KonsistArchitectureTest`).

---

## 4. Build & Verification Commands

- **Unit & Architecture Tests (all modules):** `./gradlew test`
- **Single Module Unit Tests:** `./gradlew :core:bluetooth:testDebugUnitTest` (or target module path)
- **Architecture & Doc-Sync Guard Only:** `./gradlew :app:testDebugUnitTest --tests "com.pavloglez.xcan.KonsistArchitectureTest"`
- **Assemble Debug APK:** `./gradlew assembleDebug`
