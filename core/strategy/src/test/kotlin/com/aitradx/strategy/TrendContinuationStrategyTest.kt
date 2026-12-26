package com.aitradx.strategy

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrendContinuationStrategyTest {
    private fun candles(up: Boolean): List<Candle> = (0 until 100).map { i ->
        val close = if (up) 100.0 + i + 0.02 * i * i else 200.0 - i - 0.02 * i * i
        // Close near the high in an up candle and near the low in a down candle,
        // so Chaikin Money Flow reflects the intended signed volume pressure.
        val high = if (up) close + 0.2 else close + 1.0
        val low = if (up) close - 1.0 else close - 0.2
        Candle("BTCUSDT", "1m", i * 60_000L, i * 60_000L + 59_999L,
            close, high, low, close, 100.0, true, "test")
    }

    @Test fun confirmsTrendOnlyWhenMomentumAndFlowAgree() {
        val result = TrendContinuationStrategy().evaluate(
            StrategyContext("BTCUSDT", candles(true), 10_000_000)
        )
        assertEquals(Direction.LONG_BIAS, result.direction)
        assertTrue(result.confidence in 0.0..1.0)
    }

    @Test fun rejectsWeakOrConflictingMarketConditions() {
        val strategy = TrendContinuationStrategy(minimumAbsoluteFlow = 0.99)
        val result = strategy.evaluate(StrategyContext("BTCUSDT", candles(true), 10_000_000))
        assertEquals(Direction.NEUTRAL, result.direction)
    }
}
