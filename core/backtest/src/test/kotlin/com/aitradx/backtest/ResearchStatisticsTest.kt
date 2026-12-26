package com.aitradx.backtest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResearchStatisticsTest {
    @Test fun calculatesReturnVolatilityDrawdownAndSharpe() {
        val result = ResearchStatisticsCalculator.calculate(
            EquityCurve(listOf(
                EquityPoint(1, 100.0), EquityPoint(2, 110.0),
                EquityPoint(3, 99.0), EquityPoint(4, 108.9)
            )),
            periodsPerYear = 252.0
        )
        assertEquals(8.9, result.totalReturnPct, 1e-8)
        assertEquals(10.0, result.maxDrawdownPct, 1e-8)
        assertTrue(result.annualizedVolatilityPct > 0.0)
        assertTrue(result.sharpeRatio.isFinite())
        assertEquals(3, result.observations)
    }
}
