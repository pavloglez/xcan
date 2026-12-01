# `:core/model` Module Navigation

**Purpose:** Pure Kotlin domain models, SAE J1979 PID decoders, track math, coroutine dispatchers (zero Android imports).

**Dependency Flow:** Leaf module (no project dependencies).

**Used By:** Consumed by: `:app`, `:core/bluetooth`, `:core/can` (+9 more)

---

## 1. Module Architecture

### Core Responsibility
Pure Kotlin domain models, SAE J1979 PID decoders, track math, coroutine dispatchers (zero Android imports).

### Inbound Dependencies (Projects This Module Uses)
(none — leaf module)

### Outbound Dependents (Who Imports This Module)
- `app`
- `core/bluetooth`
- `core/can`
- `core/data`
- `core/database`
- `core/network`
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
| `AdapterCapabilities` | `AdapterCapabilities` | class |
| `AdapterCapabilities` | `AdapterChipset` | class |
| `CanBusProfile` | `CanBusProfile` | class |
| `CanFrame` | `CanFrame` | class |
| `CanOperations` | `BufferOverflow` | class |
| `CanOperations` | `Denied` | class |
| `CanOperations` | `DiscoveryEvent` | interface |
| `CanOperations` | `GatewayStatus` | class |
| `CanOperations` | `MonitorWarning` | interface |
| `CanOperations` | `Positive` | class |
| _(+19 more)_ | — | — |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 20 |
| Test Files | 2 |
| Coverage Ratio | 10.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
