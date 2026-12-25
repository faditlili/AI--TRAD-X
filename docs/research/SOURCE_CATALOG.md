# Public-source integration catalog

Last reviewed: 2026-12-25

This catalog distinguishes inspected public projects from dependencies actually integrated into AI-TRAD-X. A repository is not considered integrated until its dependency or source is present, compatibility is established, license obligations are met, and tests exercise the adapter.

## Candidate register

| Project | Intended capability | License / compatibility evidence | Decision | Status |
|---|---|---|---|---|
| [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) | Android on-device LLM inference; Kotlin API; CPU/GPU | Apache-2.0; upstream currently documents stable Kotlin API and broad Qwen/Llama/Gemma support | Primary candidate for a first native inference adapter; pin a release and verify minSdk, ABI, NDK, GPU delegate and model packaging before adding | Evaluated, not integrated |
| [ta4j](https://github.com/ta4j/ta4j) | JVM indicators, strategy rules, backtesting and execution assumptions | Upstream README for 0.31.1 states Java 25+; current project toolchain is JDK 17 | Do not add latest release to the Android/JDK17 build. Evaluate a compatible pinned release or isolate it in a JDK25 research service; preserve native Kotlin domain contracts | Evaluated, not integrated |
| [EdgeDroidSdk](https://github.com/sgaikar1/EdgeDroidSdk) | Pluggable Android inference runtime abstraction | Upstream README claims MIT and minSdk 26; independent compatibility and maintenance audit still required | Compare its runtime SPI with the existing model-runtime contracts; do not duplicate the orchestration layer blindly | Preliminary review |
| [OpenWeights](https://github.com/ExperimentalMachines/openweights) | Android reference implementation for local GGUF inference | Upstream describes llama.cpp / ExecuTorch; build instructions currently cite JDK 21, API 37 and arm64-v8a | Use as an implementation reference, not an app dependency; ABI and toolchain differ from current CI | Preliminary review |
| [LEAN](https://github.com/QuantConnect/Lean) | Full research/backtesting/live algorithm engine | .NET/C# ecosystem; not a native Kotlin/Android library | Reference architecture for event-driven simulation and multi-asset portfolio accounting; do not embed in Android app | Architecture reference |

| [OpenGamma Strata](https://github.com/tradingtechnologies/Strata) | Pricing, market conventions, scenario valuation and market-risk analytics | Apache-2.0; Java 8+; broad module and dependency surface | Strong JVM research candidate for selected analytics modules; isolate from Android UI and evaluate dependency size before integration | Evaluated, not integrated |
| [finmath-lib](https://github.com/finmath/finmath-lib) | Mathematical finance, stochastic models, Monte Carlo, optimization and numerical methods | Apache-2.0; Java 11 and Java 8 variants; Kotlin examples are emerging | Candidate for a separate quantitative mathematics adapter; inspect dependency graph and Android runtime cost | Evaluated, not integrated |
| [OlliteRT](https://github.com/NightMean/OlliteRT) | Local Android inference exposed as an OpenAI-compatible API | Apache-2.0; built on LiteRT-LM; repository is an application/reference, not a drop-in SDK | Reference for local endpoint compatibility, model import and on-device benchmarking; do not embed its whole app | Evaluated, not integrated |
| [LiteRT Android samples](https://github.com/google-ai-edge/litert-samples) | Official Kotlin inference integration patterns, model delivery, streaming and Compose/ViewModel lifecycle | Google-maintained examples; inspect per-directory license and exact API/version before copying | Preferred implementation reference for a native LiteRT-LM adapter and Play on-device model delivery | Evaluated, not integrated |

## Integration gates

1. Confirm repository ownership, activity, tagged release and security policy.
2. Read the exact license file and transitive dependency licenses; record notices and source obligations.
3. Pin immutable release/tag or commit; do not consume floating branches in production.
4. Verify Android minSdk/compileSdk, Kotlin/JDK/AGP, NDK, ABI, page-size alignment and binary size.
5. Define a narrow adapter behind AI-TRAD-X interfaces; keep domain models independent of vendor APIs.
6. Add deterministic unit, instrumentation, parity and failure-path tests.
7. Benchmark cold start, token throughput, peak RSS, thermal impact, battery and sustained inference on physical devices.
8. Record provenance, checksums, model license and redistribution restrictions for every model artifact.
9. Promote a candidate only after CI and device validation. Otherwise retain it as an isolated optional module or reject it with a reason.

## Current implementation boundary

- AI-TRAD-X has model-runtime contracts, artifact verification and memory arbitration, but no production native local inference adapter yet.
- AI-TRAD-X has Kotlin indicator and strategy foundations. The current backtest replay is not a complete multi-asset broker or order-book simulator.
- The new portfolio simulator is deliberately limited to long-only spot, one symbol, market fills at the next candle open, proportional fees and adverse slippage. It is a research baseline, not a broker emulator.
