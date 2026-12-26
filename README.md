# AI-TRAD-X

Android-first, local-first quantitative trading and market intelligence platform.

> Status: foundation in progress. This repository is not yet a production trading application. No live order execution is enabled.

## Product principles

1. **Phone-first runtime** — core computation, persistence, model orchestration and controls run on Android.
2. **No mandatory cloud server** — external connectivity is limited to market-data sources and optional AI providers.
3. **Deterministic risk boundary** — AI components are advisory-only and cannot place orders, mutate risk limits, alter accounting or bypass safety gates.
4. **Data provenance** — every market observation retains source and time metadata.
5. **No silent candle repair** — missing intervals are detected and explicitly recovered from an authoritative source; synthetic candles are never silently inserted.
6. **Test before trust** — build, unit, integration, device, lifecycle, thermal and recovery evidence is required before release claims.

## Planned modules

- `:app` — Android application, navigation, lifecycle and user-facing controls.
- `:core:common` — shared result types, clocks, identifiers and validation.
- `:core:market-data` — REST/WebSocket contracts, candle models and integrity checks.
- `:core:quant` — indicators, strategy contracts and deterministic calculations.
- `:core:risk` — risk policy, exposure limits and fail-closed gate.
- `:core:trading` — paper-trading state machine and accounting contracts.
- `:core:backtest` — historical simulation with fees and slippage.
- `:core:ai` — advisory contracts and model-independent orchestration.
- `:core:model-runtime` — local model lifecycle and resource arbitration.
- `:core:provider-gateway` — optional remote provider adapters and resilience.
- `:core:storage` — persistence, audit and backup contracts.
- `:core:security` — secret references, unlock policy and secure-storage contracts.
- `:core:device` — device telemetry and resource-budget contracts.
- `:core:strategy` — deterministic strategy evaluation.
- `:core:backtest` — chronological replay and performance metrics.
- `:core:model-runtime` — model verification, lifecycle and memory arbitration.
- `:core:provider-gateway` — optional remote provider routing, quotas and circuit breaking.
- `:core:security` — key management and secret-handling boundaries.
- `:core:device` — Android network, memory and thermal observations.

## Safety model

The trading decision path is deliberately separated from AI:

```text
Market Data -> Validation -> Quant/Strategy -> Risk Gate -> Paper Execution
                                  ^
                                  |
                           AI Advisory only
```

AI output is untrusted input. It may explain, summarize or annotate a signal, but it is not an authority. Risk policy is deterministic, versioned and independently tested. The initial default is **trading disabled**.

## Engineering workflow

- Keep the pure Kotlin core independent from Android APIs wherever practical.
- Add dependencies only after license, maintenance, Android/toolchain compatibility and test review.
- Prefer interfaces at provider and native-runtime boundaries.
- Keep native model assets out of Git unless redistribution rights and repository size are explicitly reviewed.
- Never commit API keys, exchange secrets, signing keys, personal data or model weights.
- Use feature branches and small, reviewable commits.
- Record what is implemented, what is stubbed, and what has actually been tested.

## Build status

The project is under active hardening on `hardening/phase-1`. CI and device validation are still required before any release/build claim. The encrypted Room database includes a versioned provider-quota reservation ledger; see [provider gateway](core/provider-gateway/README.md). No live trading is enabled.

## Android experience

The UI is Compose-first with Material 3 adaptive navigation, edge-to-edge rendering, system dynamic color, dedicated dashboard/markets/portfolio/AI/security screens, and a read-only home-screen widget. The local database uses Room 3 with SQLCipher page encryption; its random database key is wrapped by Android Keystore and stored under noBackupFilesDir. Public Binance market data has HTTPS REST and read-only WebSocket adapters. Security and native-device integration are first-class modules. See [Android experience](docs/ANDROID_EXPERIENCE.md), [device integration](docs/DEVICE_INTEGRATION.md), and [UI/security acceptance](docs/UI_SECURITY_ACCEPTANCE.md).

## Documentation

- [Encrypted storage](docs/ENCRYPTED_STORAGE.md)
- [Database lifecycle](docs/DATABASE_LIFECYCLE.md)
- [Binance connectivity](docs/BINANCE_CONNECTIVITY.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Security model](docs/SECURITY_MODEL.md)
- [Data integrity](docs/DATA_INTEGRITY.md)
- [Risk boundary](docs/RISK_BOUNDARY.md)
- [Open-source evaluation](docs/OPEN_SOURCE_EVALUATION.md)
- [Development roadmap](docs/ROADMAP.md)
- [Repository status](STATUS.md)

## License

No license is granted until a repository-level license decision is made and documented. Third-party components retain their own licenses.
