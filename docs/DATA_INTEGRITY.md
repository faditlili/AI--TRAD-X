# Market data integrity

Candles retain symbol, interval, timestamps, OHLCV, closed status and source provenance. Validate finite positive prices, high/low consistency, non-negative volume and time ranges.

Detect duplicates, ordering errors, gaps and open candles. A gap is a data-quality event, not a value to interpolate. Recovery queries an authoritative provider, validates returned data and records provenance. If recovery is unavailable, dependent calculations remain explicitly incomplete.
