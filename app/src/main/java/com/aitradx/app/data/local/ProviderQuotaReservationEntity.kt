package com.aitradx.app.data.local

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * Durable accounting record for one potentially billable provider attempt.
 * Prompt text, response text, and credentials are deliberately never persisted here.
 */
@Entity(
    tableName = "provider_quota_reservations",
    indices = [
        Index(value = ["providerId", "modelId", "dayKey", "requestId", "attempt"], unique = true),
        Index(value = ["providerId", "modelId", "dayKey", "status"])
    ]
)
data class ProviderQuotaReservationEntity(
    @PrimaryKey val reservationId: String,
    val requestId: String,
    val providerId: String,
    val modelId: String,
    val dayKey: String,
    val attempt: Int,
    val reservedTokens: Long,
    val reservedSpendMicros: Long,
    val actualTokens: Long?,
    val actualSpendMicros: Long?,
    /** PENDING, AMBIGUOUS, SETTLED, SETTLED_OVER_BUDGET, or RELEASED. */
    val status: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    init {
        require(reservationId.isNotBlank() && requestId.isNotBlank())
        require(providerId.isNotBlank() && modelId.isNotBlank() && dayKey.isNotBlank())
        require(attempt > 0 && reservedTokens >= 0 && reservedSpendMicros >= 0)
        require(actualTokens == null || actualTokens >= 0)
        require(actualSpendMicros == null || actualSpendMicros >= 0)
        require(status in setOf("PENDING", "AMBIGUOUS", "SETTLED", "SETTLED_OVER_BUDGET", "RELEASED"))
        require(createdAtMillis >= 0 && updatedAtMillis >= createdAtMillis)
    }
}
