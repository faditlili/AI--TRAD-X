# Notifications and launcher integration

Notifications are opt-in and divided into market alerts, security alerts and active-session status. Never place API keys, full account identifiers, private prompts or sensitive portfolio values in notification text. Use immutable PendingIntents and explicit destinations.

Launcher shortcuts must open safe destinations or user-requested workflows. They must not silently enable trading, bypass biometric protection or start hidden network sessions. Any long-running foreground session needs a persistent, accurate notification and an explicit stop action.
