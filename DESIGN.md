---
name: Telemetry Spec-01
stitchProject: projects/14137609550034891572
colors:
  surface-container-lowest: '#0D0E0F'
  surface: '#121314'
  surface-container-low: '#1B1C1D'
  surface-container: '#1F2021'
  surface-container-high: '#292A2B'
  surface-container-highest: '#343536'
  primary: '#FF4400'
  primary-container: '#FF5626'
  primary-peach: '#FFB5A1'
  chalk: '#E8E8E6'
  secondary: '#C6C7C5'
  tertiary: '#FFB800'
  error: '#E02B20'
  racing-green: '#00E676'
  outline: '#2C2F33'
  ghost-segment: '#22252A'
typography:
  fontFamily: Space Mono
  fontFeatureSettings: tnum
  headline-xl: 36sp / 40sp / Bold / -0.04em
  headline-xl-mobile: 28sp / 32sp / Bold / -0.03em
  headline-lg: 22sp / 26sp / Bold / -0.02em
  headline-md: 16sp / 20sp / Bold / -0.01em
  body-lg: 14sp / 20sp / Regular
  body-md: 12sp / 17sp / Regular
  body-sm: 11sp / 14sp / Regular
  label-lg: 12sp / 14sp / Bold / +0.06em
  label-md: 10sp / 12sp / Bold / +0.08em
  label-sm: 9sp / 11sp / Bold / +0.10em
rounded:
  micro: 2dp
  sm: 4dp
  md: 6dp
  lg: 8dp
---

# XCan Design System — Telemetry Spec-01 (`Retro Futuristic OBD2 Scanner`)

High-density, tactile, retro-futuristic automotive telemetry instrument inspired by Dieter Rams industrial apparatuses, vintage Japanese service manuals, and Teenage Engineering (`OP-1` / `EP-133 K.O. II`) hardware.

## Core Principles

1. **Precision Hardware Metaphor:** Surfaces behave like machined anodized graphite chassis plates (`#1B1C1D`), silkscreened Chalk bezels (`#E8E8E6`), dual-injection tactile pushbuttons (`TactileKey`), and segmented LCD/LED sub-assemblies (`SegmentedMeter`, `GhostReadout`).
2. **Zero-Glass Discipline:** No blurred translucent glassmorphism or ambient glow shadows. Depth is conveyed mechanically via `1dp` `#2C2F33` hairline borders, inner top cutouts, and `3dp` solid non-blurred keycap bottom lips.
3. **Tabular Monospace Readability:** Every readout uses bundled offline **Space Mono** with `tnum` tabular figures so high-frequency CAN/OBD polling never jitters horizontally.
4. **Honest Telemetry:** Disconnected or ECU-unsupported PIDs render `--.-` over `14%`-alpha ghost segments (`8888`) rather than fabricated placeholder values.

## Core `:core:ui` Hardware Kit

- `ChassisPanel`: Machined dark or Chalk-inverted module container with optional `+` corner registration crosshairs and 45° `ChamferShape`.
- `ModuleHeader`: Indexed hardware header (`[01] ENGINE RPM` + right-aligned specification tag).
- `GhostReadout`: Tabular readout layered above `8888` ghost LCD backplates (TalkBack-friendly).
- `SegmentedMeter` & `VerticalSegmentedLadder`: Discrete LED strips with Chalk → Amber (`#FFB800`) → Vermilion (`#FF4400`) threshold zones and `ProgressBarRangeInfo` semantics.
- `TactileKey` & `TactileHoldKey`: Mechanical pushbuttons with `3dp` bottom rim, velocity-continuous `XCanSprings.keyPress` depression, `48dp` minimum hit bounds, same-frame `XCanHaptics`, and `1.2s` press-and-hold destructive safeguard.
- `OscilloscopeTrace` & `WireframeSpeedDial`: Custom `Canvas` dot-matrix waveform scope (with 1:1 direct-manipulation scrub, momentum projection, and edge rubber-banding) and spring-interpolated circular speed dial.
- `HwToastBanner` & `ChassisVehicleSheet`: Zero-Glass status/5s-undo banner and unified vehicle garage sheet.
- `HwTopBar` & `HwBottomNav`: Persistent two-tier telemetry status header (`48dp` cockpit hit targets) and 4-slot boxed navigation bar (`[01] DASH · [02] LOGS · [03] DTC · [04] CONF`) with spring-sliding indicator.
