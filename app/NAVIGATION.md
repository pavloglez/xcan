# `:app` Module Navigation

**Purpose:** Application entry point, SQLCipher setup, Hilt DI, Navigation Compose, persistent chrome.

**Dependency Flow:** Depends on: `:core/bluetooth`, `:core/data`, `:core/model`, `:core/ui`, `:feature/canbus`, `:feature/config`, `:feature/dashboard`, `:feature/diagnostics`, `:feature/logging`, `:feature/maintenance`

**Used By:** Consumed by: `:core/data`

---

## 1. Module Architecture

### Core Responsibility
Application entry point, SQLCipher setup, Hilt DI, Navigation Compose, persistent chrome.

### Inbound Dependencies (Projects This Module Uses)
- `core/bluetooth`
- `core/data`
- `core/model`
- `core/ui`
- `feature/canbus`
- `feature/config`
- `feature/dashboard`
- `feature/diagnostics`
- `feature/logging`
- `feature/maintenance`

### Outbound Dependents (Who Imports This Module)
- `core/data`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `MainActivity` | `MainActivity` | class |
| `XCanApplication` | `XCanApplication` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 4 |
| Test Files | 3 |
| Coverage Ratio | 75.0% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
