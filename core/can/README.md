# `:core:can` — Pure CAN, ISO-TP & UDS Protocol Engine

Pure Kotlin CAN-bus protocol library providing frame parsing, hardware filter sharding, ISO 15765-2 multi-frame reassembly, ISO 14229-1 UDS encoding/decoding, bus-load estimation, TX safety gating, and `candump`/CSV formatting. Enforced free of `android.*` and `androidx.*` imports by `KonsistArchitectureTest`.

- **Namespace:** `com.pavloglez.xcan.core.can`
- **Plugin:** `com.android.library`
- **Depends On:** `:core:model`
- **Consumed By:** `:app`, `:core:bluetooth`, `:core:data`, `:feature:canbus`

## Package & File Index

### `com.pavloglez.xcan.core.can` (`src/main/java/com/pavloglez/xcan/core/can/`)

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `CanBusLoadCalculator.kt` | `CanBusLoadCalculator` | Estimates ISO 11898-1 bus utilization % from frame rate, baud rate, 11/29-bit framing overhead, and `1.15x` bit-stuffing. |
| `CandumpFormatter.kt` | `CandumpFormatter`, `CsvFormatter` | Formats `CanFrame` streams into Linux `can-utils` (`candump -L` / SavvyCAN) lines and standard CSV rows. |
| `CanFrameParser.kt` | `CanLineParseResult`, `CanFrameParser` | Parses wire-packed (`ATS0 ATL0 ATD0`) and spaced 11/29-bit `ATH1` frames and classifies `BUFFER FULL`, `STOPPED`, and `CAN ERROR` tokens. |
| `CanIdAggregator.kt` | `CanIdAggregator` | `@Synchronized` per-arbitration-ID table tracking rolling frame counts, changed-byte bitmasks, and EMA-smoothed Hz for UI sampling. |
| `CanShardPlanner.kt` | `CanShard`, `CanShardPlanner` | Splits 11-bit (`0x000..0x7FF`) and 29-bit ID spaces into 8 disjoint hardware filter/mask slices (`ATCF`/`ATCM` or `STFAP`) to avoid UART overflow. |
| `IsoTpReassembler.kt` | `IsoTpMessage`, `IsoTpReassembler` | Stateful ISO 15765-2 Single/First/Consecutive frame reassembler (up to 4095 bytes) with sequence wrap (`0xF -> 0x0`) and `N_Cr` timeout eviction. |
| `TxSafetyPolicy.kt` | `TxSafetyPolicy` | Deterministic 4-gate TX policy enforcing arming, `0 km/h` standstill, `50 fps` cap, and blocked UDS SIDs (`0x28`, `0x34..0x37`, including raw ISO-TP inspection). |
| `UdsCodec.kt` | `UdsCodec` | Stateless ISO 14229-1 UDS request encoder and response decoder (`0x7F` NRCs, `0x78` pending, ASCII/hex DIDs, and `0x19 02` DTC status masks). |

## Architecture & Runtime Contracts

- **Zero Android Imports:** Pure protocol math and state machines; no `android.*`, `androidx.*`, or Hilt dependencies.
- **Thread Safety:** `CanIdAggregator` synchronizes internal map mutations via `@Synchronized`. `IsoTpReassembler` is unsynchronized and must be confined to a single coroutine/owner.
- **Fail-Closed Safety:** `TxSafetyPolicy.evaluate()` denies transmission whenever `vehicleSpeedKph` is `null` (`SPEED_UNKNOWN`) or `> 0f` (`VEHICLE_MOVING`), and inspects raw Classic CAN payloads on diagnostic IDs (`0x700..0x7FF`, `0x18DA/18DBxxxx`) for smuggled blocked SIDs.

## Tests (`src/test/java/com/pavloglez/xcan/core/can/`)

- `CanBusLoadCalculatorTest.kt` — `0%` idle and `500 kbps` standard-frame load math.
- `CanFrameParserTest.kt` — Wire-packed/spaced 11-bit & 29-bit frames, `ATD1` explicit DLC, and adapter error classification.
- `CanShardPlannerTest.kt` — Exhaustive 2,048-ID disjoint partition proof across 8 shards plus `ATCF`/`ATCM`/`STFAP` formatting.
- `IsoTpReassemblerTest.kt` — Single Frame, multi-frame VIN (`FF + CF`), `0xF -> 0x0` sequence wrap, and `N_Cr` timeout eviction.
- `UdsAndSafetyTest.kt` — UDS DID/NRC/DTC decoding, all 4 `TxSafetyPolicy` gates + raw ISO-TP smuggling block, formatters, and `CanIdAggregator`.
