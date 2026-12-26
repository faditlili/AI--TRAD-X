package com.aitradx.app.data.local

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Adds durable per-attempt provider quota accounting without touching existing user data. */
internal object ProviderQuotaMigration {
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("""
                CREATE TABLE IF NOT EXISTS provider_quota_reservations (
                    reservationId TEXT NOT NULL PRIMARY KEY,
                    requestId TEXT NOT NULL,
                    providerId TEXT NOT NULL,
                    modelId TEXT NOT NULL,
                    dayKey TEXT NOT NULL,
                    attempt INTEGER NOT NULL,
                    reservedTokens INTEGER NOT NULL,
                    reservedSpendMicros INTEGER NOT NULL,
                    actualTokens INTEGER,
                    actualSpendMicros INTEGER,
                    status TEXT NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL
                )
            """.trimIndent())
            connection.execSQL("""
                CREATE UNIQUE INDEX IF NOT EXISTS
                index_provider_quota_reservations_providerId_modelId_dayKey_requestId_attempt
                ON provider_quota_reservations(providerId, modelId, dayKey, requestId, attempt)
            """.trimIndent())
            connection.execSQL("""
                CREATE INDEX IF NOT EXISTS
                index_provider_quota_reservations_providerId_modelId_dayKey_status
                ON provider_quota_reservations(providerId, modelId, dayKey, status)
            """.trimIndent())
        }
    }

    /** Corrects the reservation uniqueness scope for databases already created at v3. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("DROP INDEX IF EXISTS index_provider_quota_reservations_providerId_dayKey_requestId_attempt")
            // Recreate even if a prior v3 build used this name with an obsolete column set.
            connection.execSQL("DROP INDEX IF EXISTS index_provider_quota_reservations_providerId_modelId_dayKey_requestId_attempt")
            connection.execSQL("""
                CREATE UNIQUE INDEX IF NOT EXISTS
                index_provider_quota_reservations_providerId_modelId_dayKey_requestId_attempt
                ON provider_quota_reservations(providerId, modelId, dayKey, requestId, attempt)
            """.trimIndent())
        }
    }
}
