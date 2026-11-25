# Dashboard Feature Module (`:feature:dashboard`)

The `:feature:dashboard` module implements the Stitch **Live Telemetry Dashboard** and **Live Telemetry Track Mode** cockpits.

## Architecture Role
- **`DashboardViewModel`**: Combines live OBD-II `TelemetryFrame`s, `LinkMetrics` (voltage, RTT latency, Hz, protocol), optional GPS `GeoFix` (`LocationTelemetrySource`), accelerometer G-force (`MotionSensorSource`), `GearEstimator` (`PID 01A4` + speed/RPM fallback), session min/max/peak tracking, rolling 60-sample trace buffer, freeze-frame snapshot toggle, and `TrackSessionTracker` (manual `[MARK LAP]` + automatic GPS Start/Finish gate auto-splits & best-lap deltas).
- **`StandardTelemetryContent`**: Vehicle metadata bar, BLE link module, 6-instrument Stitch Bento (`RPM` 16-segment meter, `SPEED` wireframe dial + gear, `LOAD` vertical ladder, `ECT` thermal bar, `IAT` + ambient delta & `MAP`, `MAF` live `OscilloscopeTrace` + `AFR`), extra custom PIDs, and `[REC LOG]` / `[FREEZE FRAME]` hardware action strip.
- **`TrackModeContent`**: Lap clock & delta banner, 12-segment shift-light array, Chalk gear plate + ground speed, 2×2 engine vitals (`ECT`, `OIL 015C`, `IAT`, `VOLT`) + `TPS`/IMU G-force bar, and `[MARK LAP]` / `[PIT IN]` triggers.
