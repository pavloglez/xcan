# Bluetooth Core Module (`:core:bluetooth`)

The `:core:bluetooth` module manages low-level BLE hardware interactions, serialized ELM327 / STN transport I/O, OBD-II SAE J1979 polling, and full CAN-bus scanning, monitoring, and safety-gated UDS/CAN transmission.

## Architecture Role

### Serialized Hardware Transport (`ElmTransport` / `KableElmTransport`)
- **Single I/O Owner**: Exactly one `observe(rx)` collector feeds `ElmLineAssembler` (BLE MTU chunk reassembly + `>` prompt framing) and a `Mutex`-serialized command queue.
- **Auto GATT Profile Resolution (`GattProfileResolver`)**: Auto-detects `OBDLink/vLinker (18F0)`, `ELM327 Standard (FFF0)`, `HM-10 (FFE0)`, and `Nordic UART (NUS)` after connect.
- **Chipset Capability Probing**: Queries `ATI`, `STI`, and `STDI` during init to distinguish generic `ELM327` adapters from `STN` chips (`STMA`, `STPX`, secondary CAN `MS-CAN`/`SW-CAN` pin switching).

### OBD-II Telemetry & DTCs (`BleDataSourceImpl`)
- Uses `ObdCommandScheduler` for fast/slow PID interleaving and cleanly pauses OBD polling whenever CAN discovery, monitoring, or active TX runs.

### CAN Bus Engines (`CanBusDataSource`)
- **`BusProfileSwitcher`**: Applies ELM `ATSP` or STN `STP` secondary bus commands (`HS-CAN`, `MS-CAN 125k`, `SW-CAN 33.3k`) and restores OBD defaults in `NonCancellable` cleanup.
- **`EcuDiscoveryEngine`**: Runs 11-bit/29-bit functional broadcast (`7DF`/`18DB33F1`), optional deep physical `TesterPresent` (`0x3E 00`) sweep, and UDS fingerprinting (`F190` VIN, `F187` Part#, `F195` SW, `19 02 FF` DTCs).
- **`CanMonitorSession`**: Supports wire-packed `ATMA`/`STMA` (`ATS0 ATL0 ATD0`), 8-slice hardware-filtered **Sharded Sweep** for zero-overflow capture on cheap clones, **Filtered Diagnostic Gateway** auto-detection, and **Gateway UDS DID Polling** (`0x22`).
- **`UdsClient` & `CanTransmitter`**: Executes ISO-TP UDS and raw CAN frames behind `TxSafetyPolicy` (arming, `0 km/h` speed check, `50 fps` cap, blocked `0x28`/`0x34..0x37`), emitting immutable `TxAuditRecord` events for every attempt.

## Dependencies
- `:core:model`
- `:core:can`
