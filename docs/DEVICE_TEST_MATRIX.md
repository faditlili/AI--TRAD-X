# Physical-device test matrix

| Scenario | Expected behavior |
|---|---|
| Low free RAM | Refuse heavy model load and preserve UI |
| Severe thermal status | Pause inference and unload heavy model if required |
| Battery saver | Defer nonessential inference |
| Wi-Fi to cellular | Detect handover and reconnect with backoff |
| Captive portal | Mark internet unvalidated |
| Airplane mode | Preserve local state and queue recoverable work |
| Process death | Restore durable state and resume from market checkpoint |
| Biometric enrollment changed | Invalidate protected key and require recovery |
| Corrupted backup | Reject before modifying live database |
| Large font / landscape | Layout remains readable and accessible |
