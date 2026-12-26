# Quant research additions

## Cross-asset risk analytics
- Timestamp-aligned close-to-close returns; missing bars are never forward-filled.
- Pairwise Pearson correlation, beta to an explicit benchmark, and annualized sample volatility.
- Null metrics when coverage is below the configured minimum or variance is zero.
- Strictly increasing timestamps and positive finite closes are required.
- Annualization is caller-supplied and must match the selected bar interval.

## Backtest robustness diagnostics
- Deterministic bootstrap confidence interval for mean per-period return.
- Probabilistic Sharpe Ratio using sample skewness and kurtosis against an explicit benchmark Sharpe.
- Finite-return validation; undefined cases return null rather than fabricated probabilities.
- Apply to untouched out-of-sample returns. PSR alone does not correct all forms of multiple testing.

These are core research primitives, not order execution or profitability claims. The app must pass persisted timestamped histories and display coverage/annualization assumptions before presenting portfolio-level conclusions.
