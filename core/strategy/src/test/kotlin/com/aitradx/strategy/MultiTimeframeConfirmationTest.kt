package com.aitradx.strategy

import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MultiTimeframeConfirmationTest {
    private fun candles(symbol: String, latestCloseTime: Long, interval: String, count: Int = 5) = run {
        val duration = requireNotNull(CandleInterval.fromWire(interval)).durationMillis
        (0 until count).map { i ->
            val closeTime = latestCloseTime - (count - 1 - i) * duration
            val openTime = closeTime - duration + 1L
            val price = 100.0 + i
            Candle(symbol, interval, openTime, closeTime, price, price + 1, price - 1,
                price, 100.0, true, "test")
        }
    }

    private fun requirement(id: String, weight: String, age: Long, rank: Int = 0) =
        TimeframeRequirement(id, BigDecimal(weight), age, rank = rank)

    private fun context(symbol: String, now: Long, interval: String) =
        StrategyContext(symbol, candles(symbol, now - 1_000, interval), now)

    @Test fun agreesWhenAllTimeframesConfirmSameDirection() {
        val strategy = Strategy { c ->
            StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.8, listOf("up"))
        }
        val now = 100_000_000L
        val result = MultiTimeframeConfirmation(strategy).evaluate("BTCUSDT", listOf(
            TimeframeInput(requirement("15m", "1", 120_000, 1), context("BTCUSDT", now, "15m")),
            TimeframeInput(requirement("1h", "2", 300_000, 2), context("BTCUSDT", now, "1h"))
        ), now)
        assertEquals(Direction.LONG_BIAS, result.direction)
        assertTrue(result.agreement >= BigDecimal("0.70"))
    }

    @Test fun rejectsStaleRequiredTimeframe() {
        val strategy = Strategy { c -> StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.9, emptyList()) }
        val now = 100_000_000L
        val result = MultiTimeframeConfirmation(strategy).evaluate("BTCUSDT", listOf(
            TimeframeInput(requirement("15m", "1", 100, 1), context("BTCUSDT", now, "15m")),
            TimeframeInput(requirement("1h", "2", 300_000, 2), context("BTCUSDT", now, "1h"))
        ), now)
        assertEquals(Direction.NEUTRAL, result.direction)
        assertTrue(result.reasons.any { it.contains("required timeframe unavailable") })
    }

    @Test fun rejectsHigherTimeframeConflict() {
        val strategy = Strategy { c ->
            val dir = if (c.candles.first().interval == "1h") Direction.SHORT_BIAS else Direction.LONG_BIAS
            StrategyEvaluation("test", c.symbol, dir, 0.9, emptyList())
        }
        val now = 100_000_000L
        val result = MultiTimeframeConfirmation(strategy).evaluate("BTCUSDT", listOf(
            TimeframeInput(requirement("15m", "4", 120_000, 1), context("BTCUSDT", now, "15m")),
            TimeframeInput(requirement("1h", "1", 300_000, 2), context("BTCUSDT", now, "1h"))
        ), now)
        assertEquals(Direction.NEUTRAL, result.direction)
        assertTrue(result.reasons.any { it.contains("higher timeframe conflicts") })
    }

    @Test fun rejectsIntervalMismatchBeforeInvokingStrategy() {
        var calls = 0
        val strategy = Strategy { c ->
            calls++
            StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.95, emptyList())
        }
        val mismatched = context("BTCUSDT", 100_000_000L, "1m")
        val result = MultiTimeframeConfirmation(strategy).evaluate(
            "BTCUSDT",
            listOf(TimeframeInput(requirement("15m", "1", 120_000), mismatched)),
            100_000_000L
        )
        assertEquals(Direction.NEUTRAL, result.direction)
        assertEquals(0, calls)
        assertTrue(result.evidence.single().reasons.any { it.contains("interval does not match") })
    }

    @Test fun rejectsMixedSymbolHistoryBeforeInvokingStrategy() {
        var calls = 0
        val strategy = Strategy { c ->
            calls++
            StrategyEvaluation("test", c.symbol, Direction.LONG_BIAS, 0.95, emptyList())
        }
        val ctx = context("BTCUSDT", 100_000_000L, "15m")
        val mixed = ctx.copy(candles = ctx.candles.mapIndexed { index, candle ->
            if (index == 1) candle.copy(symbol = "ETHUSDT") else candle
        })
        val result = MultiTimeframeConfirmation(strategy).evaluate(
            "BTCUSDT",
            listOf(TimeframeInput(requirement("15m", "1", 120_000), mixed)),
            100_000_000L
        )
        assertEquals(Direction.NEUTRAL, result.direction)
        assertEquals(0, calls)
        assertTrue(result.evidence.single().reasons.any { it.contains("mismatched candle") })
    }
}
