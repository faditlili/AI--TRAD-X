package com.aitradx.market

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarketBreadthCalculatorTest {
    @Test
    fun oneValidInstrumentDoesNotPublishMarketBreadth() {
        val result = MarketBreadthCalculator.calculate(
            listOf(2.5, null, null, null, null),
            minimumCoverage = 3
        )

        assertEquals(1, result.validMoveCount)
        assertNull(result.breadthPercent)
        assertFalse(result.hasSufficientCoverage)
        assertTrue(result.label.contains("Insufficient coverage"))
    }

    @Test
    fun breadthUsesOnlyFiniteObservedMovementsWhenCoverageIsSufficient() {
        val result = MarketBreadthCalculator.calculate(
            listOf(2.0, -1.0, 0.0, Double.NaN, null),
            minimumCoverage = 3
        )

        assertEquals(3, result.validMoveCount)
        assertEquals(1, result.advancingCount)
        assertEquals(1, result.decliningCount)
        assertEquals(1, result.unchangedCount)
        assertEquals(100.0 / 3.0, result.breadthPercent!!, 1e-9)
        assertTrue(result.hasSufficientCoverage)
    }

    @Test
    fun rejectsNonPositiveCoverageThreshold() {
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            MarketBreadthCalculator.calculate(emptyList(), minimumCoverage = 0)
        }
    }
}
