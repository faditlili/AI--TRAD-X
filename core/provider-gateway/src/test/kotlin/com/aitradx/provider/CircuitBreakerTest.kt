package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CircuitBreakerTest {
    @Test
    fun opensAfterThresholdAndAllowsSingleProbe() {
        val breaker = CircuitBreaker(2, 100)
        breaker.recordFailure(0)
        breaker.recordFailure(1)

        assertEquals(BreakerState.OPEN, breaker.state(50))
        assertFalse(breaker.allowRequest(50))
        assertTrue(breaker.allowRequest(101))
        assertFalse(breaker.allowRequest(102))

        breaker.recordSuccess()
        assertEquals(BreakerState.CLOSED, breaker.state(103))
    }

    @Test
    fun failedHalfOpenProbeRestartsFullCooldown() {
        val breaker = CircuitBreaker(2, 100)
        breaker.recordFailure(0)
        breaker.recordFailure(1)

        assertTrue(breaker.allowRequest(101))
        breaker.recordFailure(110)

        assertEquals(BreakerState.OPEN, breaker.state(209))
        assertFalse(breaker.allowRequest(209))
        assertEquals(BreakerState.HALF_OPEN, breaker.state(210))
        assertTrue(breaker.allowRequest(210))
        assertFalse(breaker.allowRequest(211))
    }

    @Test
    fun clockMovingBackwardsDoesNotPrematurelyOpenProbeWindow() {
        val breaker = CircuitBreaker(1, 100)
        breaker.recordFailure(500)

        assertEquals(BreakerState.OPEN, breaker.state(450))
        assertFalse(breaker.allowRequest(450))
        assertEquals(BreakerState.HALF_OPEN, breaker.state(600))
    }
}
