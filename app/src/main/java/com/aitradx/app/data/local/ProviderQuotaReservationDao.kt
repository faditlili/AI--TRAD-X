package com.aitradx.app.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import com.aitradx.provider.QuotaBudget

/**
 * Transactional durable ledger primitives. One DAO transaction serializes quota checks
 * with inserts/settlements so concurrent callers cannot both consume the same remaining budget.
 */
@Dao
interface ProviderQuotaReservationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(record: ProviderQuotaReservationEntity): Long

    @Query("""
        SELECT * FROM provider_quota_reservations
        WHERE reservationId = :reservationId
        LIMIT 1
    """)
    suspend fun find(reservationId: String): ProviderQuotaReservationEntity?

    @Query("""
        SELECT COUNT(*) FROM provider_quota_reservations
        WHERE providerId = :providerId AND modelId = :modelId AND dayKey = :dayKey
          AND status IN ('PENDING', 'AMBIGUOUS', 'SETTLED', 'SETTLED_OVER_BUDGET')
    """)
    suspend fun countBillableAttempts(providerId: String, modelId: String, dayKey: String): Long

    @Query("""
        SELECT COALESCE(SUM(
            CASE WHEN status IN ('SETTLED', 'SETTLED_OVER_BUDGET')
                 THEN actualTokens ELSE reservedTokens END
        ), 0)
        FROM provider_quota_reservations
        WHERE providerId = :providerId AND modelId = :modelId AND dayKey = :dayKey
          AND status IN ('PENDING', 'AMBIGUOUS', 'SETTLED', 'SETTLED_OVER_BUDGET')
    """)
    suspend fun accountedTokens(providerId: String, modelId: String, dayKey: String): Long

    @Query("""
        SELECT COALESCE(SUM(
            CASE WHEN status IN ('SETTLED', 'SETTLED_OVER_BUDGET')
                 THEN actualSpendMicros ELSE reservedSpendMicros END
        ), 0)
        FROM provider_quota_reservations
        WHERE providerId = :providerId AND modelId = :modelId AND dayKey = :dayKey
          AND status IN ('PENDING', 'AMBIGUOUS', 'SETTLED', 'SETTLED_OVER_BUDGET')
    """)
    suspend fun accountedSpendMicros(providerId: String, modelId: String, dayKey: String): Long

    @Transaction
    suspend fun reserveWithinBudget(
        record: ProviderQuotaReservationEntity,
        budget: QuotaBudget
    ): Boolean {
        require(record.status == "PENDING")
        require(record.actualTokens == null && record.actualSpendMicros == null)
        val requests = countBillableAttempts(record.providerId, record.modelId, record.dayKey)
        val tokens = accountedTokens(record.providerId, record.modelId, record.dayKey)
        val spend = accountedSpendMicros(record.providerId, record.modelId, record.dayKey)
        val requestsAfter = Math.addExact(requests, 1L)
        val tokensAfter = Math.addExact(tokens, record.reservedTokens)
        val spendAfter = Math.addExact(spend, record.reservedSpendMicros)
        if (requestsAfter > budget.maxRequestsPerDay.toLong() ||
            tokensAfter > budget.maxTokensPerDay ||
            spendAfter > budget.maxSpendMicrosPerDay
        ) return false
        return insertIfAbsent(record) != -1L
    }

    @Transaction
    suspend fun settleOnce(
        reservationId: String,
        actualTokens: Long,
        actualSpendMicros: Long,
        updatedAtMillis: Long,
        budget: QuotaBudget
    ): String {
        require(actualTokens >= 0 && actualSpendMicros >= 0 && updatedAtMillis >= 0)
        val current = find(reservationId) ?: return "UNKNOWN_RESERVATION"
        if (current.status != "PENDING" && current.status != "AMBIGUOUS") {
            return "ALREADY_FINAL"
        }
        val changed = setActualUsage(
            reservationId, actualTokens, actualSpendMicros, updatedAtMillis
        )
        if (changed != 1) return "UNKNOWN_RESERVATION"

        // SUM overflow throws and rolls the transaction back, leaving the reservation pending.
        val requests = countBillableAttempts(current.providerId, current.modelId, current.dayKey)
        val tokens = accountedTokens(current.providerId, current.modelId, current.dayKey)
        val spend = accountedSpendMicros(current.providerId, current.modelId, current.dayKey)
        val overBudget = requests > budget.maxRequestsPerDay.toLong() ||
            tokens > budget.maxTokensPerDay ||
            spend > budget.maxSpendMicrosPerDay
        if (overBudget) markOverBudget(reservationId, updatedAtMillis)
        return if (overBudget) "SETTLED_OVER_BUDGET" else "SETTLED"
    }

    @Query("""
        UPDATE provider_quota_reservations
        SET actualTokens = :actualTokens,
            actualSpendMicros = :actualSpendMicros,
            status = 'SETTLED',
            updatedAtMillis = :updatedAtMillis
        WHERE reservationId = :reservationId
          AND status IN ('PENDING', 'AMBIGUOUS')
    """)
    suspend fun setActualUsage(
        reservationId: String,
        actualTokens: Long,
        actualSpendMicros: Long,
        updatedAtMillis: Long
    ): Int

    @Query("""
        UPDATE provider_quota_reservations
        SET status = 'SETTLED_OVER_BUDGET', updatedAtMillis = :updatedAtMillis
        WHERE reservationId = :reservationId AND status = 'SETTLED'
    """)
    suspend fun markOverBudget(reservationId: String, updatedAtMillis: Long): Int

    /** Only callers with proof of non-submission may release a reservation. */
    @Query("""
        UPDATE provider_quota_reservations
        SET status = 'RELEASED', updatedAtMillis = :updatedAtMillis
        WHERE reservationId = :reservationId AND status = 'PENDING'
    """)
    suspend fun releaseBeforeSubmission(reservationId: String, updatedAtMillis: Long): Int

    /** Called on startup; unresolved work remains charged until reconciled explicitly. */
    @Query("""
        UPDATE provider_quota_reservations
        SET status = 'AMBIGUOUS', updatedAtMillis = :updatedAtMillis
        WHERE status = 'PENDING'
    """)
    suspend fun markPendingAmbiguous(updatedAtMillis: Long): Int

    @Query("""
        SELECT * FROM provider_quota_reservations
        WHERE status IN ('PENDING', 'AMBIGUOUS')
        ORDER BY createdAtMillis ASC
    """)
    suspend fun pendingForReconciliation(): List<ProviderQuotaReservationEntity>

    @Query("""
        SELECT * FROM provider_quota_reservations
        WHERE providerId = :providerId AND modelId = :modelId AND dayKey = :dayKey
        ORDER BY createdAtMillis ASC
    """)
    suspend fun recordsForDay(providerId: String, modelId: String, dayKey: String): List<ProviderQuotaReservationEntity>
}
