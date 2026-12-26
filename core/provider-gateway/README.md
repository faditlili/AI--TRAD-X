# Provider gateway

Optional remote AI provider adapters. Remote calls remain disabled unless explicitly configured and enabled. All provider content is untrusted advisory input; the deterministic Risk Engine retains authority over trading decisions.

## Execution and billing safety

- Every selected provider requires an explicit quota policy before dispatch.
- Each potentially billable attempt reserves its own maximum input/output tokens and estimated spend before network dispatch.
- Retry and fallback are opt-in through repeat-safe policy. Ambiguous timeout, cancellation, or transport failure keeps the reservation held for reconciliation.
- A successful response without complete usage is treated as a failed-closed result; its reservation remains held.
- Settlement failures never trigger another remote attempt, preventing accidental duplicate billing.
- Caller cancellation propagates. Provider timeout is reported separately.
- Credentials, prompts, and response bodies must never be written to quota records or logs.

## Quota storage

`ProviderQuotaReservationStore` is the storage boundary. The synchronized `QuotaLedger` adapter is process-local and intended for tests or explicitly ephemeral sessions. Android exposes `RoomProviderQuotaReservationStore`, backed by the SQLCipher-encrypted Room database. Its transactions reserve and settle per provider, model, and UTC day; pending attempts survive process death and are marked ambiguous on next startup. Ambiguous reservations are not automatically refunded.

The Android application exposes the durable store asynchronously after encrypted database initialization via `AiTradXApplication.providerQuotaStore()`. The host must create a `ProviderQuotaPolicy` with an explicit provider/model budget and UTC day key, then inject it into `ProviderExecutionCoordinator`. No remote provider is enabled by this storage change.
