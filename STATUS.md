# AI-TRAD-X repository status

Last verified against `hardening/phase-1` at commit
`806d3e038b4555194776976e73986ea1a9da5878f056680cd3a452565d78bbed`
(2026-12-26).

## Verified CI for this commit

- Android CI run `51936991334`: passed.
  - Kotlin/JVM tests passed.
  - Android Lint passed.
  - Encrypted Room migration instrumentation tests passed on the API 35 x86_64 emulator.
  - Debug APK assembled and uploaded as `AI-TRAD-X-debug-apk`.
  - Artifact SHA-256: `b4a21620df64569ae06be29b4e8249ba2eead4879b769d7447d0df0587ddf9a7`.
  - Artifact size: 25,472,507 bytes; retention through 2027-01-09.
- CodeQL run `51936991307`: completed successfully. The workflow built Android/Kotlin modules and completed the Java/Kotlin analysis action.
- Secret scanning passed on the current hardening sequence.
- CI results do not replace physical-device validation or release certification.

## Implemented foundations

- Android-first multi-module Kotlin application with Compose/Material 3 screens.
- Public Binance market data ingestion, closed-candle validation, encrypted Room persistence, checkpoints and periodic best-effort WorkManager catch-up.
- Market intelligence indicators include SMA/EMA, RSI, ATR/ATR%, ADX, CMF, VWAP, realized volatility, MACD and Bollinger Bands.
- Strategy confluence is fail-closed and advisory-only; its agreement score is not a calibrated probability.
- Risk-gate and paper-trading foundations; live exchange order execution is not implemented.
- Backtesting includes chronological signal replay, a long-only spot portfolio simulator with fees/slippage and next-open fills, walk-forward splitting and descriptive performance statistics. It is not a full exchange microstructure simulator.
- Provider gateway includes deterministic health-aware routing, timeouts, guarded retries/fallback, circuit breakers, token/quota accounting foundations and durable encrypted Room quota reservations. Remote providers remain disabled unless safely configured.
- SQLCipher + Room database, Android Keystore-wrapped random database key, versioned migrations and fail-closed handling for missing key envelopes.
- Local model artifact verification and lifecycle contracts. AI Studio includes GGUF import into app-private storage with SHA-256 and fixed-header checks; this is not full GGUF parsing or inference.

## Build configuration

- AGP 9.4.0; Kotlin JVM and Compose compiler plugin 2.4.21; KSP 2.3.15.
- Gradle 9.6.0; JDK 17.
- Android compileSdk 37, targetSdk 36, minSdk 26.
- Compose BOM 2026.09.00; Room 3.0.3; SQLCipher Android 4.22.0; OkHttp 5.5.1.

## Remaining work — not production complete

1. Integrate and validate a native GGUF inference backend (ABI-specific libraries, tokenizer, context/KV-cache sizing, cancellation, streaming, unload/reload and device compatibility). MLC and LiteRT need independent parsers/backends.
2. Connect model runtime lifecycle to AI Studio, device memory/thermal scheduling, and the advisory pipeline. Imported files must not be presented as runnable models.
3. Implement and test encrypted database backup/restore, key-loss recovery and WAL-safe snapshot handling.
4. Add physical-device tests for Keystore behavior, biometric flows, SQLCipher lifecycle, model memory pressure, thermal throttling and background scheduling.
5. Extend multi-symbol breadth and market feed health/latency observability; current watchlist breadth is limited to configured instruments.
6. Expand backtesting with short positions, partial fills, liquidity/order-book constraints, funding where applicable, and statistical robustness tests.
7. Complete end-to-end integration tests for provider adapters, durable quota reservation/settlement/reconciliation and safe secret storage.

## Safety boundary

AI analysis remains advisory-only. Live trading is disabled and no real exchange orders are submitted. Remote provider credentials must never be embedded in the APK or repository. No production readiness or 10/10 acceptance is claimed until outstanding work is implemented and evidenced by tests.
