package com.aitradx.app.data.local

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Preserves the original wire-format decimal values for newly ingested candles.
 * Existing rows remain readable; their original decimal text cannot be reconstructed
 * from legacy REAL columns and therefore remains null until refreshed from the exchange.
 */
internal object CandlePrecisionMigration {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE candles ADD COLUMN openDecimal TEXT")
            connection.execSQL("ALTER TABLE candles ADD COLUMN highDecimal TEXT")
            connection.execSQL("ALTER TABLE candles ADD COLUMN lowDecimal TEXT")
            connection.execSQL("ALTER TABLE candles ADD COLUMN closeDecimal TEXT")
            connection.execSQL("ALTER TABLE candles ADD COLUMN volumeDecimal TEXT")
        }
    }
}
