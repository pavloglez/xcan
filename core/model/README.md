# Model Core Module (`:core:model`)

Pure Kotlin domain models, formulas, and contracts for XCan with zero Android framework dependencies (enforced by `KonsistArchitectureTest`).

## Key Models & Domain Engines
- **Telemetry & Link**: `TelemetryFrame`, `LinkMetrics` (supply voltage, RTT latency, polling Hz, active protocol), `ObdSensor`, `StandardPid` (`0104`, `0105`, `0106`, `0107`, `010B`, `010C`, `010D`, `010E`, `010F`, `0110`, `0111`, `011F`, `012F`, `0133`, `0142`, `0144`, `0146`, `015C`, `01A4`, `01A6`).
- **Diagnostics**: `DiagnosticTroubleCode` (with subsystem classification), `ImReadinessStatus` (Mode `0101`), `FreezeFrameSnapshot` (Mode `02`), and `DtcScanProgress` / `EcuScanUnit`.
- **Track & Gear**: `GeoFix`, `MotionReading`, `TrackSessionTracker` (lap splits, best-lap delta, GPS Start/Finish gate crossing), `GearEstimator` (`PID 01A4` + speed/RPM fallback), `LocationTelemetrySource`, `MotionSensorSource`.
- **CAN Bus**: `CanFrame`, `EcuNode`, `MonitorStats` (including `busLoadPercent` & `peakBusLoadPercent`), `CanIdSummary`, `TxRequest` / `TxResult`.
