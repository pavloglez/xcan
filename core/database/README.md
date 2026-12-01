# `:core:database` — SQLCipher-Encrypted Room Persistence

Local persistence layer implementing Room Database (`Version 6`) encrypted at rest with 256-bit SQLCipher and an Android Keystore-backed `MasterKey`.

- **Namespace:** `com.pavloglez.xcan.core.database`
- **Plugins:** `com.android.library`, `hilt`, `ksp`
- **Depends On:** `:core:model` (+ Room, SQLCipher, AndroidX Security Crypto, Gson)
- **Consumed By:** `:core:data`

## Package & File Index

### `com.pavloglez.xcan.core.database` — Database & Type Converters

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `XCanDatabase.kt` | `XCanDatabase`, `MIGRATION_5_6` | Room `@Database(version = 6, exportSchema = false)` wiring 10 entities, 7 DAOs, and DDL migration `5 -> 6` (CAN & TX tables). |
| `Converters.kt` | `Converters` | Gson `@TypeConverter` serializing `Map<String, Float>` sensor maps on `TelemetryFrameEntity`. |

### `com.pavloglez.xcan.core.database.di` — Dependency Injection

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `DatabaseModule.kt` | `DatabaseModule` | Generates/loads 32-byte passphrase via `EncryptedSharedPreferences` (`AES256_GCM` `MasterKey`) and provides `@Singleton XCanDatabase` + all 7 DAOs. |

### `com.pavloglez.xcan.core.database.dao` — Data Access Objects

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `CanBusDao.kt` | `CanBusDao` | Reactive queries and paged frame access (`getFramesPage`) for `can_sessions`, `can_frames`, `ecu_nodes`, and `tx_audit_logs`. |
| `CarProfileDao.kt` | `CarProfileDao` | CRUD, `updateOdometer`, and `@Transaction setActiveProfile` on `car_profiles`. |
| `LogEntryDao.kt` | `LogEntryDao` | Batch inserts and chronological `Flow` queries by `sessionId` on `log_entries`. |
| `LogSessionDao.kt` | `LogSessionDao` | Session lifecycle CRUD, active-session lookup, and archive observation on `log_sessions`. |
| `MaintenanceDao.kt` | `MaintenanceDao` | Vehicle-scoped maintenance record insertion, deletion, and `Flow` observation on `maintenance_logs`. |
| `ServiceScheduleDao.kt` | `ServiceScheduleDao` | Preventive interval schedule CRUD and `recordService` updates on `service_schedules`. |
| `TelemetryDao.kt` | `TelemetryDao` | Snapshot insertion, rolling `getRecentTelemetry(limit)`, and age-based pruning on `telemetry_frames`. |

### `com.pavloglez.xcan.core.database.entity` — Room Entities & Mappers

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `CanFrameEntity.kt` | `CanFrameEntity` | Table `can_frames` — FK to `can_sessions(id)` (`CASCADE`), indexed on `(sessionId, timestampUs)`, raw `ByteArray` payload. |
| `CanSessionEntity.kt` | `CanSessionEntity` | Table `can_sessions` — CAN capture session metadata (`busProfile`, counts, `gatewayStatus`). |
| `CarProfileEntity.kt` | `CarProfileEntity`, `toDomainModel()`, `toEntity()` | Table `car_profiles` — Stored vehicle garage profile and active selection flag. |
| `EcuNodeEntity.kt` | `EcuNodeEntity` | Table `ecu_nodes` — Composite PK `(busProfile, responseId)` caching discovered ECU VIN/part/SW/DTC count. |
| `LogEntryEntity.kt` | `LogEntryEntity`, `toDomainModel()`, `toEntity()` | Table `log_entries` — FK to `log_sessions(id)` (`CASCADE`), single timestamped PID reading. |
| `LogSessionEntity.kt` | `LogSessionEntity`, `toDomainModel()`, `toEntity()` | Table `log_sessions` — OBD-II telemetry recording session header. |
| `MaintenanceLogEntity.kt` | `MaintenanceLogEntity`, `toDomainModel()`, `toEntity()` | Table `maintenance_logs` — FK to `car_profiles(id)` (`CASCADE`), service log entry. |
| `ServiceScheduleEntity.kt` | `ServiceScheduleEntity`, `toDomainModel()`, `toEntity()` | Table `service_schedules` — Mileage/month preventive maintenance schedule row. |
| `TelemetryFrameEntity.kt` | `TelemetryFrameEntity`, `toDomainModel()`, `toEntity()` | Table `telemetry_frames` — Multi-PID telemetry snapshot row. |
| `TxAuditEntity.kt` | `TxAuditEntity` | Table `tx_audit_logs` — Immutable record of allowed or policy-denied CAN/UDS transmit attempts. |

## Architecture & Runtime Contracts

- **Native Library Requirement:** `System.loadLibrary("sqlcipher")` is invoked at startup in `XCanApplication.onCreate()` (`:app`) before Room opens `"xcan-database"`.
- **Blocking Non-Flow DAO Calls:** Non-`Flow` DAO methods are synchronous (non-`suspend`); callers in `:core:data` must invoke them on `DispatcherProvider.io`.
- **Module Boundary:** Only `:core:data` depends on `:core:database`; `:feature:*` modules consume domain models from `:core:model`.

## Tests

- None currently in `:core:database` (DAO behavior is exercised via repository tests in `:core:data`).
