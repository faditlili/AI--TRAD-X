package com.aitradx.provider

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Minimal durable reservation record shared by the provider engine and storage adapters. */
data class ProviderQuotaReservation(
    val reservationId: String,
    val requestId: String,
    val providerId: String,
    val modelId: String,
    val dayKey: String,
    val attempt: Int,
    val reservedTokens: Long,
    val reservedSpendMicros: Long,
    val createdAtMillis: Long
)

enum class ProviderQuotaSettlement {
    SETTLED,
    SETTLED_OVER_BUDGET,
    UNKNOWN_RESERVATION,
    ALREADY_FINAL
}

/**
 * Storage contract. Implementations must make reserve and settle atomic and durable.
 * Implementations must retain ambiguous reservations; they must never silently refund them.
 */
interface ProviderQuotaReservationStore {
    suspend fun reserve(
        reservation: ProviderQuotaReservation,
        budget: QuotaBudget
    ): Boolean

    suspend fun settle(
        reservationId: String,
        actualTokens: Long,
        actualSpendMicros: Long,
        updatedAtMillis: Long,
        budget: QuotaBudget
    ): ProviderQuotaSettlement
}

/** In-memory compatibility adapter used by JVM tests and explicit ephemeral sessions. */
class InMemoryProviderQuotaReservationStore(
    private val ledger: QuotaLedger
) : ProviderQuotaReservationStore {
    private val mutex = Mutex()
    private val reservations = mutableMapOf<String, QuotaLedger.Reservation>()

    override suspend fun reserve(
        reservation: ProviderQuotaReservation,
        budget: QuotaBudget
    ): Boolean = mutex.withLock {
        require(budget == ledger.budget)
        val stored = ledger.reserve(
            reservation.reservationId,
            reservation.reservedTokens,
            reservation.reservedSpendMicros
        ) ?: return@withLock false
        reservations[reservation.reservationId] = stored
        true
    }

    override suspend fun settle(
        reservationId: String,
        actualTokens: Long,
        actualSpendMicros: Long,
        updatedAtMillis: Long,
        budget: QuotaBudget
    ): ProviderQuotaSettlement = mutex.withLock {
        require(budget == ledger.budget)
        val stored = reservations[reservationId]
            ?: return@withLock ProviderQuotaSettlement.UNKNOWN_RESERVATION
        when (ledger.settle(stored, actualTokens, actualSpendMicros)) {
            QuotaLedger.Settlement.SETTLED -> ProviderQuotaSettlement.SETTLED
            QuotaLedger.Settlement.SETTLED_OVER_BUDGET -> ProviderQuotaSettlement.SETTLED_OVER_BUDGET
            QuotaLedger.Settlement.UNKNOWN_RESERVATION -> ProviderQuotaSettlement.UNKNOWN_RESERVATION
        }
    }
}
