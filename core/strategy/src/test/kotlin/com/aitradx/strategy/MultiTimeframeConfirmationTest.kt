package com.aitradx.strategy

import com.aitradx.market.Candle
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MultiTimeframeConfirmationTest {
    private fun candles(symbol: String, closeTime: Long, count: Int = 5) = (0 until count).map { i ->
        val price = 100.0 + i
        Candle(symbol, "1m", closeTime - (count - 1 - i) * 60_000L - 59_999L,
            closeTime - (4 - i) * 60_000L, price, price + 1, price - 1,
            price, 100.0, true, "test")
    }

    private fun requirement(id: String, weight: String, age: Long) =
        TimeframeRequirement(id, BigDecimal(weight), age)

    private fun context(symbol: String, now: Long, direction: Direction, count: Int = 5) =
        StrategyContext(symbol, candles(symbol, now - 1_000, count), now)

    @Test fun agreesWhenAllTimeframesConfirmSameDirection() {
        val strategy = Strategy { c ->
            StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.8, listOf("up"))
        }
        val engine = MultiTimeframeConfirmation(strategy)
        val now = 1_000_000L
        val result = engine.evaluate("BTCUSDT", listOf(
            TimeframeInput(requirement("15m", "1", 120_000).copy(rank = 1), context("BTCUSDT", now, Direction.LONG_BIAS)),
            TimeframeInput(requirement("1h", "2", 300_000).copy(rank = 2), context("BTCUSDT", now, Direction.LONG_BIAS))
        ), now)
        assertEquals(Direction.LONG_BIAS, result.direction)
        assertTrue(result.agreement >= BigDecimal("0.70"))
    }

    @Test fun rejectsStaleRequiredTimeframe() {
        val strategy = Strategy { c -> StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.9, emptyList()) }
        val engine = MultiTimeframeConfirmation(strategy)
        val now = 1_000_000L
        val result = engine.evaluate("BTCUSDT", listOf(
            TimeframeInput(requirement("15m", "1", 100), context("BTCUSDT", now, Direction.LONG_BIAS)),
            TimeframeInput(requirement("1h", "2", 300_000), context("BTCUSDT", now, Direction.LONG_BIAS))
        ), now)
        assertEquals(Direction.NEUTRAL, result.direction)
        assertTrue(result.reasons.any { it.contains("required timeframe unavailable") })
    }

    @Test fun rejectsHigherTimeframeConflict() {
        val strategy = Strategy { c ->
            val dir = if (c.candles.size == 6) Direction.SHORT_BIAS else Direction.LONG_BIAS
            StrategyEvaluation("test", c.symbol, dir, 0.9, emptyList())
        }
        val engine = MultiTimeframeConfirmation(strategy)
        val now = 1_000_000L
        val result = engine.evaluate("BTCUSDT", listOf(
            TimeframeInput(requirement("15m", "1", 120_000).copy(rank = 1), context("BTCUSDT", now, Direction.LONG_BIAS)),
            TimeframeInput(requirement("1h", "2", 300_000).copy(rank = 2), context("BTCUSDT", now, Direction.SHORT_BIAS, count = 6))
        ), now)
        assertEquals(Direction.NEUTRAL, result.direction)
    }

    @Test fun rejectsMixedSymbolHistoryBeforeInvokingStrategy() {
        var calls = 0
        val strategy = Strategy { c ->
            calls++
            StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.95, emptyList())
        }
        val ctx = context("BTCUSDT", 1_000_000L, Direction.LONG_BIAS)
        val mixed = ctx.copy(candles = ctx.candles.mapIndexed { index, candle ->
            if (index == 1) candle.copy(symbol = "ETHUSDT") else candle
        })
        val result = MultiTimeframeConfirmation(strategy).evaluate(
            "BTCUSDT",
            listOf(TimeframeInput(requirement("15m", "1", 120_000), mixed)),
            1_000_000L
        )
        assertEquals(Direction.NEUTRAL, result.direction)
        assertEquals(0, calls)
        assertTrue(result.evidence.single().reasons.any { it.contains("mismatched candle") })
    }
}
