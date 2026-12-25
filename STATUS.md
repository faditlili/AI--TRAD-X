# Repository status

## Verified repository contents
- 496 entries in the current recursive Git tree (including directories and files).
- Android-first, multi-module Gradle project with app, common, market data, quant, risk, trading, AI, storage, security, device, strategy, backtest, model runtime and provider gateway modules.

## Implemented foundations (not all production-validated)
- Jetpack Compose / Material 3 screens and Android home-screen widget.
- Android device telemetry and connectivity observation.
- Android Keystore-wrapped database key, SQLCipher and Room persistence foundations.
- Biometric-gated AES-GCM vault for protected secrets.
- Binance public REST klines and read-only WebSocket kline client.
- Candle integrity checks, indicator/strategy/risk foundations, paper accounting and chronological replay.
- AI advisory contracts, provider routing and model-runtime interfaces; native local inference adapters are not yet integrated.
- GitHub Actions build workflow, CodeQL workflow, secret scanning and Dependabot configuration.

## Build configuration
- Kotlin 2.5.0, AGP 9.4.0, Gradle 9.6.0, JDK 17.
- compileSdk 37 (Android SDK package `platforms;android-37.0`); targetSdk 36; minSdk 26.
- CI installs Android platform 37.0 and Build Tools 37.0.0.
- Compose BOM 2026.09.00, Room 3.0.3, SQLCipher Android 4.22.0 and OkHttp 5.5.1.

## CI findings and remediation
- The repository uses Git SHA-256 object format; workflows initialize SHA-256 Git explicitly.
- The previous API 36 run installed SDK components successfully but failed because AndroidX Compose 1.12.1 and related dependencies require compileSdk 37 or later. The app was corrected to compileSdk 37 and CI now requests the actual SDK package identifier `platforms;android-37.0` (API 37 package names carry a minor suffix).
- The latest failed CodeQL run used bundle 2.27.7 and could not extract Kotlin 2.5.0; it reports support only below Kotlin 2.4.30. This remains a transparent tooling-compatibility blocker. Kotlin was not downgraded and CodeQL was not marked successful artificially.
- Secret scan succeeded on commit b29574b.
- CI uploads the debug APK as a 14-day artifact only after tests and assemble succeed. No artifact is verified yet.

## Not yet verified
- The API 37.0 build/test workflow has not yet completed successfully.
- No physical-device installation, biometric lifecycle, encrypted database restore, native model inference, thermal or memory testing has been completed.
- No Qwen/MLC/llama.cpp runtime adapters or live exchange order execution have been integrated.
- Backtesting is not yet a full portfolio fill/fees/slippage simulator.

## Safety
Live trading is not implemented. AI remains advisory-only. This is an engineering foundation, not a production-ready trading release.
