# `:core/database` Module Navigation

**Purpose:** SQLCipher v6 encrypted Room DB (10 entities, 7 DAOs), Keystore passphrase setup, database migrations.

**Dependency Flow:** Depends on: `:core/data`, `:core/model`

**Used By:** Consumed by: `:core/data`

---

## 1. Module Architecture

### Core Responsibility
SQLCipher v6 encrypted Room DB (10 entities, 7 DAOs), Keystore passphrase setup, database migrations.

### Inbound Dependencies (Projects This Module Uses)
- `core/data`
- `core/model`

### Outbound Dependents (Who Imports This Module)
- `core/data`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `CanBusDao` | `CanBusDao` | interface |
| `CarProfileDao` | `CarProfileDao` | interface |
| `Converters` | `Converters` | class |
| `LogEntryDao` | `LogEntryDao` | interface |
| `LogSessionDao` | `LogSessionDao` | interface |
| `MaintenanceDao` | `MaintenanceDao` | interface |
| `ServiceScheduleDao` | `ServiceScheduleDao` | interface |
| `TelemetryDao` | `TelemetryDao` | interface |
| `XCanDatabase` | `XCanDatabase` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 20 |
| Test Files | 0 |
| Coverage Ratio | 0.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
