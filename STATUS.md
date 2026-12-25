# Repository status

## Verified repository contents
- 321 tracked files in the Git tree at the last count.
- New independent Android-first repository; no files from other repositories were modified.
- Multi-module Gradle structure for Android, common, market data, quant, risk, trading, AI, storage, security, device, strategy, backtesting, model runtime and provider gateway.

## Implemented foundations
- Compose-first Material 3 adaptive navigation and dedicated app screens.
- Dynamic system colors, edge-to-edge UI and a read-only launcher widget.
- Android device telemetry and callback-based connectivity observation.
- Android Keystore-wrapped random database key, SQLCipher 4.22.0 and Room 3.0.3 database.
- Room entities/DAOs and repositories for candles, audit records and checkpoints.
- Biometric-gated AES-GCM vault for protected secrets.
- Binance public REST klines and read-only WebSocket kline client.
- Candle integrity, backfill planning, indicators, strategies, risk gate, paper accounting and chronological replay foundations.
- GitHub Actions build workflow, CodeQL workflow, secret scanning and Dependabot configuration.

## Build configuration
- Kotlin 2.5.0, AGP 9.4.0, Gradle 9.6.0, JDK 17.
- compileSdk 37; targetSdk 36 until API 37 behavior-change and device tests pass.
- Compose BOM 2026.09.00, Material 3 adaptive 1.3.0.
- Room 3.0.3, SQLCipher for Android 4.22.0, OkHttp 5.5.1.

## CI incident and remediation\n- Run 142 (commit `344007b94f4c29eda2fef296e68cd7ed685298cd6d81e520b962dfcd634e22b6`) failed before build: checkout attempted to fetch the event SHA as a remote ref and Git reported `couldn't find remote ref`. No Gradle task ran.\n- Hardening branch updates CI checkout to resolve the branch ref for push/dispatch and the PR head SHA for pull requests; CI action versions are refreshed. This remediation remains unverified until a new run completes.\n\n## Not yet verified
- GitHub Actions build/test workflow has been triggered but no successful result has yet been confirmed.
- Gradle wrapper scripts/JAR are not committed; CI installs Gradle 9.6.0 directly.
- No physical-device installation, biometric lifecycle, encrypted database restore, native model inference, thermal or memory testing has been completed.
- No Qwen/MLC/llama.cpp runtime adapters or live exchange order execution have been integrated yet.
- The current backtest module performs validated chronological signal replay; it is not yet a full fill/fees/slippage portfolio simulator.

## Safety
Live trading is not implemented. Risk defaults to disabled. AI remains advisory-only. The current code is a substantial foundation, not a production-ready trading release.
