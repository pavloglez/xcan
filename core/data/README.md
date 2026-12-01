# `:core:data` — Repositories, Foreground Logging, Sync & Platform Sensors

Single source of truth coordinating encrypted Room persistence (`:core:database`), BLE/CAN hardware streams (`:core:bluetooth`), DataStore user preferences, background `LoggingService` / `WorkManager` jobs, and Android GPS/IMU sensors.

- **Namespace:** `com.pavloglez.xcan.core.data`
- **Plugins:** `com.android.library`, `hilt`, `ksp`
- **Depends On:** `:core:model`, `:core:can`, `:core:database`, `:core:network`, `:core:bluetooth`
- **Consumed By:** `:app`, all `:feature:*` modules

## Package & File Index

### `com.pavloglez.xcan.core.data` — Public Repositories & Foreground Service

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `CanBusRepository.kt` | `CanExportFormat`, `CanBusRepository` | Domain contract for ECU discovery, CAN monitoring, frame capture, `candump`/CSV export, and TX audit observation. |
| `CarRepository.kt` | `CarRepository` | Vehicle profile CRUD, atomic active-car switching, and odometer persistence on `DispatcherProvider.io`. |
| `LoggingRepository.kt` | `LoggingRepository` | OBD-II `LogSession` lifecycle (`start`/`pause`/`resume`/`stop`), batch sample writes, and `exportSessionCsv()`. |
| `LoggingService.kt` | `LoggingService` | `connectedDevice` Foreground Service buffering `BleDataSource.telemetry` and flushing batches every `500ms`; exposes `LoggingService.loggingState`. |
| `LoggingState.kt` | `LoggingState` | Sealed process-wide state (`Idle`, `Recording`, `Paused`) for active foreground telemetry capture. |
| `MaintenanceRepository.kt` | `MaintenanceRepository` | Active-car maintenance logs, auto-seeded `ServiceSchedule`s, and remote sync via `XCanApiService`. |
| `TelemetryRepository.kt` | `TelemetryRepository` | Rolling `TelemetryFrame` persistence, batch insertion, and timestamp-based pruning. |
| `UserPreferencesRepository.kt` | `UserPreferencesRepository` | DataStore wrapper for Metric/Imperial units, ISO 15765-4 protocol override, and per-car selected/discovered PIDs. |

### `com.pavloglez.xcan.core.data.di` — Dependency Injection

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `DataModule.kt` | `DataModule` | Provides `@Singleton DataStore<Preferences>` (`"user_preferences"`). |
| `DispatchersModule.kt` | `DispatchersModule` | Provides `@Singleton DispatcherProvider` backed by `DefaultDispatcherProvider`. |
| `RepositoryModule.kt` | `RepositoryModule` | `@Binds` `SensorRepository`, `CanBusRepository`, `LocationTelemetrySource`, and `MotionSensorSource`. |

### `com.pavloglez.xcan.core.data.repository` — Interface Implementations

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `CanBusRepositoryImpl.kt` | `CanBusRepositoryImpl` | Mutex-guarded `500`-frame / `500ms` CAN capture batching, `1,000`-row paged `candump`/CSV export, ECU caching, and TX audit persistence. |
| `SensorRepositoryImpl.kt` | `SensorRepositoryImpl` | Catalog of 20 standard SAE J1979 PIDs (`0104`..`01A6`) plus runtime custom sensor registration and fallback PID lookup. |

### `com.pavloglez.xcan.core.data.sync` — Background Cloud Sync

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `SyncHelper.kt` | `SyncHelper` | Enqueues network-constrained unique `SyncWorker` (`"MaintenanceSyncWork"`) in `WorkManager`. |
| `SyncWorker.kt` | `SyncWorker` | `@HiltWorker CoroutineWorker` invoking `MaintenanceRepository.syncLogs()` with retry semantics. |

### `com.pavloglez.xcan.core.data.telemetry` — Platform Positioning & Inertial Streams

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `AndroidLocationSource.kt` | `AndroidLocationSource` | Permission-guarded `LocationManager` `callbackFlow` (`200ms` interval) emitting `GeoFix` for Track Mode lap gates. |
| `AndroidMotionSource.kt` | `AndroidMotionSource` | `SensorManager` (`TYPE_LINEAR_ACCELERATION`) `callbackFlow` (`80ms` throttle) emitting lateral/longitudinal G-force `MotionReading`s. |

## Architecture & Runtime Contracts

- **DI Split:** `CarRepository`, `LoggingRepository`, `MaintenanceRepository`, `TelemetryRepository`, and `UserPreferencesRepository` are constructor-injected directly; `CanBusRepository`, `SensorRepository`, `LocationTelemetrySource`, and `MotionSensorSource` are bound via interfaces in `RepositoryModule`.
- **Service Registration:** `LoggingService` is declared in `:app/src/main/AndroidManifest.xml` with `foregroundServiceType="connectedDevice"`.
- **Dispatchers:** All Room and file export I/O executes on injected `DispatcherProvider.io`.

## Tests (`src/test/java/com/pavloglez/xcan/core/data/`)

- `CanBusRepositoryImplTest.kt` — Batched CAN frame recording, `CANDUMP`/`CSV` streaming export, and `txAuditEvents` persistence.
- `LoggingCsvExportTest.kt` — `LoggingRepository.exportSessionCsv` header, elapsed seconds, and PID metadata columns.
- `MaintenanceRepositoryTest.kt` — `addLog`, active-car `getAllLogs` flow mapping, and `syncLogs` remote-to-DAO pipeline.
- `sync/SyncWorkerTest.kt` — Robolectric `TestListenableWorkerBuilder` verification of worker success/retry states.
- `fakes/FakeMaintenanceDao.kt`, `fakes/FakeXCanApiService.kt` — Test fake implementations.
