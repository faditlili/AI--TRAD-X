package com.aitradx.app.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PaperOrderPrecisionMigrationTest {
    @Test
    fun migrationPreservesRowsAndAddsDecimalTextWithoutLosingNulls() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        System.loadLibrary("sqlcipher")
        val databaseFile = File(context.cacheDir, "paper-order-migration-v4-${System.nanoTime()}.db")
        val key = ByteArray(32) { (it + 1).toByte() }
        val connection = SQLCipherDriver(key, null, null, true).open(databaseFile.absolutePath)
        try {
            connection.execSQL("""
                CREATE TABLE paper_orders (
                    id TEXT NOT NULL PRIMARY KEY, symbol TEXT NOT NULL, side TEXT NOT NULL,
                    quantity REAL NOT NULL, limitPrice REAL, state TEXT NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                )
            """.trimIndent())
            connection.execSQL("""
                INSERT INTO paper_orders
                    (id, symbol, side, quantity, limitPrice, state, createdAt, updatedAt)
                VALUES
                    ('order-a', 'BTCUSDT', 'BUY', 0.125, 42000.5, 'CREATED', 100, 110),
                    ('order-b', 'ETHUSDT', 'SELL', 2.5, NULL, 'VALIDATED', 120, 130)
            """.trimIndent())
            PaperOrderPrecisionMigration.MIGRATION_4_5.migrate(connection)
            connection.prepare("SELECT id, quantityDecimal, limitPriceDecimal FROM paper_orders ORDER BY id").use { statement ->
                assertTrue(statement.step())
                assertEquals("order-a", statement.getText(0))
                assertEquals("0.125", statement.getText(1))
                assertEquals("42000.5", statement.getText(2))
                assertTrue(statement.step())
                assertEquals("order-b", statement.getText(0))
                assertEquals("2.5", statement.getText(1))
                assertNull(statement.getText(2))
                assertFalse(statement.step())
            }
            connection.prepare("SELECT COUNT(*) FROM paper_orders").use { statement ->
                assertTrue(statement.step())
                assertEquals(2L, statement.getLong(0))
            }
        } finally {
            connection.close()
            key.fill(0)
        }
        try {
            val header = databaseFile.inputStream().use { input -> ByteArray(16).also { input.read(it) } }
            assertFalse(header.contentEquals("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)))
        } finally {
            databaseFile.delete()
            File(databaseFile.absolutePath + "-wal").delete()
            File(databaseFile.absolutePath + "-shm").delete()
        }
    }
}
