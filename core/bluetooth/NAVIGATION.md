# `:core/bluetooth` Module Navigation

**Purpose:** Kable BLE GATT transport, ELM327/STN parser, OBD-II polling, CAN bus snooping, link diagnostics.

**Dependency Flow:** Depends on: `:core/can`, `:core/model`

**Used By:** Consumed by: `:app`, `:core/data`, `:feature/canbus` (+4 more)

---

## 1. Module Architecture

### Core Responsibility
Kable BLE GATT transport, ELM327/STN parser, OBD-II polling, CAN bus snooping, link diagnostics.

### Inbound Dependencies (Projects This Module Uses)
- `core/can`
- `core/model`

### Outbound Dependents (Who Imports This Module)
- `app`
- `core/data`
- `feature/canbus`
- `feature/config`
- `feature/dashboard`
- `feature/diagnostics`
- `feature/maintenance`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `BleDataSource` | `BleDataSource` | interface |
| `BleDataSource` | `ConnectionStatus` | class |
| `BleLink` | `BleLink` | interface |
| `BleLink` | `BleLinkFactory` | interface |
| `BleLink` | `KableBleLink` | class |
| `BluetoothModule` | `BluetoothModule` | class |
| `CanBusDataSource` | `CanBusDataSource` | interface |
| `ElmLineAssembler` | `ElmToken` | interface |
| `ElmLineAssembler` | `Line` | class |
| `ElmTransport` | `ElmResponse` | interface |
| _(+9 more)_ | — | — |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 26 |
| Test Files | 8 |
| Coverage Ratio | 30.8% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
