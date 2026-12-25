# Numeric precision and accounting policy

Status: first implementation in the research simulator; not yet a production execution guarantee.

## Non-negotiable rules

1. Never use binary floating-point arithmetic for money, fees, notionals, quantities, PnL, cash balances or risk limits.
2. Parse exchange decimal strings directly into `java.math.BigDecimal`. Never construct a BigDecimal with `BigDecimal(double)`.
3. Keep original wire decimal strings on market candles. Double values are compatibility projections for charting and legacy indicators only.
4. Use exact BigDecimal addition, subtraction and multiplication for accounting.
5. Every non-terminating division must state its scale and rounding mode explicitly. Current percentage ratios use 34 decimal places with HALF_EVEN; asset quantity is rounded DOWN to configured base precision to prevent overspending.
6. Validate all inputs for finiteness, sign, supported range, precision and OHLC consistency before they enter a calculation.
7. Preserve exact values in result objects. Convert to Double only at UI/legacy boundaries and reject non-finite projections.
8. Never silently fill missing data, infer precision, or treat a rounded display value as the accounting source.

## Implemented

- Binance kline mapping now parses original open/high/low/close/volume strings as BigDecimal, preserves them on Candle, and rejects invalid or excessive precision.
- Candle validation checks the exact decimal OHLC relationship when the complete original decimal tuple is available.
- Portfolio simulation uses BigDecimal for execution prices, quantities, cash, notionals, fees, PnL, equity snapshots, returns and drawdown.
- Exact trade records, fees, final equity, return, drawdown and open-position values are retained alongside Double compatibility projections.
- Quantity division uses explicit configured scale and RoundingMode.DOWN. Entry affordability is checked with exact decimal comparisons.
- Tests cover high-precision source values, exact accounting, quantity truncation, fees, slippage and drawdown.

## Known limitations that must be closed before production execution

- The Candle model still has Double compatibility fields. Binance preserves the source decimal strings, but every other market-data adapter must be audited and upgraded to preserve raw decimal values too.
- Quantity precision is currently a configured decimal scale, not yet the exchange's per-symbol LOT_SIZE stepSize. Price tickSize, minQty, minNotional, market-lot filters and dynamic exchange metadata must be enforced before any real order integration.
- Fees are modeled as a single proportional rate. Maker/taker tiers, fee-asset conversion, rebates, tax and exchange-specific rounding are not modeled.
- The simulator is long-only, single-symbol spot and uses next-candle-open market fills with deterministic slippage. It does not model order-book depth, partial fills, latency, funding, borrow, liquidation or market impact.
- Statistical outputs are estimates. Decimal arithmetic prevents avoidable numeric representation errors; it cannot remove uncertainty in market data, assumptions, execution models or statistical inference.

## Release gate

No live order path may consume this simulator as an execution authority. Before any production-trading capability is considered, require exchange metadata snapshots, symbol-filter tests, independent accounting reconciliation, property-based tests, replay determinism, adversarial boundary tests, and paper-trading parity against exchange fills.
