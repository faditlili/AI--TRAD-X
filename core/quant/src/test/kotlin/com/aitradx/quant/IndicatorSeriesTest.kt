package com.aitradx.quant

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertNull

class IndicatorSeriesTest {
    private fun candle(index: Int) = Candle(
        "BTCUSDT", "1m", (index - 1L) * 60_000L, index * 60_000L - 1L,
        100.0 + index, 102.0 + index, 99.0 + index, 101.0 + index, 10.0, true, "test"
    )
    @Test fun emaRejectsMissingIntervalInsteadOfBridgingGap() {
        assertNull(ExponentialMovingAverage(2).calculate(listOf(candle(1), candle(3))))
    }
    @Test fun rsiRejectsMixedSymbols() {
        assertNull(RelativeStrengthIndex(2).calculate(listOf(candle(1), candle(2).copy(symbol = "ETHUSDT"))))
    }
    @Test fun adxRejectsOutOfOrderSeriesInsteadOfSortingSilently() {
        val series = (1..40).map(::candle).toMutableList()
        val first = series[5]
        series[5] = series[6]
        series[6] = first
        assertNull(AverageDirectionalIndex(14).calculate(series))
    }
}