# Encrypted local storage

The application database uses Room 3 with SQLCipher for Android. The SQLCipher native library must be loaded before the database driver is created. The database key is a random 256-bit value, wrapped by a non-exportable Android Keystore AES-GCM key and stored as ciphertext only under noBackupFilesDir.

Important invariants:
- A missing key file on first install creates a new key.
- An existing but unreadable/corrupt key envelope fails closed; it must never trigger silent key regeneration or destructive database recreation.
- The key envelope is authenticated with AES-GCM and versioned.
- The database key remains in memory only for the lifetime of the open database handle and is zeroed when the handle closes.
- Backups exclude the database key and Keystore material. Restore requires a separately protected recovery workflow.
- Never enable destructive migrations or allowMainThreadQueries.
- Verify Room schema migrations and SQLCipher open/close behavior on physical devices.
