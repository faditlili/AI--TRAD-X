package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ProviderCostEstimatorTest {
    @Test
    fun estimatesInputAndOutputCost() {
        assertEquals(300L, ProviderCostEstimator.estimate(1000, 1000, TokenPricing(100, 200)))
    }

    @Test
    fun avoidsIntermediateMultiplicationOverflowWhenFinalCostFits() {
        val expected = Long.MAX_VALUE / 1000
        assertEquals(expected, ProviderCostEstimator.estimate(Long.MAX_VALUE, 0, TokenPricing(1, 0)))
    }

    @Test
    fun rejectsFinalCostThatCannotFitInLedgerLong() {
        assertFailsWith<ArithmeticException> {
            ProviderCostEstimator.estimate(Long.MAX_VALUE, Long.MAX_VALUE, TokenPricing(Long.MAX_VALUE, Long.MAX_VALUE))
        }
    }
}
