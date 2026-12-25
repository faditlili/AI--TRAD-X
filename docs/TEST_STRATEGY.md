# Test strategy

- Unit tests: candle validation, indicator mathematics, risk boundaries, accounting and state machines.
- Property tests: numeric invariants, ordering, duplicate handling and serialization round trips.
- Integration tests: database migrations, backup/restore, REST backfill and WebSocket reconnect.
- Android instrumentation: biometric flows, notifications, widgets, lifecycle and permission behavior.
- Device tests: memory pressure, thermal throttling, low battery, process death, airplane mode and Wi-Fi/cellular handover.
- Security tests: tampered backups, invalidated keys, secret redaction, TLS validation and exported-component review.

Tests must be deterministic and use synthetic fixtures. Historical market data must retain provenance and should not be used as a golden result without integrity review.
