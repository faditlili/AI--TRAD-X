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
- compileSdk 36; targetSdk 36, matching the Android SDK packages available to the CI runner. API 37 remains deferred until the SDK package is published and device validation is possible.
- Compose BOM 2026.09.00, Material 3 adaptive 1.3.0.
- Room 3.0.3, SQLCipher for Android 4.22.0, OkHttp 5.5.1.

## CI incident and remediation\n- Run 142 failed because the event SHA was not fetchable as a remote ref. Run 148 then exposed the root cause: the repository uses Git SHA-256 object format, while `actions/checkout` initialized a SHA-1 client (`fatal: mismatched algorithms: client sha1; server sha256`). No Gradle task ran in either attempt.\n- The hardening branch now initializes Git with `--object-format=sha256` and fetches the event branch/PR ref directly using the read-only workflow token. This remediation remains unverified until the next CI run completes. The first successful SHA-256 checkout reached SDK installation, where `platforms;android-37` was unavailable; the build now targets the available API 36 platform. The next run reached Gradle and exposed an AGP 9 built-in Kotlin conflict; the redundant `org.jetbrains.kotlin.android` plugin was removed from the Android app and root plugin declarations.\n\n## Not yet verified
- GitHub Actions build/test workflow has been triggered but no successful result has yet been confirmed.
- Gradle wrapper scripts/JAR are not committed; CI installs Gradle 9.6.0 directly.
- No physical-device installation, biometric lifecycle, encrypted database restore, native model inference, thermal or memory testing has been completed.
- No Qwen/MLC/llama.cpp runtime adapters or live exchange order execution have been integrated yet.
- The current backtest module performs validated chronological signal replay; it is not yet a full fill/fees/slippage portfolio simulator.

## Safety
Live trading is not implemented. Risk defaults to disabled. AI remains advisory-only. The current code is a substantial foundation, not a production-ready trading release.
