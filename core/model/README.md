# `:core:model` — Domain Models & Pure Contracts

Pure Kotlin domain layer containing shared value objects, SAE J1979 PID decoders, track/lap math, CAN/UDS operation contracts, and coroutine dispatcher abstractions. Enforced free of `android.*` and `androidx.*` imports by `KonsistArchitectureTest`.

- **Namespace:** `com.pavloglez.xcan.core.model`
- **Plugin:** `com.android.library`
- **Depends On:** None (leaf module)
- **Consumed By:** `:app`, all `:core:*` modules (except `:core:ui`), and all `:feature:*` modules

## Package & File Index

### `com.pavloglez.xcan.core.model` (`src/main/java/com/pavloglez/xcan/core/model/`)

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `AdapterCapabilities.kt` | `AdapterChipset`, `AdapterCapabilities` | Chipset identity (`ELM327`, `STN`), firmware strings, GATT profile name, and STN feature flags (`STMA`, `STPX`, secondary CAN). |
| `CanBusProfile.kt` | `CanBusProfile` | Physical/logical CAN bus profiles (`AUTO`, `HS_CAN_*`, `MS_CAN_125`, `SW_CAN_33`) mapped to `ATSPx` / `STPx` commands and baud rates. |
| `CanFrame.kt` | `CanFrame` | Timestamped 11-bit or 29-bit Classic CAN frame value object with `dlc`, `idHex()`, and `dataHex()` helpers. |
| `CanOperations.kt` | `GatewayStatus`, `DiscoveryOptions`, `DiscoveryEvent`, `MonitorMode`, `CanFilter`, `MonitorConfig`, `MonitorWarning`, `MonitorStats`, `CanIdSummary`, `UdsResponse`, `UdsDidReading`, `TxRequest`, `TxContext`, `TxDecision`, `TxDenialCode`, `TxResult`, `CanSessionSummary`, `TxAuditRecord` | Domain contracts for ECU topology discovery, CAN bus capture/sharding, UDS DID polling, 4-gate TX safety decisions, and TX audit trails. |
| `CarProfile.kt` | `CarProfile` | Vehicle profile model (`id`, `name`, `make`, `model`, `year`, `isActive`, `odometerKm`). |
| `DiagnosticsModels.kt` | `MonitorState`, `ReadinessMonitor`, `ImReadinessStatus`, `FreezeFrameSnapshot`, `EcuScanUnitState`, `EcuScanUnit`, `DtcScanProgress` | Models for Mode `0101` emissions readiness, Mode `02` freeze-frame snapshots, and multi-ECU scan progress. |
| `DiagnosticTroubleCode.kt` | `DiagnosticTroubleCode`, `DtcType` | Decoded SAE J2012 / UDS trouble code (`STORED`, `PENDING`, `PERMANENT`) with description and subsystem tag. |
| `DispatcherProvider.kt` | `DispatcherProvider`, `DefaultDispatcherProvider` | Coroutine dispatcher abstraction (`main`, `io`, `default`) injected across modules for deterministic testing. |
| `EcuNode.kt` | `EcuNode` | Discovered CAN ECU node with physical request/response arbitration IDs, UDS VIN/part/SW metadata, and DTC list. |
| `LogEntry.kt` | `LogEntry` | Single timestamped OBD PID telemetry sample within a recorded `LogSession`. |
| `LogSession.kt` | `LogSession` | Recorded telemetry drive session metadata (`carId`, start/end timestamps, pause state, `durationMs`). |
| `MaintenanceLog.kt` | `MaintenanceLog` | Historical vehicle maintenance/service record with mileage, cost, notes, and optional linked DTC. |
| `ObdConstants.kt` | `ObdConstants` | SAE J1979 scaling constants, PID hex constants, formula keys, and default fast/slow/Bento/Track PID sets. |
| `ObdSensor.kt` | `ObdSensor` | Configurable OBD-II sensor metadata supporting catalog and custom user-defined PIDs. |
| `SensorRepository.kt` | `SensorRepository` | Domain repository interface for observing and saving standard and custom `ObdSensor` definitions. |
| `SensorScanStatus.kt` | `SensorScanStatus` | Lifecycle state (`IDLE`, `SCANNING`, `COMPLETED`, `FAILED`) of ECU PID capability discovery. |
| `ServiceSchedule.kt` | `ServiceSchedule`, `ScheduleProgress` | Recurring mileage/month service interval model and `calculateProgress()` wear calculator. |
| `StandardPid.kt` | `StandardPid` | Zero-allocation byte-array decoders and metadata for 20 standard SAE J1979 Service `01` PIDs (`0104`..`01A6`). |
| `TelemetryFrame.kt` | `TelemetryFrame`, `LinkMetrics` | Live multi-PID sensor map snapshot and adapter link health metrics (voltage, RTT latency, Hz, protocol). |
| `TrackTelemetryModels.kt` | `GeoFix`, `MotionReading`, `LocationTelemetrySource`, `MotionSensorSource`, `LapRecord`, `TrackSessionState`, `TrackSessionTracker`, `GearEstimator` | Platform GPS/IMU source interfaces, Haversine GPS start/finish lap-gate reducer, and `01A4`/ratio gear estimator. |

## Architecture & Runtime Contracts

- **Zero Android Imports:** Must remain pure Kotlin (`KonsistArchitectureTest` blocks `android.*` and `androidx.*`).
- **DI:** Contains no Hilt annotations; `DefaultDispatcherProvider` and domain interfaces (`SensorRepository`, `LocationTelemetrySource`, `MotionSensorSource`) are bound in `:core:data`.
- **Purity:** `TrackSessionTracker`, `GearEstimator`, `ServiceSchedule`, and `StandardPid` decoders are deterministic, side-effect-free functions over immutable models.

## Tests (`src/test/java/com/pavloglez/xcan/core/model/`)

- `StandardPidTest.kt` — Byte decoding accuracy for `0104` (Load), `0105` (ECT), `010C` (RPM), and `010D` (Speed).
- `TrackAndPidTest.kt` — `0142` voltage, `0106` fuel trim, 32-bit `01A6` odometer, `GearEstimator` fallback math, and `TrackSessionTracker` manual + GPS gate lap splits.
