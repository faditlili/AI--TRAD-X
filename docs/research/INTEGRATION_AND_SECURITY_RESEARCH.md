# AI-TRAD-X integration and security research audit

**Audit baseline:** `da8db257bb794b49037669c3accc31e024d7fd9eddac6738b7150829edf17eb4`  
**Scope:** Android application, market-data ingestion, quant classification, local persistence, provider gateway, device telemetry and CI.  
**Status:** Architecture review and targeted hardening; this document does not claim end-to-end production readiness.

## Executive finding

The repository contains useful individual components, but a complete live-data-to-dashboard pipeline is not yet demonstrated. In particular, the Binance REST client, WebSocket session, Room candle store, checkpoint store and market-regime classifier exist as separate pieces. The current dashboard intentionally reports `NO VERIFIED FEED`; no verified production owner was found that coordinates backfill, streaming, validation, persistence, freshness and UI state.

Do not replace these explicit unavailable states with simulated metrics.

## Evidence-based integration inventory

| Area | Existing implementation | Verified gap |
|---|---|---|
| Public market data | `BinanceRestClient`, `BinanceWebSocketSession`, `BinanceKlineMapper` | No production coordinator connecting REST backfill, stream, persistence and checkpoint |
| Persistence | SQLCipher-backed Room factory, `RoomCandleStore`, `RoomCheckpointStore` | No proven end-to-end recovery/replay test from checkpoint through gap-free candle history |
| Market quality | `CandleValidator`, `CandleSeriesValidator`, `MarketQualityGate`, stale-data policy | Quality and freshness policies are not yet shown as a single ingestion gate used by all consumers |
| Quant | EMA, ATR, ADX and regime classifier | The UI has no verified indicator snapshot source; freshness-aware classifier overload must be called by the production path |
| Portfolio | Position, ClosedPosition, TradeFill, PortfolioSnapshot contracts | Persistent position/fill ledger and valuation pipeline are not connected to the Portfolio screen |
| Device | Android OS telemetry snapshot and lifecycle-aware refresh | Battery status must preserve UNKNOWN rather than infer NOT_CHARGING when the OS broadcast is absent |
| AI providers | Provider routing, circuit breaker, retry, quota and token-budget policies | No provider adapter/runtime state is currently surfaced as verified model readiness in the dashboard |
| Security | SQLCipher, Android Keystore wrapper, cleartext traffic disabled | Biometric-gated key use is not established by the current database-key configuration; do not label it enforced |
| CI | Kotlin/JVM tests, APK assembly, Secret scan, CodeQL workflow | CodeQL Kotlin extraction is paused because the configured Kotlin compiler is newer than the supported extractor |

## Market-data integration requirements

The official Binance WebSocket documentation states that a connection is valid for 24 hours, server ping frames arrive every 20 seconds, and kline events carry an explicit `x` closed flag. The application already configures WebSocket ping handling, but its session class explicitly delegates reconnect ownership to its caller. A production coordinator must therefore:

1. Own the socket and cancel it with the screen/application lifecycle policy.
2. Reconnect before or at the 24-hour connection boundary and after unexpected disconnects using bounded exponential backoff with jitter.
3. On reconnect, backfill REST candles from the persisted last-closed checkpoint before declaring the feed healthy.
4. Deduplicate by (symbol, interval, openTime), reject out-of-order or malformed batches, and only advance the checkpoint after the corresponding closed candles have been committed.
5. Preserve open-candle updates for display only; close-based signals and regime classification must consume closed candles.
6. Track source ID, receive time, exchange event time, last closed-candle time, reconnect count, HTTP status/rate-limit state and data gaps.
7. Expose one typed feed state: CONNECTING, LIVE, STALE, DEGRADED, OFFLINE or ERROR, with a reason and timestamps.

A dedicated market-data-only Binance endpoint is available without API credentials. Evaluate `data-api.binance.vision` for REST and `data-stream.binance.vision` for public streams as a deployment hardening option, while retaining explicit endpoint configuration and regional connectivity tests. Do not add exchange trading credentials to public market-data clients.

## Offline-first and lifecycle requirements

Android's official architecture guidance recommends a local data source as the source of truth for offline-first repositories. Network data should update the local source, and UI should observe the local source rather than rendering independent network responses.

For this app:
- Room should remain the read source of truth for historical candles and the paper ledger.
- Repositories should expose `Flow`/suspend APIs and be main-safe; blocking OkHttp calls must run on an IO dispatcher.
- A network reconnect must not erase valid cached market history.
- A stale cache must be labeled stale; it must not silently become a live quote.
- Periodic background refresh, if introduced, should use WorkManager constraints and must not duplicate the foreground WebSocket owner.
- The UI should render loading, offline-cache, stale, empty, error and live states distinctly.

## Security and privacy requirements

Use OWASP MASVS as a verification checklist, not as a badge:
- **STORAGE / CRYPTO:** verify SQLCipher initialization, key envelope integrity, backup exclusions, key zeroization, migration recovery and failure-closed behavior.
- **AUTH:** if biometric approval is a real security boundary, configure the Keystore key with user-authentication requirements and test invalidation/recovery. A biometric prompt by itself is not proof that database access is gated.
- **NETWORK:** keep TLS validation enabled, cleartext disabled, validate remote hostnames, avoid logging sensitive payloads, and review any certificate pinning policy for safe rotation and recovery.
- **PLATFORM:** review exported components, PendingIntent mutability, app links, notifications and widget data exposure.
- **PRIVACY:** request only needed permissions and keep market-data-only traffic separate from private user/account data.
- **RESILIENCE:** test release shrinking, dependency integrity, tamper/error handling and update paths without relying on obfuscation as the only control.

Do not introduce certificate pinning until endpoint ownership, key rotation and a recovery strategy are documented; incorrect pinning can permanently disable connectivity.

## Quantitative correctness requirements

- Indicators must include symbol, interval, input candle count, last input close time, calculation time and quality status.
- A value without a sufficiently fresh and contiguous input series must be unavailable, not zero.
- RSI, EMA, ADX and ATR must have documented warm-up lengths and deterministic tests against known vectors.
- Breadth must disclose the universe, inclusion/exclusion rules, sample count and timestamp.
- Coverage must disclose requested symbols, successful symbols, failed symbols and stale symbols.
- Market regime must be UNCLASSIFIED whenever any required input is invalid, mixed, incomplete or stale.
- Backtests must include fees, slippage, funding where relevant, survivorship/look-ahead controls and out-of-sample evaluation.

## Portfolio accounting requirements

Do not infer positions from open orders. A reliable paper ledger needs immutable order/fill events, idempotent fill IDs, position transitions, fee currency and amount, realized PnL, mark price source/time, cash movements and an auditable reconciliation path. Persist the ledger transactionally and derive snapshots from it. Until then, the UI must continue to say that the paper ledger is unavailable.

## CI and CodeQL finding

The project currently uses Kotlin 2.5.0. The CodeQL supported-language documentation lists Kotlin support only through the 2.4.x line, and the upstream CodeQL issue for Kotlin 2.5.0 records that the extractor rejects it pending a compatible bundle. Disabling Kotlin extraction while leaving no Java source files can result in a CodeQL run that has no source code to analyze. Do not call that a successful Kotlin security scan.

Recommended options, in order:
1. Upgrade CodeQL when a shipped bundle explicitly supports Kotlin 2.5.0 and re-enable Kotlin extraction.
2. If immediate Kotlin CodeQL is mandatory, evaluate a coordinated Kotlin/compiler/dependency downgrade only after proving Compose, KSP, Room and Android Gradle compatibility in a separate branch.
3. Meanwhile retain secret scanning, dependency/SBOM review, Android lint, unit/instrumentation tests and a Kotlin-aware static-analysis tool; label the temporary CodeQL coverage limitation clearly.

## Research references

- Android data layer: https://developer.android.com/topic/architecture/data-layer
- Android offline-first architecture: https://developer.android.com/topic/architecture/data-layer/offline-first
- Android Keystore: https://developer.android.com/privacy-and-security/keystore
- OWASP MASVS: https://mas.owasp.org/MASVS/
- OWASP MASVS network controls: https://mas.owasp.org/MASVS/08-MASVS-NETWORK/
- Binance WebSocket streams: https://github.com/binance/binance-spot-api-docs/blob/master/web-socket-streams.md
- Binance public market-data-only endpoints: https://github.com/binance/binance-spot-api-docs/blob/master/faqs/market_data_only.md
- CodeQL supported languages: https://codeql.github.com/docs/codeql-overview/supported-languages-and-frameworks/
- CodeQL Kotlin 2.5.0 support tracking: https://github.com/github/codeql/issues/23167

## Exit criteria before claiming production readiness

- [ ] One end-to-end market pipeline test: REST backfill -> validation -> Room commit -> checkpoint -> WebSocket update -> reconnect -> gap repair.
- [ ] No stale/future candle can reach a live signal or regime result.
- [ ] Dashboard values are all traceable to typed, timestamped snapshots.
- [ ] Portfolio is derived from a persistent, fee-aware paper ledger.
- [ ] Model readiness is derived from actual GGUF/MLC runtime state.
- [ ] Database failure, key invalidation and migration failures are recoverable without silent data loss.
- [ ] Android CI tests and debug APK assembly pass on the exact PR head.
- [ ] CodeQL or a documented equivalent covers Kotlin source without masking extraction failures.
- [ ] Instrumentation tests pass on at least one physical Android device and one emulator profile.
- [ ] RTL, accessibility, low-memory and network-loss behavior are verified.
