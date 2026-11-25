# Diagnostics Feature Module (`:feature:diagnostics`)

The `:feature:diagnostics` module implements the Stitch **Diagnostic Trouble Codes (DTC)** registry and **DTC Scanning Progress** console.

## Architecture Role
- **`DiagnosticsViewModel`**: Orchestrates multi-tier OBD-II interrogation across Service `03` (Stored), Service `07` (Pending), Service `0A` (Permanent), Service `01 PID 01` (`ImReadinessStatus`), and Service `02` (`FreezeFrameSnapshot`), streaming live raw TX/RX frames from `BleDataSource` with hold/abort controls.
- **`DtcScanningContent`**: 20-segment bus interrogation meter, protocol/address/timing/voltage matrix, 5-ECU module status list, live hex console, and `[HOLD BUS]` / `[ABORT SCAN]` keys.
- **`DiagnosticsScreen`**: Overview chassis panel (MIL lamp + stored/pending/permanent counts), `[01] READ` / `[!] CLEAR ALL` (with inline Chalk confirmation) / `[02] FRAME` keys, fault cards with Mode 02 freeze-frame ribbons, 7-monitor `OBD-II READINESS` LED grid, and CAN Bus Scanner launch key.
