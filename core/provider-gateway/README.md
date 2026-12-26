# Provider gateway

Optional remote AI provider adapters. Require HTTPS, explicit enablement, per-provider timeouts, bounded retries, circuit breaking, quota/cost tracking and secret references. Provider responses are untrusted advisory content and must not gain execution permissions.

## Execution semantics

- Remote providers remain disabled unless explicitly enabled by configuration and the selection policy.
- `ProviderExecutionCoordinator` applies each provider's configured timeout and uses the existing health-aware router and per-provider circuit breakers.
- Caller cancellation propagates; it is not counted as a provider failure. A cancelled half-open probe is released neutrally.
- Retries and fallback are disabled unless the caller explicitly marks a request `repeatSafe`. This is important because providers may bill every attempt, including timed-out attempts.
- Only exceptions accepted by the injected retry classifier are retried. Permanent failures are not retried by default.
- Fallback candidates are selected through the same health policy; attempted provider IDs are excluded. A missing adapter is never selected.
- The coordinator does not claim to enforce daily quota or account tokens/cost. `QuotaBudget` is currently a read-only budget predicate; atomic reservation and settlement must be implemented before it can safely gate concurrent requests.
- Request IDs are passed to adapters but prompts, credentials, and response bodies must not be logged by the gateway.
- Responses remain advisory. The Risk Engine retains authority over any trading decision.


## Quota reservations

`QuotaLedger` provides synchronized, process-local reservations for request count, total tokens, and estimated spend. Reserve the maximum before dispatch, then settle once with actual usage. Actual overages are recorded and block later reservations; duplicate reservations and double settlement are rejected. Release is allowed only when the caller can prove the request was never submitted. Never release an ambiguous timeout or transport failure: retain the reservation for reconciliation. This ledger is not durable across process death and must be backed by persistent transactional storage before being used as an account-wide or production daily quota.
