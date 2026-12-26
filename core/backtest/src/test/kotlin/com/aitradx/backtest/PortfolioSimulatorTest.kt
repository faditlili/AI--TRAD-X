package com.aitradx.backtest

import com.aitradx.market.Candle
import com.aitradx.strategy.Direction
import com.aitradx.strategy.Strategy
import com.aitradx.strategy.StrategyContext
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PortfolioSimulatorTest {
    private fun candle(time: Long, open: Double, close: Double) = Candle(
        symbol = "BTCUSDT", interval = "1m", openTime = time, closeTime = time + 59_999,
        open = open, high = maxOf(open, close) + 1.0, low = minOf(open, close) - 1.0,
        close = close, volume = 10.0, isClosed = true, source = "test"
    )

    private class SequenceStrategy(private val directions: List<Direction>) : Strategy {
        override fun evaluate(context: StrategyContext) = com.aitradx.strategy.StrategyEvaluation(
            "test-sequence", context.symbol,
            directions[(context.candles.size - 1).coerceAtMost(directions.lastIndex)],
            1.0, listOf("deterministic test signal")
        )
    }

    @Test fun entersAtNextOpenAndExitsAtFollowingOpen() {
        val candles = listOf(
            candle(0, 100.0, 100.0),
            candle(60_000, 110.0, 110.0),
            candle(120_000, 120.0, 120.0)
        )
        val result = PortfolioSimulator().run(
            candles,
            SequenceStrategy(listOf(Direction.LONG_BIAS, Direction.SHORT_BIAS, Direction.NEUTRAL)),
            PortfolioSimulationConfig(1_000.0, 0.0, 0.0)
        )
        assertEquals(1, result.trades.size)
        assertEquals(110.0, result.trades.single().entryPrice)
        assertEquals(120.0, result.trades.single().exitPrice)
        assertEquals(BigDecimal("9.09090909"), result.exactTrades.single().quantity)
        assertEquals(0, result.finalEquityExact.compareTo(BigDecimal("1090.90909090")))
    }

    @Test fun feesAndSlippageReduceTheResult() {
        val candles = listOf(
            candle(0, 100.0, 100.0),
            candle(60_000, 100.0, 100.0),
            candle(120_000, 100.0, 100.0)
        )
        val result = PortfolioSimulator().run(
            candles,
            SequenceStrategy(listOf(Direction.LONG_BIAS, Direction.SHORT_BIAS, Direction.NEUTRAL)),
            PortfolioSimulationConfig(1_000.0, 0.01, 10.0)
        )
        assertTrue(result.feesPaidExact > BigDecimal.ZERO)
        assertTrue(result.finalEquityExact < BigDecimal("1000"))
    }

    @Test fun rejectsOverlappingCandles() {
        val candles = listOf(candle(0, 100.0, 100.0), candle(30_000, 100.0, 100.0))
        assertFailsWith<IllegalArgumentException> {
            PortfolioSimulator().run(
                candles, SequenceStrategy(listOf(Direction.NEUTRAL)),
                PortfolioSimulationConfig(1_000.0, 0.0, 0.0)
            )
        }
    }

    @Test fun quantityRoundsDownAndNeverOverspends() {
        val candles = listOf(candle(0, 100.0, 100.0), candle(60_000, 3.0, 3.0))
        val result = PortfolioSimulator().run(
            candles,
            SequenceStrategy(listOf(Direction.LONG_BIAS, Direction.NEUTRAL)),
            PortfolioSimulationConfig(10.0, 0.001, 0.0, quantityScale = 3)
        )
        assertEquals(BigDecimal("3.330"), result.openPositionQuantityExact)
        assertTrue(result.finalEquityExact <= BigDecimal("10"))
        assertEquals(0, result.feesPaidExact.compareTo(BigDecimal("0.009990")))
    }

    @Test fun exactDrawdownDoesNotDependOnDoubleProjection() {
        val points = listOf(
            ExactEquityPoint(1, BigDecimal("100")),
            ExactEquityPoint(2, BigDecimal("90")),
            ExactEquityPoint(3, BigDecimal("95"))
        )
        assertEquals(0, ExactDrawdownCalculator.maxDrawdownPct(points).compareTo(BigDecimal("10")))
    }
}
