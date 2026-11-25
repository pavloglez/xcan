# CAN Protocol Core Module (`:core:can`)

Pure Kotlin CAN-bus protocol library with **zero Android framework imports** (enforced by `KonsistArchitectureTest`).

## Responsibilities
- **`CanFrameParser`**: Parses ELM327/STN `ATH1` frames in both wire-packed (`ATS0 ATL0 ATD0`) and spaced formats for 11-bit and 29-bit CAN IDs, and classifies adapter error tokens (`BUFFER FULL`, `STOPPED`, `CAN ERROR`).
- **`CanShardPlanner`**: Splits the 11-bit (`0x000..0x7FF`) and 29-bit ID spaces into non-overlapping hardware acceptance masks (`ATCF`/`ATCM` or `STFAP`) for zero-overflow time-sliced bus sweeping on low-bandwidth ELM327 BLE clones.
- **`IsoTpReassembler`**: ISO 15765-2 multi-frame reassembly (Single, First, Consecutive frames with sequence wrap and `N_Cr` timeout).
- **`UdsCodec`**: ISO 14229-1 UDS request encoder and response decoder (positive responses, `0x7F` NRC table including `0x78 ResponsePending`, DID ASCII/hex decoders, and `0x19 02` DTC decoding).
- **`TxSafetyPolicy`**: Deterministic 4-gate safety policy blocking dangerous services (`0x28`, `0x34..0x37` even inside raw ISO-TP frames), enforcing arming, `0 km/h` standstill check, and `50 fps` rate limit.
- **`CanIdAggregator`**: Maintains per-ID frequency, counts, and changed-byte bitmasks for 10 Hz UI sampling.
- **`CandumpFormatter` & `CsvFormatter`**: Streaming exporters compatible with Linux `can-utils` (`candump -L`), SavvyCAN, and `cantools`.

## Dependencies
- `:core:model`
