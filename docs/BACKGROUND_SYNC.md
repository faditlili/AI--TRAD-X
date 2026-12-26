# Background market-data synchronization

AI-TRAD-X schedules a unique WorkManager periodic catch-up task with a connected-network constraint.

- The periodic interval is the platform minimum of 15 minutes.
- WorkManager persists its own work specification and can reschedule it after device reboot.
- Android may defer execution because of Doze, battery restrictions, quotas, or vendor power management. This is best-effort background catch-up, not a real-time feed.
- When the device is powered off, no collection occurs. After boot and when execution is permitted, WorkManager can resume the persisted schedule.
- Network I/O and transient HTTP/network failures use WorkManager exponential backoff. Permanent validation, configuration, and database failures are not retried blindly.
- The worker uses the same closed-candle synchronization and atomic Room persistence path as the foreground dashboard. A checkpoint advances only with its corresponding committed candle page.
- The dashboard's foreground refresh remains separate and more frequent while the screen is active.

This mechanism does not replace encrypted backup/restore. It cannot recover data after device loss, storage destruction, or uninstall.
