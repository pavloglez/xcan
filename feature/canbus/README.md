# CAN Bus Scanner Feature Module (`:feature:canbus`)

Implements the Stitch **CAN Bus Scan** hardware interface (`Telemetry Spec-01`) for physical ECU topology discovery, bus-load monitoring, live arbitration-ID sniffing, safety-gated UDS/raw frame transmission, and capture export.

## Architecture
- **`CanBusViewModel`**: Single immutable `StateFlow<CanBusUiState>` + `Flow<CanBusEffect>`, 10 Hz `CanIdAggregator` sampling, live `supplyVoltage` from `BleDataSource.linkMetrics`, and `MonitorStats.busLoadPercent`.
- **4 Hardware Modes (`[01] SCAN · [02] SNIFF · [03] TX/UDS · [04] LOGS`)**:
  1. **`SCAN` (`CanScanAndMonitorContent`)**: 20-segment `BUS LOAD UTILIZATION` meter, `[01] FULL SCAN · [02] SNIFFER · [03] FILTER` triggers, physical ECU node matrix (`VIN`, `Part#`, `DTCs`), live `ARB_ID / DLC / DATA / CYCLE` hex console, and Pin-16 supply / error diagnostics.
  2. **`SNIFF`**: Dedicated full-height frame sniffer with `RAW ATMA`, `SHARDED`, and `UDS POLL` modes plus Filtered Diagnostic Gateway fallback CTA.
  3. **`TX/UDS` (`CanTxConsoleContent`)**: 4-gate safety interlock (`ARM` dialog + `0 km/h` standstill check + 50 fps cap + blocked services), UDS presets, hex frame composer, and TX audit trail.
  4. **`LOGS` (`CanCapturesContent`)**: Encrypted CAN captures with `candump (.log)` and `CSV` export.
