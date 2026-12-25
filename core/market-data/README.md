# Market data module

Owns normalized market observations, source provenance, candle validation and sequence integrity. Adapters must preserve exchange timestamps and closed-candle flags. No adapter may silently synthesize missing candles.
