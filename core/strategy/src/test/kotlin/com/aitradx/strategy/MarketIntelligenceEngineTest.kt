package com.aitradx.strategy

import com.aitradx.market.Candle
import com.aitradx.market.StaleDataPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MarketIntelligenceEngineTest {
    private fun series(count: Int = 100): List<Candle> =
        (0 until count).map { index ->
            val close = 100.0 + index * 0.8 + kotlin.math.sin(index / 3.0)
            Candle(
                "BTCUSDT", "1m", index * 60_000L, index * 60_000L + 59_999L,
                close - 0.2, close + 1.0, close - 1.0, close,
                100.0 + index, true, "test"
            )
        }

    @Test fun computesVitalIndicatorsFromClosedCandles() {
        val candles = series()
        val now = candles.last().closeTime + 1_000L
        val result = MarketIntelligenceEngine(
            strategies = listOf(TrendContinuationStrategy(), BreakoutStrategy(20)),
            stalePolicy = StaleDataPolicy(120_000L)
        ).analyze(candles, now, now)

        assertEquals(AnalysisDataStatus.READY, result.status)
        assertEquals(16, result.indicators.size)
        assertNotNull(result.indicators.first { it.name == "RSI_14" }.value)
        assertNotNull(result.indicators.first { it.name == "ATR_14" }.value)
        assertNotNull(result.indicators.first { it.name == "ADX_14" }.value)
        assertNotNull(result.macdHistogram)
        assertNotNull(result.bollingerUpper)
        assertTrue(result.indicators.all { it.calculatedAt == now })
    }

    @Test fun staleMarketDataCannotProduceActionableSnapshot() {
        val candles = series()
        val now = candles.last().closeTime + 600_000L
        val result = MarketIntelligenceEngine(stalePolicy = StaleDataPolicy(120_000L))
            .analyze(candles, now - 600_000L, now)

        assertEquals(AnalysisDataStatus.STALE, result.status)
        assertFalse(result.isActionable)
        assertEquals(Direction.NEUTRAL, result.confluence.direction)
    }

    @Test fun mixedSymbolSeriesAreRejectedBeforeIndicatorCalculation() {
        val candles = series().toMutableList()
        candles[candles.lastIndex] = candles.last().copy(symbol = "ETHUSDT")
        val now = candles.last().closeTime + 1_000L
        val result = MarketIntelligenceEngine().analyze(candles, now, now)

        assertEquals(AnalysisDataStatus.INVALID, result.status)
        assertTrue(result.indicators.isEmpty())
        assertFalse(result.isActionable)
    }

    @Test fun futureDatedCandleFailsClosed() {
        val candles = series()
        val now = candles.last().closeTime - 1L
        val result = MarketIntelligenceEngine().analyze(candles, now, now)
        assertEquals(AnalysisDataStatus.FUTURE_DATED, result.status)
        assertFalse(result.isActionable)
    }
}
