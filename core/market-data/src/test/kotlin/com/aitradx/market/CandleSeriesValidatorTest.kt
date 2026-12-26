package com.aitradx.market

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertNotNull

class CandleSeriesValidatorTest {
    private fun candle(
        openTime: Long,
        symbol: String = "BTCUSDT",
        interval: String = "1m",
        closed: Boolean = true
    ) = Candle(
        symbol, interval, openTime, openTime + 59_999L,
        100.0, 102.0, 99.0, 101.0, 10.0, closed, "test"
    )

    @Test fun acceptsChronologicalClosedSeries() {
        assertNull(CandleSeriesValidator.validateClosedSeries(listOf(candle(0), candle(60_000))))
    }

    @Test fun permitsGapsForTimeProportionalRendering() {
        assertNull(CandleSeriesValidator.validateClosedSeries(listOf(candle(0), candle(180_000))))
    }

    @Test fun rejectsEmptySeries() {
        assertNotNull(CandleSeriesValidator.validateClosedSeries(emptyList()))
    }

    @Test fun rejectsMixedSymbols() {
        assertNotNull(
            CandleSeriesValidator.validateClosedSeries(
                listOf(candle(0), candle(60_000, symbol = "ETHUSDT"))
            )
        )
    }

    @Test fun rejectsMixedTimeframes() {
        assertNotNull(
            CandleSeriesValidator.validateClosedSeries(
                listOf(candle(0), candle(60_000, interval = "5m"))
            )
        )
    }

    @Test fun rejectsOpenCandles() {
        assertNotNull(CandleSeriesValidator.validateClosedSeries(listOf(candle(0, closed = false))))
    }

    @Test fun rejectsOverlappingRanges() {
        assertNotNull(CandleSeriesValidator.validateClosedSeries(listOf(candle(0), candle(30_000))))
    }

    @Test fun rejectsOutOfOrderCandles() {
        assertNotNull(CandleSeriesValidator.validateClosedSeries(listOf(candle(60_000), candle(0))))
    }
}
