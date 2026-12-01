# `:core:bluetooth` — BLE GATT Transport, OBD-II Polling & CAN Hardware Engines

Hardware communication layer managing Kable BLE GATT peripherals, serialized ELM327/STN command framing, SAE J1979 PID discovery & priority polling, Mode `01`/`02`/`03`/`04`/`07`/`0A` diagnostics, and live CAN bus discovery, capture, and safety-gated UDS/frame transmission.

- **Namespace:** `com.pavloglez.xcan.core.bluetooth`
- **Plugins:** `com.android.library`, `hilt`, `ksp`
- **Depends On:** `:core:model`, `:core:can` (+ `com.juul.kable:core`)
- **Consumed By:** `:app`, `:core:data`, `:feature:dashboard`, `:feature:canbus`, `:feature:diagnostics`, `:feature:maintenance`, `:feature:config`

## Package & File Index

### `com.pavloglez.xcan.core.bluetooth` — Public Contracts & Parsers

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `BleDataSource.kt` | `ConnectionStatus`, `ScannedDevice`, `BleDataSource` | Primary OBD-II & BLE session interface (scanning, connect/disconnect, live `telemetry` & `linkMetrics`, PID discovery, Mode `01`/`02`/`03`/`04`/`07`/`0A`). |
| `BluetoothConstants.kt` | `BluetoothConstants` | Centralized ELM327/STN AT command strings, BLE scan name filters, protocol timeouts, and response tokens. |
| `CanBusDataSource.kt` | `CanBusDataSource` | High-level CAN facade for ECU topology discovery, bus monitoring (`frames`, `didReadings`, `monitorStats`), TX arming, and `transmit()`. |
| `DtcParser.kt` | `DtcParser` | Decodes Mode `03`/`07`/`0A` hex responses into `DiagnosticTroubleCode`s using an embedded SAE J2012 dictionary and subsystem classifier. |
| `ElmTransport.kt` | `TransportState`, `ElmResponse`, `ElmTransport` | Low-level serialized adapter I/O contract for `>` prompt-delimited commands (`execute`) and continuous `ATMA`/`STMA` streams (`stream`). |
| `FreezeFrameParser.kt` | `FreezeFrameParser` | Decodes Mode `02` (`42 <PID> <FRAME> <DATA>`) freeze-frame trigger DTC (`0202`) and captured PID values. |
| `ObdCommandScheduler.kt` | `ObdCommandScheduler` | Interleaves fast real-time PIDs (every cycle) with slow thermal/trim PIDs (every 10th iteration). |
| `ObdParser.kt` | `ObdParser` | Decodes Service `01` (`41 <PID> <DATA>`) responses via `StandardPid` byte decoders or fallback `SensorRepository` formulas. |
| `PidBitmapParser.kt` | `PidBitmapParser` | Decodes 32-bit SAE J1979 capability bitmasks (`0100`..`01A0`) and bit-0 range continuation flags. |
| `ReadinessParser.kt` | `ReadinessParser` | Decodes Mode `0101` (`41 01 AA BB CC DD`) MIL lamp, DTC count, spark/compression ignition type, and readiness monitors. |

### `com.pavloglez.xcan.core.bluetooth.di` — Dependency Injection

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `BluetoothModule.kt` | `BluetoothModule` | Hilt `SingletonComponent` bindings for `BleLinkFactory`, `ElmTransport`, `BleDataSource`, and `CanBusDataSource`. |

### `com.pavloglez.xcan.core.bluetooth.internal` — Transport & CAN Implementations

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `BleDataSourceImpl.kt` | `BleDataSourceImpl` | Kable BLE scanner, transport lifecycle observer, `150ms` PID polling loop with RTT/Hz/voltage probing, and diagnostic request executor. |
| `BleLink.kt` | `BleLink`, `BleLinkFactory`, `KableBleLinkFactory` | Thin wrapper around Kable `Peripheral` isolating Android BLE GATT notifications and writes from `KableElmTransport`. |
| `BusProfileSwitcher.kt` | `BusProfileSwitcher` | Applies `ATSPx` or STN secondary-CAN `STPx` bus profiles (verifying `AdapterCapabilities`) and restores OBD defaults on teardown. |
| `CanBusDataSourceImpl.kt` | `CanBusDataSourceImpl` | Coordinates mutual exclusion (`setPollingPaused`) between background OBD polling and active CAN discovery, monitoring, and TX. |
| `CanMonitorSession.kt` | `CanMonitorSession` | Runs `RAW_SNIFF` (with `1.5s` silent-bus filtered gateway probe), 8-slice `SHARDED_SWEEP`, and `GATEWAY_UDS_POLL` (`0x22`) sessions. |
| `CanTransmitter.kt` | `CanTransmitter` | Evaluates `TxSafetyPolicy` with `1s`-cached live `010D` speed verification and rate tracking before sending raw frames or UDS requests; emits `TxAuditRecord`s. |
| `EcuDiscoveryEngine.kt` | `EcuDiscoveryEngine` | Cold `Flow` running 11/29-bit broadcast (`7DF`/`18DB33F1`), optional physical `0x3E00` sweep, and UDS DID/DTC fingerprinting (`F190`, `F187`, `F195`, `1902FF`). |
| `ElmLineAssembler.kt` | `ElmToken`, `ElmLineAssembler` | Character-stream framer reassembling fragmented BLE MTU chunks into clean lines and `>` prompts while stripping NUL bytes. |
| `GattProfileResolver.kt` | `GattProfile`, `DiscoveredGattService`, `GattProfileResolver` | Auto-resolves UART GATT profiles in priority order: `18F0` (OBDLink/vLinker), `FFF0` (ELM327), `FFE0` (HM-10), and Nordic NUS. |
| `KableElmTransport.kt` | `KableElmTransport` | Single-owner BLE transport serializing `connect`, `disconnect`, `execute`, and `stream` behind `commandMutex` and one `rxJob` -> `tokenChannel` pipeline. |
| `UdsClient.kt` | `UdsClient` | Executes ISO-TP + UDS transactions (`ATSH`, `ATCRA`, `ATFCSH`/`ATFCSD`/`ATFCSM1`) using `IsoTpReassembler` and `0x78 ResponsePending` handling. |

## Architecture & Runtime Contracts

- **Single Hardware I/O Owner:** Only `KableElmTransport` touches `BleLink`; all AT/OBD/CAN traffic must serialize through `ElmTransport.execute()` or `ElmTransport.stream()`.
- **Cooperative Polling Pause:** Diagnostics and `CanBusDataSourceImpl` toggle `BleDataSource.setPollingPaused(true/false)` before reconfiguring adapter headers/filters, and use `withContext(NonCancellable)` during teardown to exit monitor mode (`\r`) and restore OBD defaults.
- **Dispatchers:** All async loops inject `DispatcherProvider` (`:core:model`); BLE permissions (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`) are declared in `:app`.

## Tests (`src/test/java/com/pavloglez/xcan/core/bluetooth/`)

- `CanEnginesTest.kt` — `EcuDiscoveryEngine`, `BusProfileSwitcher` STN gating, `CanMonitorSession` gateway detection & sharded sweep, and `CanTransmitter` safety/audit gates.
- `DtcParserTest.kt` — Stored/pending SAE J2012 hex fault decoding.
- `ElmLineAssemblerTest.kt` — Fragmented MTU chunk reassembly, NUL stripping, and `>` prompt framing.
- `GattProfileResolverTest.kt` — Priority matching across `18F0`, `FFE0`, and `FFF0` fallback.
- `KableElmTransportTest.kt` — `ATZ`/`ATI`/`STI` init handshake, concurrent `Mutex` command serialization, and `stream()` teardown.
- `ObdParserTest.kt` — Service `01` RPM, speed, coolant, load decoding, and malformed frame handling.
- `PidBitmapParserTest.kt` — 32-bit PID support bitmask decoding and `hasNextRange` bit checks.
- `ReadinessAndFreezeFrameParserTest.kt` — Mode `0101` readiness monitors and Mode `02` freeze-frame decoding.
