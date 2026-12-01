# UI Core Module (`:core:ui`)

The `:core:ui` module encapsulates the **Telemetry Spec-01 (`Retro Futuristic OBD2 Scanner`)** design system, tokens, bundled `Space Mono` typography, Apple Fluid Interfaces spring physics, same-frame haptics, and industrial hardware Compose kit for XCan.

## Architecture Role

### Design System & Theme (`theme/`)
- **Palette (`Color.kt`)**: Zero-Glass anodized graphite chassis hierarchy (`ChassisLowest #0D0E0F` → `ChassisHighest #343536`), silkscreened `Chalk #E8E8E6`, kinetic safety `Vermilion #FF4400`, warning `Amber #FFB800`, and `RacingGreen #00E676`.
- **Typography (`Type.kt`)**: Offline bundled Google Fonts `Space Mono` Regular & Bold (`tnum` tabular figures across all scales with `>= 10sp` cockpit legibility).
- **Motion & Physics (`Motion.kt`, `Animations.kt`, `BounceClick.kt`, `XCanHaptics.kt`)**: Velocity-preserving `XCanSprings` (`appleSpring` damping + response), exponential momentum projection & edge rubber-banding (`XCanPhysics`), same-frame API 33 `XCanHaptics`, GPU-only `graphicsLayer` transforms, and live `ContentObserver`-backed `rememberReducedMotion()` support.

### Shared Hardware Kit (`components/`)
- **`ChassisPanel` & `ChamferShape`**: Graphite or Chalk-inverted plates with `1dp` hairline borders, inner cutouts, and `+` corner registration crosshairs.
- **`ModuleHeader` & `StatusPill`**: Clean indexed section headers (`[01] ENGINE RPM`) and rectangular industrial status badges.
- **`GhostReadout`**: Tabular readouts layered above `8888` ghost LCD backplates (`--.-` when disconnected/unsupported).
- **`SegmentedMeter` & `VerticalSegmentedLadder`**: Discrete LED strips with Chalk → Amber → Vermilion safety zones and accessibility `ProgressBarRangeInfo` semantics.
- **`TactileKey` & `TactileHoldKey`**: Teenage Engineering mechanical pushbuttons with `3dp` solid bottom lip, `48dp` minimum hit bounds, spring depression, same-frame haptic tick, and `1.2s` hold-to-confirm hazard fill.
- **`OscilloscopeTrace` & `WireframeSpeedDial`**: Custom `Canvas` dot-matrix waveform scope (supporting 1:1 direct pointer drag, grab-offset tracking, momentum fling settle, and edge rubber-banding) and spring-interpolated circular speed dial.
- **`HwToastBanner` & `ChassisVehicleSheet`**: Zero-Glass hardware notification / 5-second undo banner and unified vehicle garage bottom sheet.
- **`HwTopBar` & `HwBottomNav`**: Persistent two-tier telemetry status header and 4-slot boxed navigation bar (`[01] DASH · [02] LOGS · [03] DTC · [04] CONF`) with spring-sliding active indicator.
