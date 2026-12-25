# Architecture

The Android process owns UI, lifecycle, local persistence, market-data sessions and model lifecycle. Domain modules are Kotlin/JVM-first and testable without Android instrumentation.

Dependency direction: UI -> application services -> domain contracts. Trading orchestration may depend on market, quant and risk contracts. Risk never depends on AI. AI consumes read-only snapshots. Storage implements persistence contracts.

Network and model failures are typed failures. No subsystem silently converts missing market data into valid data. Risk evaluation fails closed. Use lifecycle-aware coroutines for foreground work; WorkManager is for durable deferrable work, not perpetual WebSockets.
