# `:feature/dashboard` Module Navigation

**Purpose:** Live 6-instrument Bento cockpit, Track Mode lap timer, BLE scanner, PID selector, car profile switcher.

**Dependency Flow:** Depends on: `:core/bluetooth`, `:core/data`, `:core/model`, `:core/ui`

**Used By:** Consumed by: `:app`

---

## 1. Module Architecture

### Core Responsibility
Live 6-instrument Bento cockpit, Track Mode lap timer, BLE scanner, PID selector, car profile switcher.

### Inbound Dependencies (Projects This Module Uses)
- `core/bluetooth`
- `core/data`
- `core/model`
- `core/ui`

### Outbound Dependents (Who Imports This Module)
- `app`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `CarProfileViewModel` | `CarProfileEffect` | interface |
| `CarProfileViewModel` | `ShowError` | class |
| `DashboardScreen` | `GarageSheetPurpose` | class |
| `DashboardViewModel` | `DashboardEffect` | interface |
| `DashboardViewModel` | `ShowToast` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 10 |
| Test Files | 6 |
| Coverage Ratio | 60.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
