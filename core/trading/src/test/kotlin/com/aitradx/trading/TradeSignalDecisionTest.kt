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
}
