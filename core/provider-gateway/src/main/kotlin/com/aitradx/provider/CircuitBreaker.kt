package com.aitradx.provider

enum class BreakerState { CLOSED, OPEN, HALF_OPEN }

class CircuitBreaker(
    private val failureThreshold: Int,
    private val resetAfterMillis: Long
) {
    init {
        require(failureThreshold > 0 && resetAfterMillis > 0)
    }

    private var failures = 0
    private var openedAt: Long? = null
    private var probeInFlight = false

    @Synchronized
    fun state(now: Long): BreakerState {
        val at = openedAt ?: return BreakerState.CLOSED
        if (now >= at && now - at >= resetAfterMillis) return BreakerState.HALF_OPEN
        return BreakerState.OPEN
    }

    @Synchronized
    fun allowRequest(now: Long): Boolean = when (state(now)) {
        BreakerState.CLOSED -> true
        BreakerState.OPEN -> false
        BreakerState.HALF_OPEN -> if (probeInFlight) {
            false
        } else {
            probeInFlight = true
            true
        }
    }

    @Synchronized
    fun recordSuccess() {
        failures = 0
        openedAt = null
        probeInFlight = false
    }

    /** Releases a half-open probe after caller cancellation without treating it as provider failure. */
    @Synchronized
    fun recordNeutral() {
        probeInFlight = false
    }

    @Synchronized
    fun recordFailure(now: Long) {
        if (probeInFlight) {
            failures = failureThreshold
            openedAt = now
            probeInFlight = false
            return
        }

        failures++
        if (failures >= failureThreshold) openedAt = now
    }
}
