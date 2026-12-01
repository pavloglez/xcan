# `:feature/logging` Module Navigation

**Purpose:** Telemetry session archive, synchronized OscilloscopeTrace playback analyzer, SAF CSV export.

**Dependency Flow:** Depends on: `:core/data`, `:core/model`, `:core/ui`

**Used By:** Consumed by: `:app`

---

## 1. Module Architecture

### Core Responsibility
Telemetry session archive, synchronized OscilloscopeTrace playback analyzer, SAF CSV export.

### Inbound Dependencies (Projects This Module Uses)
- `core/data`
- `core/model`
- `core/ui`

### Outbound Dependents (Who Imports This Module)
- `app`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `LogSessionDetailViewModel` | `LaunchCsvExport` | class |
| `LogSessionDetailViewModel` | `LogDetailEffect` | interface |
| `LogSessionDetailViewModel` | `SensorMetricSeries` | class |
| `LogSessionsViewModel` | `DeleteSession` | class |
| `LogSessionsViewModel` | `LogSessionsIntent` | interface |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 4 |
| Test Files | 4 |
| Coverage Ratio | 100.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
