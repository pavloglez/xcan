# `:core/data` Module Navigation

**Purpose:** Repositories, foreground LoggingService, DataStore preferences, WorkManager background sync, GPS/IMU sources.

**Dependency Flow:** Depends on: `:app`, `:core/bluetooth`, `:core/can`, `:core/database`, `:core/model`, `:core/network`

**Used By:** Consumed by: `:app`, `:core/database`, `:feature/canbus` (+5 more)

---

## 1. Module Architecture

### Core Responsibility
Repositories, foreground LoggingService, DataStore preferences, WorkManager background sync, GPS/IMU sources.

### Inbound Dependencies (Projects This Module Uses)
- `app`
- `core/bluetooth`
- `core/can`
- `core/database`
- `core/model`
- `core/network`

### Outbound Dependents (Who Imports This Module)
- `app`
- `core/database`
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
| `CanBusRepository` | `CanBusRepository` | interface |
| `CanBusRepository` | `CanExportFormat` | class |
| `LoggingService` | `LoggingService` | class |
| `LoggingState` | `LoggingState` | interface |
| `RepositoryModule` | `RepositoryModule` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 19 |
| Test Files | 6 |
| Coverage Ratio | 31.6% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
