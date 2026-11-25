# App Module (`:app`)

The `:app` module serves as the primary entry point and navigation shell for XCan, wiring together all `:core` and `:feature` modules.

## Architecture Role
- **Application Lifecycle**: Hosts `XCanApplication` (`@HiltAndroidApp`) and `MainActivity`.
- **`XCanAppShell`**: Hosts the `Telemetry Spec-01` `Scaffold` with:
  - **`HwTopBar`**: Displays live recording state, active CAN/OBD protocol, real `ATRV` / `0142` battery voltage, screen title, active vehicle chassis switcher, and contextual back navigation.
  - **`HwBottomNav`**: 4-slot boxed hardware navigation bar (`[01] DASH · [02] LOGS · [03] DTC · [04] CONF`).
- **Type-Safe Navigation (`AppNavigation.kt`)**:
  - `DashboardRoute` (`[01] DASH`)
  - `LogSessionsRoute` (`[02] LOGS`) & `LogSessionDetailRoute(sessionId)`
  - `DiagnosticsRoute` (`[03] DTC`) & `CanBusRoute`
  - `ConfigRoute` (`[04] CONF`) & `MaintenanceRoute`
