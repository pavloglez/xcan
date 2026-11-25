# Telemetry Logging Feature Module (`:feature:logging`)

The `:feature:logging` module implements the Stitch **Telemetry Session Logs** waveform analyzer and restyled session archive.

## Architecture Role
- **`LogSessionsViewModel` & `LogSessionsScreen`**: Indexed hardware chassis archive of recorded sessions with duration tags and inline Chalk purge confirmation.
- **`LogSessionDetailViewModel` & `LogSessionDetailScreen`**:
  - Computes per-PID `MIN | AVG | MAX`, session duration, and effective sampling Hz.
  - Exports timestamped session data via `LoggingRepository.exportSessionCsv` (`[CSV DUMP]`).
  - Interactive scrubhead slider synchronized across custom `OscilloscopeTrace` cards and an OP-1 style hardware playback console (`0.5X`, `PLAY/PAUSE`, `2.0X`, `LOOP`, channel filter).
