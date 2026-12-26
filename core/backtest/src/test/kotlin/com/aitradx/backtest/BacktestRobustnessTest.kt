package com.aitradx.backtest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BacktestRobustnessTest {
    @Test fun bootstrapIntervalIsDeterministicAndContainsSampleMean() {
        val returns = (0 until 100).map { (it - 49.5) / 10_000.0 }
        val first = BacktestRobustness.bootstrapMeanReturn(returns, resamples = 2_000, seed = 42)
        val second = BacktestRobustness.bootstrapMeanReturn(returns, resamples = 2_000, seed = 42)
        assertEquals(first, second)
        assertTrue(first.lower <= returns.average())
        assertTrue(first.upper >= returns.average())
        assertEquals(100, first.sampleSize)
    }

    @Test fun psrDistinguishesPositiveAndNegativeSharpeSamples() {
        val positive = (0 until 250).map { 0.001 + ((it % 7) - 3) * 0.0001 }
        val negative = positive.map { -it }
        val positivePsr = BacktestRobustness.probabilisticSharpeRatio(positive, 252.0)
        val negativePsr = BacktestRobustness.probabilisticSharpeRatio(negative, 252.0)
        assertNotNull(positivePsr)
        assertNotNull(negativePsr)
        assertTrue(positivePsr > negativePsr)
    }

    @Test fun undefinedSharpeIsNotReportedAsAProbability() {
        assertNull(BacktestRobustness.probabilisticSharpeRatio(List(20) { 0.01 }, 252.0))
    }

    @Test fun rejectsNonFiniteReturnsAndInvalidResampleCount() {
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            BacktestRobustness.bootstrapMeanReturn(listOf(0.1, Double.NaN, 0.2))
        }
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            BacktestRobustness.bootstrapMeanReturn(listOf(0.1, 0.2), resamples = 10)
        }
    }
}
