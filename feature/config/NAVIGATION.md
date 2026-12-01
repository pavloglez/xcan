# `:feature/config` Module Navigation

**Purpose:** Metric/Imperial toggle, ISO 15765-4 protocol selector, BLE adapter plate, feature launch keys.

**Dependency Flow:** Depends on: `:core/bluetooth`, `:core/data`, `:core/model`, `:core/ui`

**Used By:** Consumed by: `:app`

---

## 1. Module Architecture

### Core Responsibility
Metric/Imperial toggle, ISO 15765-4 protocol selector, BLE adapter plate, feature launch keys.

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
| `ConfigViewModel` | `ConfigIntent` | interface |
| `ConfigViewModel` | `ToggleMetric` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 2 |
| Test Files | 2 |
| Coverage Ratio | 100.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
