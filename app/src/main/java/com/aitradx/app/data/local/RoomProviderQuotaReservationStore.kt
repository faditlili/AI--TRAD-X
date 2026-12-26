package com.aitradx.app.data.local

import com.aitradx.provider.ProviderQuotaReservation
import com.aitradx.provider.ProviderQuotaReservationStore
import com.aitradx.provider.ProviderQuotaSettlement
import com.aitradx.provider.QuotaBudget

/** Bridges the provider engine's suspend contract to the encrypted Room database. */
class RoomProviderQuotaReservationStore(
    private val dao: ProviderQuotaReservationDao
) : ProviderQuotaReservationStore {
    override suspend fun reserve(
        reservation: ProviderQuotaReservation,
        budget: QuotaBudget
    ): Boolean = dao.reserveWithinBudget(
        ProviderQuotaReservationEntity(
            reservationId = reservation.reservationId,
            requestId = reservation.requestId,
            providerId = reservation.providerId,
            modelId = reservation.modelId,
            dayKey = reservation.dayKey,
            attempt = reservation.attempt,
            reservedTokens = reservation.reservedTokens,
            reservedSpendMicros = reservation.reservedSpendMicros,
            actualTokens = null,
            actualSpendMicros = null,
            status = "PENDING",
            createdAtMillis = reservation.createdAtMillis,
            updatedAtMillis = reservation.createdAtMillis
        ),
        budget
    )

    override suspend fun settle(
        reservationId: String,
        actualTokens: Long,
        actualSpendMicros: Long,
        updatedAtMillis: Long,
        budget: QuotaBudget
    ): ProviderQuotaSettlement = when (
        dao.settleOnce(reservationId, actualTokens, actualSpendMicros, updatedAtMillis, budget)
    ) {
        "SETTLED" -> ProviderQuotaSettlement.SETTLED
        "SETTLED_OVER_BUDGET" -> ProviderQuotaSettlement.SETTLED_OVER_BUDGET
        "UNKNOWN_RESERVATION" -> ProviderQuotaSettlement.UNKNOWN_RESERVATION
        else -> ProviderQuotaSettlement.ALREADY_FINAL
    }
}
