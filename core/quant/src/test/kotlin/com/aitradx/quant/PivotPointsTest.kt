package com.aitradx.quant

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals

class PivotPointsTest {
    @Test
    fun calculatesClassicPivot() {
        val candle = Candle(
            "X", "1m", 0L, 59_999L,
            10.0, 12.0, 8.0, 11.0, 1.0, true, "test"
        )
        assertEquals(10.333333333333334, PivotPoints.calculate(candle).pivot)
    }
}
