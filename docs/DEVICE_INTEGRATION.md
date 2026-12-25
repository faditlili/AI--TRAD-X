# Device integration contract

AI-TRAD-X is local-first. Platform observations guide scheduling and UI but are not exact guarantees.

## Signals
Capture available memory, total memory, thermal status, battery percentage/charging state and active network transports through Android adapters. Use ConnectivityManager NetworkCallback and validated-internet capability rather than polling.

## Runtime policy
Reserve memory for Android and the UI. Apply per-model budgets, one heavyweight inference session by default, explicit unload, cancellation and thermal backoff. Reduce context length or switch to a smaller model before risking process death. Pause nonessential inference at severe thermal levels.

## Network policy
Handle network handover, captive portals, unvalidated connectivity, DNS failure, timeouts and WebSocket reconnect. Do not equate an active Wi-Fi/cellular transport with validated internet. Persist ingestion cursors before reconnecting.

## Background policy
Use WorkManager for bounded, deferrable sync and maintenance. A live stream may run only as a user-visible session under applicable foreground-service rules. Android may stop work; design recovery rather than promising perpetual execution.

## Android 17 readiness
Before targeting API 37, test adaptive/resizable layouts, native library loading restrictions, certificate transparency behavior and local-network permission behavior. If direct NPU access is used, declare the required NPU feature as specified by Android. Do not request broad local-network access unless a concrete local-device feature requires it.

Android AppFunctions may eventually expose narrowly scoped, user-approved, read-only app capabilities to system agents. Treat this as a future integration until the API and policy requirements are stable; never expose order placement, credential access or risk-policy mutation as an agent function.
