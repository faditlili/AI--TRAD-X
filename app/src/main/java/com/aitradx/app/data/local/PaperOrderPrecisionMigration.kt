package com.aitradx.app.data.local

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Adds canonical decimal text columns while retaining legacy REAL columns for
 * backward-compatible readers. Existing REAL values are copied as SQLite text;
 * their original pre-migration decimal spelling cannot be reconstructed.
 */
internal object PaperOrderPrecisionMigration {
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "ALTER TABLE paper_orders ADD COLUMN quantityDecimal TEXT NOT NULL DEFAULT '0'"
            )
            connection.execSQL(
                "ALTER TABLE paper_orders ADD COLUMN limitPriceDecimal TEXT"
            )
            connection.execSQL(
                "UPDATE paper_orders SET quantityDecimal = CAST(quantity AS TEXT)"
            )
            connection.execSQL(
                "UPDATE paper_orders SET limitPriceDecimal = CASE " +
                    "WHEN limitPrice IS NULL THEN NULL ELSE CAST(limitPrice AS TEXT) END"
            )
        }
    }
}
