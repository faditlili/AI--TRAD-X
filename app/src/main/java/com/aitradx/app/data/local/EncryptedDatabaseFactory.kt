package com.aitradx.app.data.local

import android.content.Context
import androidx.room3.Room
import com.aitradx.app.security.DatabaseKeyVault
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.Closeable

class EncryptedDatabaseHandle internal constructor(
    val database:AiTradXDatabase,
    private val databaseKey:ByteArray
):Closeable {
    override fun close() {
        try { database.close() } finally { databaseKey.fill(0) }
    }
}

class EncryptedDatabaseFactory(context:Context) {
    private val appContext=context.applicationContext

    fun open(vault:DatabaseKeyVault):EncryptedDatabaseHandle {
        val key=vault.loadOrCreate()
        try { return open(key) } finally { key.fill(0) }
    }

    private fun open(databaseKey:ByteArray):EncryptedDatabaseHandle {
        require(databaseKey.size==32) { "database key must be 256 bits" }
        System.loadLibrary("sqlcipher")
        val retainedKey=databaseKey.copyOf()
        try {
            val driver=SQLCipherDriver(retainedKey,null,null)
            val file=appContext.getDatabasePath(DATABASE_NAME)
            file.parentFile?.mkdirs()
            val db=Room.databaseBuilder(appContext,AiTradXDatabase::class.java,file.absolutePath)
                .setDriver(driver)
                .addMigrations(CandlePrecisionMigration.MIGRATION_1_2)
                .build()
            return EncryptedDatabaseHandle(db,retainedKey)
        } catch(t:Throwable) {
            retainedKey.fill(0)
            throw t
        }
    }

    companion object { const val DATABASE_NAME="aitradx-encrypted.db" }
}
