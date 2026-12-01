# XCan Project Instructions for Claude

When working on this project, you MUST read and adhere to the established project rules and documentation. Do NOT hallucinate architectures, dependencies, or UI patterns. 

## Mandatory Reading Before Any Task:
1. **`NAVIGATION.md`** (Root)
   Start here for fast module & code routing. Contains the 14-module dependency DAG, task-to-code mapping, and global invariants.

2. **`.agents/AGENTS.md`**
   Single source of truth for project identity, tech stack, core rules (MVI, Compose, dispatchers), and design philosophy.

3. **Module `NAVIGATION.md` & `README.md` files**
   This is a 14-module Android project. For any module (e.g., `core/bluetooth`, `feature/diagnostics`), read:
   - `<module>/NAVIGATION.md` — Internal dependency flow, public API contracts, and inbound/outbound references.
   - `<module>/README.md` — Detailed architecture role, file index, MVI state/effect models, Hilt bindings, test map.

4. **`.agents/skills/`**
   When working on UI components, transitions, or animations, consult the Emil Kowalski motion physics and Telemetry Spec-01 design principles.

5. **`DESIGN.md`**
   Telemetry Spec-01 (Stitch-compliant) Zero-Glass hardware aesthetic: anodized graphite, Chalk silkscreen, Space Mono (tnum), mechanical tactile UI, no glassmorphism. All new UI must comply.

## Development & Verification Standards:
- **Test Command:** Always verify changes with `./gradlew test --daemon`.
- **Architectural Pattern:** Unidirectional Data Flow (MVI) with `StateFlow` and pure immutable state.
- **Dispatchers:** Always inject `DispatcherProvider` from `:core:model`; never hardcode `Dispatchers.IO`.
- **UI Architecture:** Follow `Telemetry Spec-01` (DESIGN.md) — use `1dp` hairline borders, `3dp` mechanical key lips, `TactileKey` buttons, `XCanSprings` motion tokens. Do NOT use glassmorphism/Haze.

