# `:core/ui` Module Navigation

**Purpose:** Telemetry Spec-01 Zero-Glass theme, Space Mono font, ChassisPanel, TactileKey, OscilloscopeTrace, XCanSprings.

**Dependency Flow:** Leaf module (no project dependencies).

**Used By:** Consumed by: `:app`, `:feature/canbus`, `:feature/config` (+4 more)

---

## 1. Module Architecture

### Core Responsibility
Telemetry Spec-01 Zero-Glass theme, Space Mono font, ChassisPanel, TactileKey, OscilloscopeTrace, XCanSprings.

### Inbound Dependencies (Projects This Module Uses)
(none — leaf module)

### Outbound Dependents (Who Imports This Module)
- `app`
- `feature/canbus`
- `feature/config`
- `feature/dashboard`
- `feature/diagnostics`
- `feature/logging`
- `feature/maintenance`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `TelemetryHardwareKit` | `ChamferShape` | class |
| `TelemetryHardwareKit` | `TactileKeyVariant` | class |
| `XCanHaptics` | `XCanHaptics` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 15 |
| Test Files | 1 |
| Coverage Ratio | 6.7% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
