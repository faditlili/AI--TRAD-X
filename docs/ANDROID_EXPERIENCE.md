# Android experience and native integration

## UI baseline

Use Jetpack Compose as the primary UI toolkit. Use Material 3 components and the stable Compose BOM (currently documented by Android as 2026.09.00 at the time this plan was written). Keep Compose compiler plugin aligned with the Kotlin plugin. Do not adopt alpha UI dependencies for production without a documented exception.

Use edge-to-edge layouts with correct system-bar and IME insets. Respect dynamic color, light/dark theme, font scaling, contrast, TalkBack semantics, touch target sizing and reduced-motion preferences. Use Material 3 Adaptive window size classes and navigation suite to adapt between bottom navigation, navigation rail and multi-pane layouts. Preserve state across resize, rotation and fold/unfold.

Navigation 3 is the preferred candidate for Compose-native navigation; keep route state restorable and deep links validated.

## App surfaces

- Main dashboard: system health, market connection, model state and risk status.
- Markets: watchlists, instrument detail, candlestick chart and data integrity indicators.
- Quant lab: indicators, strategy state, explainability and replay.
- Portfolio: paper positions, exposure and accounting.
- AI studio: model availability, provider status, token/cost controls and advisory history.
- Activity: immutable audit trail and export.
- Device center: memory, thermal, battery and connectivity state.
- Security center: vault lock, authentication, key status and backup status.

## Native Android integrations

Use platform APIs deliberately and request permissions only at point of need:
- Notifications for user-configured alerts and visible foreground work.
- App shortcuts for safe, read-only destinations and user-requested quick actions.
- App widgets for read-only watchlist and portfolio snapshots; never expose secrets.
- Sharesheet for exporting sanitized reports.
- BiometricPrompt for unlocking protected actions and secrets.
- Credential Manager only if account sign-in is actually needed.
- ConnectivityManager callbacks for network changes; do not poll continuously.
- BatteryManager, ActivityManager and PowerManager thermal APIs for resource-aware model scheduling.
- WorkManager for durable deferrable jobs, not perpetual sockets.
- Foreground services only for user-visible ongoing work and only with valid service types, permissions and platform-compliant lifecycle.

## Accessibility and quality

All critical actions need clear labels, semantics, focus order, TalkBack support, adequate contrast, large touch targets and keyboard/DPAD support. Do not rely on color alone for risk or connection state. Provide loading, empty, offline, stale-data and error states.

## Device-first performance

Avoid blocking the main thread. Use lifecycle-aware flows, bounded queues, paging for long histories, chart downsampling and explicit model memory budgets. Reduce or pause inference under thermal pressure and low memory. Do not promise uninterrupted background execution where Android power management cannot guarantee it.
