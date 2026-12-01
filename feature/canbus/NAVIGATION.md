# `:feature/canbus` Module Navigation

**Purpose:** 4-tab CAN analyzer (SCAN/SNIFF/TX/UDS/LOGS), ECU discovery map, 4-gate TX console, candump/CSV export.

**Dependency Flow:** Depends on: `:core/bluetooth`, `:core/can`, `:core/data`, `:core/model`, `:core/ui`

**Used By:** Consumed by: `:app`

---

## 1. Module Architecture

### Core Responsibility
4-tab CAN analyzer (SCAN/SNIFF/TX/UDS/LOGS), ECU discovery map, 4-gate TX console, candump/CSV export.

### Inbound Dependencies (Projects This Module Uses)
- `core/bluetooth`
- `core/can`
- `core/data`
- `core/model`
- `core/ui`

### Outbound Dependents (Who Imports This Module)
- `app`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `CanBusUiState` | `CanBusEffect` | interface |
| `CanBusUiState` | `CanBusIntent` | interface |
| `CanBusUiState` | `CanBusTab` | class |
| `CanBusUiState` | `DiscoveryStatus` | interface |
| `CanBusUiState` | `Scanning` | class |
| `CanBusUiState` | `SelectTab` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 5 |
| Test Files | 2 |
| Coverage Ratio | 40.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
