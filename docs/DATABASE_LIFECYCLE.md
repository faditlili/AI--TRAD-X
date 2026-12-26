# Database lifecycle and power-loss durability

## Canonical local state

The encrypted SQLCipher/Room database is the canonical local source of truth. UI and domain layers must read persisted state, not transient network responses. Network data is not accepted until its database transaction commits.

## Power loss, forced shutdown, and process death

- The encrypted database uses SQLCipher for Android 4.22.0 with Room 3.0.3.
- Write-ahead logging is enabled explicitly.
- After SQLCipher and Room finish configuring WAL, the factory sets PRAGMA synchronous=FULL on Room's actual writer connection and reads the value back, requiring 2 (FULL) before exposing the database handle. This ordering is intentional: SQLCipher 4.22.0 applies its default WAL sync mode after its postKey hook, so setting FULL inside that hook would be overwritten. The verified setting is re-applied on every database open. It costs more write latency than NORMAL, intentionally prioritizing trading, audit and portfolio state.
- Never depend on Activity, Service, or Application.onTerminate() callbacks to flush important state. Android may kill a process without those callbacks. Important writes must be durable at transaction commit time.
- No destructive migration fallback is configured. Room 3.0.3 does not expose the newer allowDataLossOnRecovery opt-in; keep that opt-in disabled when upgrading. A database open or integrity failure must be surfaced and recovered from a verified backup, never silently replaced with an empty database.

SQLite's durability guarantees still depend on the device filesystem, storage controller and hardware honoring sync requests. No software can guarantee recovery from failed flash storage, physical device loss, or a broken filesystem. Verified off-device backups remain necessary for those cases.

## Atomic market-data checkpointing

Each market backfill page and its market_checkpoints row are committed in one Room write transaction through RoomMarketDataSyncPersistence. A checkpoint may never advance independently of the candle rows it covers. On restart, the coordinator resumes from the last committed candle. Replayed pages are idempotent through the candle primary key (symbol, interval, openTime).

Do not implement page persistence and checkpoint updates as two separate DAO commits. A crash between them can leave an inconsistent recovery cursor.

## WAL and backup safety

A live WAL database consists of the main database and its -wal / -shm sidecars. Never copy only the main database file while the database is open. For a consistent standalone snapshot, use a database-native snapshot operation such as VACUUM INTO on the keyed connection, or close all connections and perform a successful WAL checkpoint before file-level copying. Verify the snapshot with PRAGMA integrity_check and a SHA-256 manifest before accepting it.

Restore must be staged, validated and recoverable: retain a verified rollback snapshot, write the replacement to a temporary location, verify encryption/schema/integrity, then atomically publish it. A failed restore must leave the prior database intact.

## Recovery after the phone is powered off

The application cannot collect live exchange ticks while the phone is powered off. On next launch or scheduled background execution, it must query exchange server time, detect the interval after the last committed checkpoint, backfill missing closed candles, validate continuity, and atomically commit data plus checkpoint. WorkManager is suitable for durable deferred catch-up work across process restarts and device reboots; it is not a substitute for the database transaction and does not guarantee continuous execution while the phone is off.

## Required validation before release

- Instrumented test verifies PRAGMA journal_mode is wal and PRAGMA synchronous is 2 (FULL) on the encrypted database.
- Process-kill test after a committed page verifies candles and checkpoint survive reopening.
- Fault-injection tests fail before, during and after the database transaction and verify no checkpoint/data split.
- Reboot test verifies the database reopens, the key envelope remains readable, and missed candles are backfilled without duplicates.
- Backup/restore tests cover a non-empty WAL, integrity failure, interrupted restore, rollback preservation and checksum mismatch.
- Physical power-cut behavior must be validated on representative devices; emulator process-kill tests are not proof of flash-level durability.


## Paper-order decimal persistence (schema v5)

- Schema v5 adds canonical TEXT columns for paper-order quantity and optional limit price. New writes populate these columns from validated decimal values and the portfolio UI reads the text values rather than formatting SQLite REAL fields.
- Legacy REAL columns remain during this compatibility phase. Migration 4→5 copies their current SQLite text representation; the original user-entered decimal spelling cannot be recovered from historical REAL values.
- Future paper-account, fill, fee and position records must use decimal text or integer minor units end-to-end. Do not use REAL/Double as the accounting source of truth.
- The additive migration is registered after 3→4 and does not rebuild or drop existing order rows.
