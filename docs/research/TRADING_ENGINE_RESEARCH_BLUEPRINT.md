# AI-TRAD-X — Trading Engine Research Blueprint

## Design objective

Build a researchable, deterministic decision-support and paper-trading system. No model score is a promise of profit and no backtest authorizes live execution.

## Evidence-informed principles

1. **Trend and momentum are candidate effects, not guarantees.** Time-series momentum has been documented across futures and forwards, but it must be re-tested on the actual instruments, timeframe, fees and liquidity used by this application. See Moskowitz, Ooi & Pedersen (2012): https://doi.org/10.1016/j.jfineco.2011.11.003 and Hurst, Ooi & Pedersen (2017): https://doi.org/10.3905/jpm.2017.44.1.015
2. **Technical-rule selection is vulnerable to false discoveries and costs.** Out-of-sample results can deteriorate sharply and modest transaction costs can erase apparent edge. See Bajgrowicz & Scaillet (2012): https://doi.org/10.1016/j.jfineco.2012.06.001 and Fang, Jacobsen & Qin (2014): https://doi.org/10.1016/j.rfe.2013.05.004
3. **Control strategy selection bias.** Use Probability of Backtest Overfitting / combinatorially symmetric cross-validation and Deflated Sharpe Ratio when many variants are tested. Sources: https://papers.ssrn.com/sol3/papers.cfm?abstract_id=2326253 and https://papers.ssrn.com/sol3/papers.cfm?abstract_id=2460551
4. **Use chronological walk-forward evaluation.** Do not randomly shuffle time-series samples. Keep a final untouched holdout and roll training/validation windows forward. Background: https://pmc.ncbi.nlm.nih.gov/articles/PMC9245389/
5. **Exchange constraints are part of execution correctness.** Fetch current exchangeInfo and enforce PRICE_FILTER, LOT_SIZE, MARKET_LOT_SIZE, MIN_NOTIONAL/NOTIONAL, and relevant percent-price/order-count filters. Never assume a universal decimal scale. Official docs: https://developers.binance.com/docs/binance-spot-api-docs/filters and https://developers.binance.com/docs/binance-spot-api-docs/rest-api/general-endpoints#exchange-information

## Engine layers

- Data integrity: closed candles only, monotonic timestamps, no gaps silently bridged, duplicate detection, stale-feed circuit breaker, source provenance.
- Regime classification: trend-up / trend-down / range / high-volatility / illiquid / unknown. Unknown must mean no new entry.
- Signal generation: trend continuation, breakout, pullback, mean reversion only in suitable regimes, volume/flow confirmation and multi-timeframe alignment.
- Confluence: weighted agreement is a score, not a probability. Calibrate probability only with out-of-sample reliability curves and proper scoring rules.
- Entry: closed-bar confirmation, spread/liquidity limits, market impact estimate, slippage budget and cooldown / duplicate-signal suppression.
- Stop placement: structural invalidation plus ATR volatility distance, exchange tick rounding, gap/slippage stress. Stops never move farther from the market to increase risk.
- Exits: staged targets, partial fills, break-even only after costs and sufficient favorable movement, ATR/structure trailing, time stop, regime invalidation and emergency exit.
- Sizing: risk budget divided by per-unit stop loss plus round-trip fees and slippage; cap by exposure, liquidity, portfolio correlation and exchange filters.
- Portfolio risk: per-trade and aggregate open risk, daily/weekly loss limits, drawdown circuit breaker, concentration/correlation, leverage and liquidation distance.
- Execution simulation: bid/ask spread, order-book depth, maker/taker fees, partial fills, latency, rejected orders, funding/borrow where applicable, gaps and adverse selection.
- Auditability: immutable decision snapshots, strategy/data versions, exact decimal accounting, reproducible replay and reason codes.

## Mandatory validation gates before any live execution

- Unit/property tests for order filters, rounding, stop monotonicity, sizing and accounting.
- Historical replay with no look-ahead; intrabar ambiguity resolved conservatively.
- Walk-forward tests across multiple market regimes and untouched holdout.
- Fees, spread, slippage, market impact, funding/borrow and rejected/partial fills included.
- PBO / DSR or equivalent selection-bias controls for broad parameter search.
- Paper trading in real-time for a sustained observation period with drift monitoring.
- Operational safety: explicit user opt-in, exchange key least privilege, withdrawal disabled, key isolation, kill switch and manual pause.
- Live trading remains disabled until all gates pass and a separate explicit authorization is provided.

## Current implementation notes

This repository now includes initial decimal multi-target protection, break-even/trailing-stop state transitions, gap-aware stop fill handling, stale-signal gating, position-aware spot-vs-short semantics, weighted rule confluence with a trend-regime gate, and fee/slippage-aware risk sizing. These are foundations, not yet a complete backtester or validated trading edge.
