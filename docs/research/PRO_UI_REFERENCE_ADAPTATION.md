# AI-QUANT-X PRO interface study — adaptation plan for AI-TRAD-X

Reference: https://github.com/faditlili/AI-QUANT-X (main)

Target: AI-TRAD-X Android / Jetpack Compose, branch `hardening/phase-1`.

## What the reference PRO interface contributes

The reference is a mobile-first Arabic RTL dashboard with a compact information hierarchy:

- A top identity/header area, connection and paper-mode status strip, and quick navigation.
- Large numeric tiles for high-priority portfolio and system values.
- A market overview with equity curve, market breadth, regime compass, and top movers.
- Risk visualization using exposure meters, drawdown thresholds, and risk heat.
- Signal cards that expose the decision, reason, strategy, regime, and related position.
- Market detail with timeframe selection, candle charts, EMA trend, ATR-derived volatility, volume, and stale-data labels.
- A history/analytics area with equity, fees, funding, win rate, and trade outcomes.
- A system-health area with storage/model/strategy status, scan coverage, stale symbols, and strategy health.
- Arabic/English text, tabular numeric formatting, touch-sized controls, reduced-motion handling, and clear empty/error states.

## Indicator inventory and source mapping

| PRO indicator | Meaning | Candidate source in AI-QUANT-X | AI-TRAD-X integration rule |
|---|---|---|---|
| Market regime | Bullish / bearish / sideways / transitional / disorderly | `market_regime.py` | Recompute from closed, quality-approved candles; show evidence and uncertainty. |
| Volatility state | Expansion / compression / high / low / normal | `market_regime.py`, `volatility_engine.py` | Show the state plus ATR/realized-volatility context; never infer direction from volume alone. |
| RSI | Momentum oscillator | `indicators.py` | Display period and timeframe; label insufficient history. |
| EMA 9/21/50 | Short/medium/long trend structure | `indicators.py` | Show alignment and timeframe, not a standalone buy/sell claim. |
| ADX / +DI / -DI | Trend strength and directional pressure | `indicators.py` | Display ADX separately from direction; expose DI relationship. |
| ATR / ATR percentile | Absolute and relative volatility | `indicators.py`, `volatility_engine.py` | Include units and lookback; use only validated candles. |
| Volume ratio / abnormal volume | Current volume relative to baseline | `indicators.py`, `volatility_engine.py` | Abnormal volume is direction-neutral unless price structure confirms direction. |
| Market breadth | Advancers, decliners, unchanged and breadth % | `market_intelligence.py` | Preserve sample size and source scope; mark unknown when sample is insufficient. |
| Heatmap / gainers / losers | Cross-sectional leaders and laggards | `market_intelligence.py` | Use bounded, valid symbol snapshots; timestamp the result. |
| Scan coverage | Analyzed universe %, failures, stale symbols, ETA | `coverage_tracker.py` | Distinguish current-cycle progress from last completed cycle. |
| Data quality / freshness | Valid, partial, stale, invalid or missing candles | `data_quality.py`, market-data quality gates | Put stale/incomplete status beside the price/chart, not in a hidden diagnostics page. |
| Risk heat / open risk | Open risk vs portfolio cap, remaining budget | `risk_manager.py`, `accounting.py` | Derive from the same risk ledger used by execution; do not duplicate calculations in UI. |
| Daily loss / drawdown / protection | Loss limits and pause/kill state | `risk_manager.py`, database protections | Show threshold, current value, and reason; fail closed when unavailable. |
| Strategy health | Healthy / paused / decay flags | `brain.py`, strategy health modules | Show why a strategy is paused and last evaluation time. |
| Equity / fees / funding / win rate | Portfolio performance | portfolio/history endpoints and accounting | Keep realized/unrealized values distinct; reconcile with ledger. |
| Model status | Installed / valid / loaded / inference-ready | model-runtime + device modules | Never equate model files found with successful inference. |
| Device health | Memory, thermal, battery, network | Android device module | Use platform measurements with timestamps and permission-aware fallbacks. |

## Applied in this commit

- Added `ProVitalIndicatorsCard`, a compact 2×2 PRO-style market-pulse panel.
- Added four explicit data slots: market regime, breadth, volatility, and feed coverage.
- Missing values render as an em dash and explanatory text. The card does not fabricate values.
- Added an explicit `NO VERIFIED FEED` state on the current dashboard because the Android app does not yet wire the reference server's live endpoints into its Compose screen.
- Preserved the existing Lime Neon Glass visual tokens and paper/live safety boundary.

## Not yet integrated (must not be represented as complete)

- No live feed binding to the Android dashboard in this change.
- No chart interaction/timeframe toolbar or multi-symbol watchlist yet.
- No actual RSI/EMA/ADX/ATR calculations were added to the Android runtime.
- No equity, PnL, win-rate, fee or funding widgets were connected.
- No scan-coverage, stale-symbol or model-inference telemetry was connected.
- No live trading was enabled.

## Implementation order

1. Introduce a typed dashboard snapshot from the existing market-data, risk, device and model-runtime modules.
2. Bind the market-pulse card to validated closed-candle and ticker snapshots, including timestamps and quality state.
3. Add an interactive candle/volume chart with timeframe and symbol selection.
4. Add portfolio performance and risk cards from the authoritative accounting/risk services.
5. Add signal explanations and strategy health with reason codes.
6. Add model/device telemetry only when the underlying runtime reports verified states.
7. Add Arabic/English localization, accessibility semantics, compact-phone and tablet layout tests.

The reference repository is a separate Python/web product. Its UI code and server endpoints are not drop-in Android components; this adaptation reuses its information architecture and indicator semantics, not its runtime assumptions.
