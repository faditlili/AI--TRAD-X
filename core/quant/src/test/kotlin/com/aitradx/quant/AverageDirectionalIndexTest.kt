package com.aitradx.quant

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AverageDirectionalIndexTest {
    private fun candles(up: Boolean): List<Candle> = (0 until 60).map { i ->
        val close = if (up) 100.0 + i else 160.0 - i
        val high = if (up) close + 1.0 else close + 0.2
        val low = if (up) close - 0.2 else close - 1.0
        Candle("BTCUSDT", "1m", i * 60_000L, i * 60_000L + 59_999L,
            close, high, low, close, 100.0, true, "test")
    }

    @Test fun strongDirectionalSeriesHasHighAdx() {
        val adx = AverageDirectionalIndex(14).calculate(candles(true))
        assertNotNull(adx)
        assertTrue(adx > 50.0)
        assertTrue(adx <= 100.0)
    }

    @Test fun outputRemainsWithinMathematicalBounds() {
        val adx = AverageDirectionalIndex(14).calculate(candles(false))
        assertNotNull(adx)
        assertTrue(adx in 0.0..100.0)
    }

    @Test fun insufficientHistoryReturnsNull() {
        assertTrue(AverageDirectionalIndex(14).calculate(candles(true).take(20)) == null)
    }
}
