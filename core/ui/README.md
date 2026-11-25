# UI Core Module (`:core:ui`)

The `:core:ui` module encapsulates the **Telemetry Spec-01 (`Retro Futuristic OBD2 Scanner`)** design system, tokens, bundled `Space Mono` typography, motion curves, and industrial hardware Compose kit for XCan.

## Architecture Role

### Design System & Theme (`theme/`)
- **Palette (`Color.kt`)**: Zero-glass anodized graphite chassis hierarchy (`ChassisLowest #0D0E0F` → `ChassisHighest #343536`), silkscreened `Chalk #E8E8E6`, kinetic safety `Vermilion #FF4400`, warning `Amber #FFB800`, and `RacingGreen #00E676`.
- **Typography (`Type.kt`)**: Offline bundled Google Fonts `Space Mono` Regular & Bold (`tnum` tabular figures across all scales so high-rate telemetry digits never jitter).
- **Motion (`Motion.kt`, `Animations.kt`, `BounceClick.kt`)**: Emil Kowalski `EaseOut` / `EaseInOut` / `EaseDrawer` curves, `< 300ms` transitions, GPU-only `graphicsLayer` transforms, and `rememberReducedMotion()` support.

### Shared Hardware Kit (`components/`)
- **`ChassisPanel` & `ChamferShape`**: Graphite or Chalk-inverted plates with `1dp` hairline borders, inner cutouts, and `+` corner registration crosshairs.
- **`ModuleHeader` & `StatusPill`**: Indexed section headers (`[01] 回転数 // ENGINE RPM`) and rectangular industrial status badges.
- **`GhostReadout`**: Tabular readouts layered above `8888` ghost LCD backplates (`--.-` when disconnected/unsupported).
- **`SegmentedMeter` & `VerticalSegmentedLadder`**: Discrete LED strips with Chalk → Amber → Vermilion safety zones.
- **`TactileKey`**: Teenage Engineering mechanical pushbutton with `3dp` solid bottom lip, `110ms` `2dp` press depression, and haptic tick.
- **`OscilloscopeTrace` & `WireframeSpeedDial`**: Custom `Canvas` dot-matrix waveform scope (with interactive scrub cursor) and calibrated circular speed dial.
- **`HwTopBar` & `HwBottomNav`**: Persistent two-tier telemetry status header and 4-slot boxed navigation bar (`[01] DASH · [02] LOGS · [03] DTC · [04] CONF`).
