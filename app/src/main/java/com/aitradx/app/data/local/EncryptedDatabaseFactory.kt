package com.aitradx.app.data.local

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import com.aitradx.app.security.DatabaseKeyVault
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.Closeable

class EncryptedDatabaseHandle internal constructor(
    val database: AiTradXDatabase,
    private val databaseKey: ByteArray
) : Closeable {
    override fun close() {
        try {
            database.close()
        } finally {
            databaseKey.fill(0)
        }
    }
}

class EncryptedDatabaseFactory(context: Context) {
    private val appContext = context.applicationContext

    suspend fun open(vault: DatabaseKeyVault): EncryptedDatabaseHandle {
        val key = vault.loadOrCreate()
        try {
            return open(key)
        } finally {
            key.fill(0)
        }
    }

    private suspend fun open(databaseKey: ByteArray): EncryptedDatabaseHandle {
        require(databaseKey.size == 32) { "database key must be 256 bits" }
        System.loadLibrary("sqlcipher")
        val retainedKey = databaseKey.copyOf()
        var openedDatabase: AiTradXDatabase? = null
        try {
            // SQLCipher's open-time WAL configuration applies NORMAL after its
            // postKey hook. Set FULL only after Room has finished configuring WAL.
            val driver = SQLCipherDriver(retainedKey, null, null, true)
            val file = appContext.getDatabasePath(DATABASE_NAME)
            file.parentFile?.mkdirs()
            val db = Room.databaseBuilder(appContext, AiTradXDatabase::class.java, file.absolutePath)
                .setDriver(driver)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                // Do not configure destructive migration or data-loss recovery.
                .addMigrations(CandlePrecisionMigration.MIGRATION_1_2)
                .build()
            openedDatabase = db

            // Set and read back the mode on Room's actual writer connection.
            // This is repeated on every open, after SQLCipher has applied its
            // own journal-mode defaults. Fail closed if FULL cannot be enforced.
            db.useWriterConnection { writer ->
                writer.executeSQL("PRAGMA synchronous=FULL")
                writer.usePrepared("PRAGMA synchronous") { statement ->
                    check(statement.step() && statement.getLong(0) == 2L) {
                        "SQLite writer connection did not retain synchronous=FULL"
                    }
                }
            }
            return EncryptedDatabaseHandle(db, retainedKey)
        } catch (t: Throwable) {
            openedDatabase?.close()
            retainedKey.fill(0)
            throw t
        }
    }

    companion object {
        const val DATABASE_NAME = "aitradx-encrypted.db"
    }
}
