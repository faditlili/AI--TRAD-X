package com.aitradx.provider

/**
 * Thread-safe, process-local daily quota reservation ledger.
 *
 * Construct one ledger per provider and accounting day. Persisting snapshots and reconciling
 * them after process death is intentionally a separate storage concern; this class never
 * claims durable accounting.
 */
class QuotaLedger(private val budget: QuotaBudget, private val dayKey: String) {
    init { require(dayKey.isNotBlank()) }

    data class Reservation internal constructor(
        val requestId: String,
        val dayKey: String,
        val reservedTokens: Long,
        val reservedSpendMicros: Long
    )

    enum class Settlement { SETTLED, SETTLED_OVER_BUDGET, UNKNOWN_RESERVATION }

    private val pending = linkedMapOf<String, Reservation>()
    private val settledRequestIds = mutableSetOf<String>()
    private var committedRequests = 0
    private var committedTokens = 0L
    private var committedSpendMicros = 0L
    private var reservedTokens = 0L
    private var reservedSpendMicros = 0L

    @Synchronized
    fun reserve(requestId: String, maximumTotalTokens: Long, maximumSpendMicros: Long): Reservation? {
        require(requestId.isNotBlank())
        require(maximumTotalTokens >= 0 && maximumSpendMicros >= 0)
        if (requestId in pending || requestId in settledRequestIds) return null

        val requestsAfter = committedRequests.toLong() + pending.size.toLong() + 1L
        val tokensAfter = safeAdd(committedTokens, reservedTokens, maximumTotalTokens) ?: return null
        val spendAfter = safeAdd(committedSpendMicros, reservedSpendMicros, maximumSpendMicros) ?: return null
        if (requestsAfter > budget.maxRequestsPerDay.toLong() ||
            tokensAfter > budget.maxTokensPerDay ||
            spendAfter > budget.maxSpendMicrosPerDay
        ) return null

        val reservation = Reservation(requestId, dayKey, maximumTotalTokens, maximumSpendMicros)
        pending[requestId] = reservation
        reservedTokens = Math.addExact(reservedTokens, maximumTotalTokens)
        reservedSpendMicros = Math.addExact(reservedSpendMicros, maximumSpendMicros)
        return reservation
    }

    /**
     * Releases a reservation only when the caller can prove the request was never submitted.
     * Do not call this for timeouts, connection resets, or ambiguous transport failures.
     */
    @Synchronized
    fun releaseBeforeSubmission(reservation: Reservation): Boolean {
        if (reservation.dayKey != dayKey || pending[reservation.requestId] != reservation) return false
        pending.remove(reservation.requestId)
        reservedTokens = Math.subtractExact(reservedTokens, reservation.reservedTokens)
        reservedSpendMicros = Math.subtractExact(reservedSpendMicros, reservation.reservedSpendMicros)
        return true
    }

    /**
     * Settles exactly once. Actual usage is committed even if it exceeds the reservation;
     * the returned status then blocks future reservations instead of hiding provider spend.
     */
    @Synchronized
    fun settle(reservation: Reservation, actualTotalTokens: Long, actualSpendMicros: Long): Settlement {
        require(actualTotalTokens >= 0 && actualSpendMicros >= 0)
        if (reservation.dayKey != dayKey || pending[reservation.requestId] != reservation) {
            return Settlement.UNKNOWN_RESERVATION
        }

        val nextTokens = Math.addExact(committedTokens, actualTotalTokens)
        val nextSpend = Math.addExact(committedSpendMicros, actualSpendMicros)
        val nextRequests = Math.addExact(committedRequests, 1)

        pending.remove(reservation.requestId)
        settledRequestIds += reservation.requestId
        reservedTokens = Math.subtractExact(reservedTokens, reservation.reservedTokens)
        reservedSpendMicros = Math.subtractExact(reservedSpendMicros, reservation.reservedSpendMicros)
        committedTokens = nextTokens
        committedSpendMicros = nextSpend
        committedRequests = nextRequests

        return if (
            committedRequests.toLong() + pending.size.toLong() > budget.maxRequestsPerDay.toLong() ||
            exceedsLimit(committedTokens, reservedTokens, budget.maxTokensPerDay) ||
            exceedsLimit(committedSpendMicros, reservedSpendMicros, budget.maxSpendMicrosPerDay)
        ) Settlement.SETTLED_OVER_BUDGET else Settlement.SETTLED
    }

    @Synchronized
    fun snapshot(): Snapshot = Snapshot(
        committedRequests, committedTokens, committedSpendMicros,
        pending.size, reservedTokens, reservedSpendMicros
    )

    data class Snapshot(
        val committedRequests: Int,
        val committedTokens: Long,
        val committedSpendMicros: Long,
        val pendingRequests: Int,
        val reservedTokens: Long,
        val reservedSpendMicros: Long
    )

    private fun safeAdd(committed: Long, reserved: Long, requested: Long): Long? =
        runCatching { Math.addExact(Math.addExact(committed, reserved), requested) }.getOrNull()

    private fun exceedsLimit(committed: Long, reserved: Long, limit: Long): Boolean =
        committed > limit || reserved > limit - committed
}
