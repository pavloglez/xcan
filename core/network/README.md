# `:core:network` — REST API Contracts & Remote Sync DTOs

HTTP client configuration and wire DTOs supporting background cloud synchronization of vehicle maintenance records.

- **Namespace:** `com.pavloglez.xcan.core.network`
- **Plugins:** `com.android.library`, `hilt`, `ksp`
- **Depends On:** `:core:model` (+ Retrofit, OkHttp, Gson)
- **Consumed By:** `:core:data`

## Package & File Index

### `com.pavloglez.xcan.core.network` — Retrofit Service Contract

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `XCanApiService.kt` | `XCanApiService` | Retrofit `suspend` endpoints for fetching (`GET`) and batch-uploading (`POST`) maintenance logs. |

### `com.pavloglez.xcan.core.network.di` — Dependency Injection

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `NetworkModule.kt` | `NetworkModule` | Hilt `SingletonComponent` provider building `Retrofit` (`GsonConverterFactory`) and `XCanApiService`. |

### `com.pavloglez.xcan.core.network.model` — Wire DTOs

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `MaintenanceLogDto.kt` | `MaintenanceLogDto`, `toDomainModel()`, `toDto()` | Gson `@SerializedName` wire payload and bidirectional mappers to `MaintenanceLog`. |

## Architecture & Runtime Contracts

- **Offline-First Boundary:** Consumed exclusively by `:core:data` (`MaintenanceRepository` / `SyncWorker`); `:feature:*` modules never call network APIs directly.
- **TLS Pinning:** Domain pinning for `mock.xcantelemetry.com` is configured in `:app/src/main/res/xml/network_security_config.xml`.

## Tests

- None currently in `:core:network` (exercised via mocked `XCanApiService` in `:core:data` tests).
