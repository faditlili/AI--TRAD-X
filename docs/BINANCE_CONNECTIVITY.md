# Binance market connectivity

Public market-data access uses Binance's dedicated, unauthenticated market-data-only endpoints:
- REST: `https://data-api.binance.vision`
- WebSocket: `wss://data-stream.binance.vision:443`

These endpoints do not accept or require exchange trading credentials. Keep public market data isolated from any future signed trading adapter.

## Current adapter guarantees

- REST requests are bounded by connect/read/call timeouts and the provider's maximum kline page size.
- Candle closure is determined against Binance server time (`GET /api/v3/time`), not the handset wall clock. The server-time lookup is injectable for deterministic tests.
- The WebSocket adapter handles one raw kline stream, uses OkHttp ping frames, preserves the exchange's explicit `x` closed flag and isolates listener exceptions.
- The historical Room candle store rejects empty, open, mixed-symbol, mixed-interval, overlapping, out-of-order or malformed batches. Gaps remain visible and are not silently fabricated.
- HTTP 429/418 and `Retry-After` must feed the provider backoff/rate-limit policy.
- The owner must implement lifecycle-aware reconnect, backfill from the persisted checkpoint, deduplication and gap repair before marking a feed LIVE.
- The UI must never infer LIVE from socket-connected alone; the latest closed candle must be persisted and pass freshness/continuity checks.
- Never log full response payloads or credentials.

## Operational constraints

Binance documents that a WebSocket connection is valid for 24 hours and can be disconnected at that boundary. The server sends ping frames every 20 seconds. Reconnect must be planned, jittered and followed by REST reconciliation rather than treated as an uninterrupted stream.

The dedicated market-data-only hosts are preferred for read-only data. They cannot provide user-data streams. Do not use them for account balances, order status or order submission.

## Remaining end-to-end work

The repository still needs a single owner that sequences:
1. Load checkpoint and cached candles.
2. Backfill missing closed candles over REST.
3. Validate and persist the closed series.
4. Persist the checkpoint only after the candle write succeeds.
5. Open the WebSocket stream and accept only mapped updates.
6. On reconnect, backfill again before reporting healthy.
7. Publish a timestamped feed state to a repository/ViewModel observed by Compose.

Until this coordinator and its recovery tests exist, the feed must remain `UNVERIFIED` in the dashboard.
