# Database lifecycle

The application opens its SQLCipher Room database on a dedicated single-thread executor during process startup. The UI must observe the asynchronous database future and display a recoverable error state if opening fails; it must never block the main thread.

A database handle owns the in-memory key bytes and zeros them when closed. Do not retain a second unbounded copy of the key. If the Keystore wrapping key is invalidated or the key envelope is missing while the database exists, fail closed and require a documented recovery path. Never delete or recreate the database automatically.

Audit appends are transactionally serialized and chained to the prior hash. Candle writes validate the entire batch before persistence. Checkpoints are persisted only after successful writes/backfill.
