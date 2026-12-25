package com.aitradx.quant

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class VolumeProfileTest {
    private fun candle(
        open: Double = 10.0,
        high: Double = 12.0,
        low: Double = 8.0,
        close: Double = 11.0,
        volume: Double = 3.0,
        closed: Boolean = true
    ) = Candle("X", "1m", 0, 59_999, open, high, low, close, volume, closed, "test")

    @Test fun preservesTotalVolume() {
        assertEquals(3.0, VolumeProfile.calculate(listOf(candle()), 4).sumOf { it.volume })
    }

    @Test fun excludesOpenCandles() {
        assertTrue(VolumeProfile.calculate(listOf(candle(closed = false)), 4).isEmpty())
    }

    @Test fun combinesFlatPriceRange() {
        val flat = candle(open = 5.0, high = 5.0, low = 5.0, close = 5.0, volume = 7.0)
        assertEquals(listOf(VolumeNode(5.0, 7.0)), VolumeProfile.calculate(listOf(flat), 8))
    }

    @Test fun rejectsZeroBuckets() {
        assertFailsWith<IllegalArgumentException> { VolumeProfile.calculate(listOf(candle()), 0) }
    }
}
