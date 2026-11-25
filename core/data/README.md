# Data Core Module (`:core:data`)

Single source of truth coordinating SQLCipher-encrypted Room storage (`:core:database`), BLE/CAN hardware streams (`:core:bluetooth`), DataStore preferences, and platform GPS/IMU sensors.

## Key Components
- **`LoggingRepository` & `LoggingService`**: Foreground batch telemetry recording + `exportSessionCsv` CSV dump writer.
- **`CanBusRepositoryImpl`**: SQLCipher CAN frame capture, ECU node cache, TX audit trail, and `candump` / CSV streaming export.
- **`UserPreferencesRepository`**: Metric/Imperial units, per-vehicle PID selection/discovery cache, and preferred ISO 15765-4 protocol override.
- **`SensorRepositoryImpl`**: Standard SAE J1979 sensor catalog + user-defined custom sensors.
- **`AndroidLocationSource` & `AndroidMotionSource`**: Optional framework `LocationManager` GPS fixes and `SensorManager` linear G-force telemetry streams.
