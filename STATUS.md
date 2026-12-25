# Repository status

## Verified repository contents
- 321 tracked files at the last recorded tree count.
- Independent Android-first repository with a multi-module Gradle structure.
- Modules cover app, common, market data, quant, risk, trading, AI, storage, security, device, strategy, backtesting, model runtime and provider gateway.

## Implemented foundations
- Compose-first Material 3 adaptive navigation and dedicated app screens.
- Android device telemetry and callback-based connectivity observation.
- Android Keystore-wrapped database key, SQLCipher and Room persistence foundations.
- Biometric-gated AES-GCM vault for protected secrets.
- Binance public REST klines and read-only WebSocket kline client.
- Candle integrity checks, indicators, strategy/risk foundations, paper accounting and chronological replay.
- GitHub Actions build workflow, CodeQL workflow, secret scanning and Dependabot configuration.

## Build configuration
- Kotlin 2.5.0, AGP 9.4.0, Gradle 9.6.0, JDK 17.
- compileSdk 36 and targetSdk 36.
- CI installs Android platform 36 and Build Tools 36.0.0.
- Compose BOM 2026.09.00, Room 3.0.3, SQLCipher Android 4.22.0 and OkHttp 5.5.1.

## CI findings and current remediation
- The repository uses Git SHA-256 object format. Workflows initialize SHA-256 Git explicitly because the default checkout path used SHA-1 and cannot fetch this repository.
- Run 51859672341 failed before Gradle tasks because `platforms;android-37` is not published in the runner SDK repository. The app and Android CI workflow have now been returned to API 36, which was successfully installed by the CodeQL workflow on the same runner.
- Run 51859672356 used CodeQL bundle 2.27.7 and failed during Kotlin compilation: that bundle reports support only for Kotlin versions below 2.4.30, while this project uses Kotlin 2.5.0. This remains a known CodeQL compatibility blocker; Kotlin has not been downgraded to conceal it.
- Secret scan succeeded on commit e6f1c1c.
- The latest Android CI change now uploads the debug APK as a 14-day GitHub Actions artifact, but the artifact is not verified until a complete successful run produces it.

## Not yet verified
- The latest Android build/test workflow has not yet completed successfully.
- No physical-device installation, biometric lifecycle, encrypted database restore, native model inference, thermal or memory testing has been completed.
- No Qwen/MLC/llama.cpp runtime adapters or live exchange order execution have been integrated.
- Backtesting currently provides chronological signal replay, not a complete portfolio fill/fees/slippage simulator.

## Safety
Live trading is not implemented. Risk defaults to disabled. AI remains advisory-only. This is an engineering foundation, not a production-ready trading release.
