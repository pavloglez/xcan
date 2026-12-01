# `:core:ui` — `Telemetry Spec-01` Design System & Hardware Compose Kit

Zero-Glass industrial UI foundation providing color/dimension tokens, bundled offline `Space Mono` tabular typography, harmonic spring & gesture physics, same-frame haptics, and tactile Compose hardware primitives.

- **Namespace:** `com.pavloglez.xcan.core.ui`
- **Plugins:** `com.android.library`, `kotlin.compose`
- **Depends On:** None (leaf UI module — decoupled from `:core:model`)
- **Consumed By:** `:app`, all `:feature:*` modules

## Package & File Index

### `com.pavloglez.xcan.core.ui.theme` — Design Tokens, Typography & Motion Physics

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `Color.kt` | `ChassisLowest`..`ChassisHighest`, `Chalk`, `Vermilion`, `Amber`, `RacingGreen`, `LedRed`, `GridGray`, `GhostSegment` | Zero-Glass anodized graphite surface hierarchy, Chalk silkscreen neutrals, and phosphor signal tokens. |
| `Motion.kt` | `XCanEasing`, `XCanDuration`, `appleSpring()`, `XCanSprings`, `XCanPhysics` | Cubic-bezier curves, damping/response harmonic springs (`keyPress`, `sheet`, `dialRotation`, `gaugeSweep`), momentum projection, and edge rubber-banding. |
| `Theme.kt` | `XCanTheme` | Material 3 dark `ColorScheme` and `Typography` wrapper enforcing `Telemetry Spec-01` tokens. |
| `Type.kt` | `SpaceMonoFamily`, `TelemetryType`, `Typography` | Offline bundled `Space Mono` Regular/Bold type scale (`DisplayHero` 44sp -> `LabelSm` 10sp) with `tnum` tabular figures. |
| `XCanTokens.kt` | `XCanTokens` | Corner radii (`2dp`..`8dp`), `1dp` hairline borders, `3dp` keycap lips, spacing grid, dial sweep angles, and ghost segment alpha. |

### `com.pavloglez.xcan.core.ui.components` — Hardware Primitives & Navigation Chrome

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `Animations.kt` | `rememberReducedMotion()`, `Modifier.staggerEnter()` | Live `ANIMATOR_DURATION_SCALE` accessibility observer and viewport-capped (`index < 8`) GPU-layer staggered entry modifier. |
| `BounceClick.kt` | `Modifier.bounceClick()`, `Modifier.pressBounce()` | Velocity-continuous `graphicsLayer` press depression (`0.97x`), haptic tick, and `48dp` minimum touch-target enforcement. |
| `ChassisVehicleSheet.kt` | `ChassisVehicleItem`, `ChassisVehicleSheet` | Modal bottom sheet for switching active vehicles or registering a new year/make/model chassis. |
| `HwNavigationChrome.kt` | `HwNavTab`, `HwTopBar`, `HwBottomNav` | Persistent two-tier telemetry status bar (REC beacon, protocol, voltage, car switcher) and 4-slot bottom nav with spring indicator. |
| `HwToastBanner.kt` | `HwToastBanner` | Zero-Glass hardware status and 5-second undo notification banner with polite live-region accessibility semantics. |
| `OscilloscopeTrace.kt` | `OscilloscopeTrace`, `WireframeSpeedDial` | Custom `Canvas` dot-matrix waveform scope (1:1 pointer scrub, rubber-banding, momentum fling) and spring-interpolated circular speed dial. |
| `TelemetryHardwareKit.kt` | `LocalActiveCarName`, `ChamferShape`, `TactileKeyVariant`, `ChassisPanel`, `ModuleHeader`, `GhostReadout`, `SegmentedMeter`, `VerticalSegmentedLadder`, `TactileKey`, `TactileHoldKey`, `StatusPill`, `LinkFooterStrip` | Core tactile instrument kit: chamfered/crosshaired panels, `8888` ghost LCDs, LED meters, 3D-lipped keys (`1.2s` hold-to-confirm), and status badges. |
| `XCanBackground.kt` | `XCanBackground` | Legacy background container wrapper (unreferenced). |
| `XCanComponents.kt` | `XCanCard`, `XCanButton`, `XCanDivider` | Legacy Material 3 surface/button/divider wrappers (unreferenced). |
| `XCanHaptics.kt` | `XCanHaptics`, `rememberXCanHaptics()` | Same-frame `View.performHapticFeedback` wrapper (`tick`, `segmentTick`, `confirm`, `reject`), safe in `LocalInspectionMode`. |

## Resources (`src/main/res/`)

- `font/space_mono_regular.ttf`, `font/space_mono_bold.ttf` — Bundled offline monospace font files.
- `values/strings.xml`, `values-es/strings.xml` — English and Spanish localized UI string catalogs.

## Architecture & Runtime Contracts

- **Zero-Glass Discipline:** Never introduce blurred translucent surfaces or drop-shadow glows; depth uses `1dp` hairline borders (`GridGray`) and `3dp` solid keycap lips (`DESIGN.md`).
- **GPU-Only Motion & Reduced Motion:** Animate `graphicsLayer` (`scaleX`, `scaleY`, `translationY`, `alpha`) via `XCanSprings`, and gate non-essential motion on `rememberReducedMotion()`.
- **Domain Decoupling:** Keep `:core:ui` free of `:core:model` imports; map domain objects to primitive/UI parameters at the `:app` or `:feature:*` boundary.

## Tests (`src/test/java/com/pavloglez/xcan/core/ui/theme/`)

- `MotionPhysicsTest.kt` — Verifies `appleSpring` harmonic stiffness conversion, `projectMomentum` symmetry, and `rubberBand` asymptotic clamping.
