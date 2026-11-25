# Configuration Feature Module (`:feature:config`)

The `:feature:config` module provides the `Telemetry Spec-01` system configuration deck.

## Architecture Role
- **`ConfigViewModel` & `ConfigScreen`**:
  - Measurement scale toggle (`ISO METRIC` vs `US IMPERIAL`) persisted in `UserPreferencesRepository`.
  - ISO 15765-4 protocol override selector (`AUTO`, `11B/500K`, `29B/500K`, `11B/250K`) persisted and applied live via `BleDataSource.applyPreferredProtocol`.
  - Live BLE transceiver fingerprint plate (`ELM327 / STN` chipset, firmware, battery supply voltage, RTT latency).
  - Launch keys for **Service & Odometer Registry (`MaintenanceRoute`)** and **CAN Bus Topology & UDS Console (`CanBusRoute`)**.
