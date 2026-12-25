# Paper trading and accounting

Paper fills must model limit-price conditions, fees and slippage. Positions, fills, ledger entries and cash flows are immutable records. PnL distinguishes long and short exposure and separates gross from net after fees and funding.

Paper execution is not evidence that live exchange execution is safe. Live order adapters are out of scope until idempotency, reconciliation, exchange filters, partial fills, rate limits, cancel/replace and independent kill-switch behavior are designed and tested.
