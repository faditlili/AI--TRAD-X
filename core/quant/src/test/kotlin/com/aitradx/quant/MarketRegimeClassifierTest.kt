package com.aitradx.quant

import com.aitradx.market.Candle
import com.aitradx.market.StaleDataPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MarketRegimeClassifierTest {
    private fun trend(count: Int = 80, up: Boolean = true, step: Double = 1.0): List<Candle> =
        (0 until count).map { i ->
            val close = if (up) 100.0 + i * step else 200.0 - i * step
            val high = close + step
            val low = close - step * 0.2
            Candle("BTCUSDT", "1m", i * 60_000L, i * 60_000L + 59_999L,
                close, high, low, close, 100.0, true, "test")
        }

    @Test fun identifiesDirectionalUptrend() {
        val result = MarketRegimeClassifier().classify(trend())
        assertEquals(MarketRegime.TRENDING_UP, result.regime)
        assertNotNull(result.adx)
    }

    @Test fun identifiesDirectionalDowntrend() {
        val result = MarketRegimeClassifier().classify(trend(up = false))
        assertEquals(MarketRegime.TRENDING_DOWN, result.regime)
    }

    @Test fun rejectsStaleCandleBatch() {
        val result = MarketRegimeClassifier().classify(
            trend(), receivedAtMillis = 1_000L, nowMillis = 5_001L,
            stalePolicy = StaleDataPolicy(maxAgeMillis = 4_000L)
        )
        assertEquals(MarketRegime.UNCLASSIFIED, result.regime)
        assertEquals("market candle batch is stale or future-dated", result.reasons.single())
    }

    @Test fun rejectsFutureDatedCandleBatch() {
        val result = MarketRegimeClassifier().classify(
            trend(), receivedAtMillis = 2_000L, nowMillis = 1_999L,
            stalePolicy = StaleDataPolicy(maxAgeMillis = 4_000L)
        )
        assertEquals(MarketRegime.UNCLASSIFIED, result.regime)
    }

    @Test fun acceptsFreshCandleBatch() {
        val result = MarketRegimeClassifier().classify(
            trend(), receivedAtMillis = 2_000L, nowMillis = 5_000L,
            stalePolicy = StaleDataPolicy(maxAgeMillis = 4_000L)
        )
        assertEquals(MarketRegime.TRENDING_UP, result.regime)
    }

    @Test fun rejectsInsufficientHistory() {
        assertEquals(MarketRegime.UNCLASSIFIED, MarketRegimeClassifier().classify(trend(20)).regime)
    }

    @Test fun detectsHighVolatilityBeforeTrendEntry() {
        val result = MarketRegimeClassifier(
            MarketRegimePolicy(maximumAtrPercent = 0.5)
        ).classify(trend())
        assertEquals(MarketRegime.HIGH_VOLATILITY, result.regime)
    }

    @Test fun rejectsMixedSymbols() {
        val candles = trend().toMutableList()
        candles[candles.lastIndex] = candles.last().copy(symbol = "ETHUSDT")
        assertEquals(MarketRegime.UNCLASSIFIED, MarketRegimeClassifier().classify(candles).regime)
    }

    @Test fun rejectsMissingCandles() {
        val candles = trend().filterIndexed { index, _ -> index != 40 }
        assertEquals(MarketRegime.UNCLASSIFIED, MarketRegimeClassifier().classify(candles).regime)
    }

    @Test fun rejectsUnsortedCandles() {
        val candles = trend().toMutableList()
        val temp = candles[10]
        candles[10] = candles[11]
        candles[11] = temp
        assertEquals(MarketRegime.UNCLASSIFIED, MarketRegimeClassifier().classify(candles).regime)
    }
}
