# Market data pipeline

The pipeline separates transport, parsing, normalization, validation, persistence and strategy consumption. WebSocket events are not assumed complete or ordered. Exchange candle close flags are preserved; close-based strategies consume closed candles only.

On reconnect, resume from the persisted checkpoint and request bounded REST backfill windows. Validate every returned candle and compare timestamps before committing. Keep rejected records and source metadata in diagnostics without allowing malformed payloads into indicators.
