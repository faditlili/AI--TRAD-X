package com.aitradx.strategy

import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConfluenceEngineTest {
    private fun candles(closes: List<Double>, now: Long = 100_000): List<Candle> =
        closes.mapIndexed { i, close ->
            Candle("BTCUSDT", "1m", i * 60_000L, i * 60_000L + 59_999L,
                close, close * 1.002, close * 0.998, close, 10.0, true, "test")
        }

    @Test fun staleDataFailsClosed() {
        val data = candles((1..80).map { it.toDouble() })
        val engine = ConfluenceEngine(listOf(MovingAverageCross(3, 8)), config = ConfluenceConfig(
            minimumAgreement = 1, minimumDirectionalScore = 0.1, maximumDataAgeMillis = 1
        ))
        val result = engine.evaluate(StrategyContext("BTCUSDT", data, 10_000_000))
        assertEquals(Direction.NEUTRAL, result.direction)
        assertEquals(MarketRegime.STALE_DATA, result.regime)
    }

    @Test fun invalidCandleFailsClosed() {
        val data = candles((1..80).map { it.toDouble() }).toMutableList()
        data[data.lastIndex] = data.last().copy(high = -1.0)
        val engine = ConfluenceEngine(listOf(MovingAverageCross(3, 8)))
        val result = engine.evaluate(StrategyContext("BTCUSDT", data, 10_000_000))
        assertEquals(Direction.NEUTRAL, result.direction)
        assertEquals(MarketRegime.INVALID_DATA, result.regime)
    }

    @Test fun scoreIsBoundedAndNotLabeledAsProbability() {
        val data = candles((1..100).map { (100 + it).toDouble() })
        val strategy = Strategy { c -> StrategyEvaluation("up", c.symbol, Direction.LONG_BIAS, 0.8, listOf("test")) }
        val engine = ConfluenceEngine(listOf(strategy, strategy), config = ConfluenceConfig(
            minimumAgreement = 2, minimumDirectionalScore = 0.5, maximumDataAgeMillis = 200_000
        ))
        val result = engine.evaluate(StrategyContext("BTCUSDT", data, 6_000_000))
        assertTrue(result.agreementScore in 0.0..1.0)
        assertEquals(Direction.LONG_BIAS, result.direction)
        assertEquals(MarketRegime.TREND_UP, result.regime)
    }
}
