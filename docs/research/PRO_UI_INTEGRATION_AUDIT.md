# PRO interface and vital-indicator integration audit

Audit target: AI-TRAD-X, branch `hardening/phase-1`.
Reference: https://github.com/faditlili/AI-QUANT-X
Audit focus: correctness of visible states, indicator prerequisites, integration boundaries, and UI copy.

## Verified status at audit start

- Android CI on the prior head built the debug APK and ran JVM tests successfully.
- Secret scanning succeeded.
- CodeQL failed with `no-source-code-seen-during-build`. The workflow explicitly disables Kotlin extraction because the current CodeQL extractor/compiler combination does not support the repository's Kotlin 2.5.0 build. The repository has no Java source files to analyze instead. This is a real coverage gap, not a clean security result.
- The Compose dashboard is not connected to a market-data ViewModel/repository. The market-pulse card currently receives null values and must display unavailable states.
- Markets, portfolio and AI Studio screens are not yet backed by live provider, ledger or model-runtime snapshots.

## Corrections made in this audit

1. Removed nested metric cards from inside the market-pulse glass card. The four indicators now use a consistent, lighter two-column hierarchy.
2. Removed duplicated battery text from Settings.
3. Corrected the device thermal label to say it is a snapshot; the screen does not continuously sample thermal state.
4. Removed the redundant dashboard safety paragraph; the protection banner already communicates the live-execution lock.
5. Corrected portfolio empty-state wording. An unconnected ledger cannot truthfully claim there are zero open positions.
6. Corrected the biometric status wording. The current database wrapping key is created with user authentication disabled; the UI must not claim that strong biometrics are required or enforced.
7. Made the candlestick chart refuse invalid candle input and show an explicit empty/error state rather than attempting to draw invalid values.
8. Hardened market-regime classification: all closed candles must pass CandleValidator, use one symbol and timeframe, have the expected candle duration, be strictly ordered, and form a contiguous series. Invalid, mixed, duplicated, missing or irregular input now returns UNCLASSIFIED.

## PRO indicator mapping and integration status

| Indicator / panel | Reference semantics | AI-TRAD-X implementation | UI integration |
|---|---|---|---|
| RSI | Wilder momentum oscillator | `RelativeStrengthIndex` | Not connected |
| EMA fast/medium/slow | Trend structure | `ExponentialMovingAverage` | Not connected |
| ADX / directional movement | Trend strength and direction | `AverageDirectionalIndex` | Used by regime classifier |
| ATR / ATR percent | Absolute / relative volatility | `AverageTrueRange` | Used by regime classifier |
| Bollinger bands | Volatility envelope | `BollingerBands` | Not connected |
| Rolling volatility | Return dispersion | `RollingVolatility` | Not connected |
| Market regime | Trend / range / volatility | `MarketRegimeClassifier` | Not connected to dashboard |
| Market breadth | Advancers / decliners / unchanged | No connected Android ticker aggregation | Not implemented in Android UI |
| Heatmap / movers | Cross-sectional 24h performance | Reference has ticker summarization; Android equivalent not connected | Not connected |
| Feed coverage | Completed/failed/stale symbol scan | Candle coverage primitive exists; no scanner snapshot bound to UI | Not connected |
| Data freshness | Current / stale / partial / invalid | Market-data quality primitives exist | Not connected to UI |
| Risk exposure / drawdown | Ledger-backed risk | Risk modules exist | Not connected to UI |
| Equity / fees / funding / win rate | Reconciled paper ledger | Accounting/backtest primitives exist | Not connected to UI |
| Model readiness | Verified load and inference state | Model-runtime abstractions exist | Not connected to UI |
| Device telemetry | OS memory, thermal, battery, network | Android snapshot + connectivity observer | Settings only; device snapshot is captured once on screen composition |

## Reference semantics preserved

- Regime classification requires adequate, validated closed-candle history; insufficient evidence is not a neutral signal.
- High volume is not directional evidence by itself.
- Breadth must include sample size and scope; fewer than five valid symbols is unknown in the reference implementation.
- Coverage must distinguish attempted, successfully analyzed, stale, failed and deferred symbols.
- Risk values must come from the authoritative risk/accounting service.
- Portfolio metrics must distinguish realized and unrealized PnL and reconcile with the ledger.
- Model files present on disk are not equivalent to a loaded model or a successful inference runtime.

## Remaining blockers before claiming full PRO integration

1. Add a typed dashboard snapshot sourced from validated market-data, risk, ledger, device and model-runtime services.
2. Add an Android ticker aggregation service for breadth, movers and heatmap with sample count, market scope and timestamp.
3. Bind RSI, EMA, ADX, ATR and regime values to a selected symbol/timeframe and display lookback, units, candle count and freshness.
4. Add chart timeframe/symbol controls, volume bars and explicit stale/partial/invalid states.
5. Connect portfolio cards to the same exact accounting ledger used by paper execution.
6. Connect model status to verified artifact, memory reservation, load and inference events.
7. Implement biometric authentication for the database key before claiming biometric enforcement. The current Android Keystore wrapping key does not require user authentication.
8. Restore Kotlin static analysis when the CodeQL extractor supports the configured Kotlin compiler; do not treat the current CodeQL failure as a pass.
9. Add Arabic/English resource localization and Compose UI tests for compact phones, RTL, accessibility and large text.

## Scope

This audit does not enable live execution, does not invent sample market values, and does not claim a full PRO clone. It records the confirmed state of the Android implementation and the work still required to connect every displayed metric to an authoritative source.
