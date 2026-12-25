# Observability

Telemetry must be local-first and privacy-preserving. Prefer structured local diagnostics with bounded retention. Never log API keys, authorization headers, biometric data, private prompts, full account identifiers or sensitive trading payloads.

Record operational events such as data-feed state transitions, model load/unload duration, resource-budget decisions, backfill outcomes, risk rejections and restore validation. Export is user initiated and sanitized. Remote telemetry, if ever added, must be opt-in and documented.
