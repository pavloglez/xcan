# Maintenance Feature Module (`:feature:maintenance`)

The `:feature:maintenance` module manages vehicle service intervals, maintenance logs, and live ECU odometer synchronization in `Telemetry Spec-01` styling.

## Architecture Role
- **`MaintenanceViewModel`**: Combines SQLCipher-encrypted `MaintenanceRepository` logs and `ServiceSchedule`s with active vehicle odometer state, querying **SAE J1979 PID `01A6` (Odometer)** via `BleDataSource.querySinglePid("01A6")` and falling back to a Chalk manual odometer prompt when unsupported by the ECU.
- **`MaintenanceScreen`**: `GhostReadout` odometer counter with `[SYNC 01A6]` key, `SegmentedMeter` service interval progress cards, and indexed maintenance logbook entries.
