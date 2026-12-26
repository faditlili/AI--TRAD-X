package com.aitradx.quant

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AdvancedIndicatorsTest {
    private fun c(i: Int, p: Double, h: Double = p + 1, l: Double = p - 1) =
        Candle("X", "1m", (i - 1L) * 60_000L, i * 60_000L - 1L, p, h, l, p, 1.0, true, "test")

    @Test fun rsiIsOneHundredForStrictlyRisingSeries() {
        assertEquals(100.0, RelativeStrengthIndex(3).calculate((1..5).map { c(it, 10.0 + it) }))
    }
    @Test fun atrReturnsAverageTrueRange() {
        assertEquals(2.0, AverageTrueRange(2).calculate(listOf(c(1, 10.0), c(2, 10.0), c(3, 10.0))))
    }
    @Test fun emaNeedsEnoughClosedCandles() {
        assertNull(ExponentialMovingAverage(3).calculate(listOf(c(1, 10.0), c(2, 11.0))))
    }
    @Test fun atrUsesWilderSmoothingAfterSeed() {
        val series = listOf(c(1, 10.0), c(2, 10.0), c(3, 14.0), c(4, 14.0))
        // True ranges are 2, 5, 2: seed=(2+5)/2=3.5, next=(3.5+2)/2=2.75.
        assertEquals(2.75, AverageTrueRange(2).calculate(series))
    }
}
