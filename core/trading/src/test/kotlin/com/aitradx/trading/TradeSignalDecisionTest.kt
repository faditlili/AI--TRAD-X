package com.aitradx.trading

import com.aitradx.market.Candle
import com.aitradx.market.StaleDataPolicy
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.Direction
import com.aitradx.strategy.MarketIntelligenceEngine
import com.aitradx.strategy.StrategyEvaluation
import kotlin.test.Test
import kotlin.test.assertEquals

class TradeSignalDecisionTest {
    private fun evaluation(direction: Direction, confidence: Double = 0.9) =
        StrategyEvaluation("test", "BTCUSDT", direction, confidence, emptyList())

    @Test fun confidentFreshLongBecomesBuy() {
        val result = TradeSignalDecisionEngine().decide(evaluation(Direction.LONG_BIAS), 10_000, 10_001)
        assertEquals(TradeAction.BUY, result.action)
    }

    @Test fun confidentFreshShortBecomesSell() {
        val result = TradeSignalDecisionEngine().decide(evaluation(Direction.SHORT_BIAS), 10_000, 10_001)
        assertEquals(TradeAction.SELL, result.action)
    }

    @Test fun staleOrWeakSignalsNeverBecomeOrders() {
        val engine = TradeSignalDecisionEngine(minimumConfidence = 0.8, maximumSignalAgeMillis = 1_000)
        assertEquals(TradeAction.HOLD, engine.decide(evaluation(Direction.LONG_BIAS, 0.79), 10_000, 10_001).action)
        assertEquals(TradeAction.HOLD, engine.decide(evaluation(Direction.SHORT_BIAS), 10_000, 11_001).action)
    }

    @Test fun shortCanBeDisabled() {
        val engine = TradeSignalDecisionEngine(allowShort = false)
        assertEquals(TradeAction.HOLD, engine.decide(evaluation(Direction.SHORT_BIAS), 10_000, 10_001).action)
    }

    @Test fun neutralSignalMeansHold() {
        assertEquals(TradeAction.HOLD, TradeSignalDecisionEngine().decide(evaluation(Direction.NEUTRAL), 10_000, 10_001).action)
    }
    private fun risingCandles(count: Int = 100): List<Candle> =
        (0 until count).map { index ->
            val close = 100.0 + index * 0.8 + kotlin.math.sin(index / 3.0)
            Candle(
                "BTCUSDT", "1m", index * 60_000L, index * 60_000L + 59_999L,
                close - 0.2, close + 1.0, close - 1.0, close,
                100.0 + index, true, "test"
            )
        }

    @Test fun staleMarketIntelligenceCannotReachPaperDecision() {
        val candles = risingCandles()
        val now = candles.last().closeTime + 600_000L
        val snapshot = MarketIntelligenceEngine(stalePolicy = StaleDataPolicy(120_000L))
            .analyze(candles, now - 600_000L, now)
        assertEquals(AnalysisDataStatus.STALE, snapshot.status)
        assertEquals(TradeAction.HOLD, TradeSignalDecisionEngine().decide(snapshot, now).action)
    }

    @Test fun incompleteMarketIntelligenceCannotReachPaperDecision() {
        val now = 100_000L
        val snapshot = MarketIntelligenceEngine().analyze(emptyList(), now, now)
        assertEquals(AnalysisDataStatus.EMPTY, snapshot.status)
        assertEquals(TradeAction.HOLD, TradeSignalDecisionEngine().decide(snapshot, now).action)
    }
}
