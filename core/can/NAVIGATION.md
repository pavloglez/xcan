# `:core/can` Module Navigation

**Purpose:** CAN frame parser, ISO-TP reassembler, UDS codec, 8-shard filter planner, TX safety policy.

**Dependency Flow:** Depends on: `:core/model`

**Used By:** Consumed by: `:core/bluetooth`, `:core/data`, `:feature/canbus`

---

## 1. Module Architecture

### Core Responsibility
CAN frame parser, ISO-TP reassembler, UDS codec, 8-shard filter planner, TX safety policy.

### Inbound Dependencies (Projects This Module Uses)
- `core/model`

### Outbound Dependents (Who Imports This Module)
- `core/bluetooth`
- `core/data`
- `feature/canbus`

---

## 2. Public API Index (Top Symbols)

| File | Public Symbol | Kind |
| :--- | :--- | :--- |
| `CanFrameParser` | `CanLineParseResult` | interface |
| `CanFrameParser` | `Frame` | class |
| `CanIdAggregator` | `CanIdAggregator` | class |
| `CanShardPlanner` | `CanShard` | class |
| `IsoTpReassembler` | `IsoTpReassembler` | class |
| `TxSafetyPolicy` | `TxSafetyPolicy` | class |

**Complete Index:** See [`README.md`](README.md) for exhaustive file listing and all symbols.

---

## 3. Test Coverage

| Metric | Value |
| :--- | :--- |
| Production Files | 8 |
| Test Files | 5 |
| Coverage Ratio | 62.5% |

---

## 4. Quick Links

- **Full Module Docs:** [`README.md`](README.md) — Detailed architecture, all files, MVI state/effect models, Hilt DI, threading notes.
- **Root Navigation:** [`../../NAVIGATION.md`](../../NAVIGATION.md) — 14-module DAG, task-to-code routing (≤2 hops).
- **Global Invariants:** [`../../NAVIGATION.md#3-global-architectural-invariants`](../../NAVIGATION.md#3-global-architectural-invariants)
- **Design System:** [`../../DESIGN.md`](../../DESIGN.md) — Telemetry Spec-01, Zero-Glass, tokens.
