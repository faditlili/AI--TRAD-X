package com.aitradx.trading

import com.aitradx.market.Candle
import com.aitradx.risk.RiskGate
import com.aitradx.risk.RiskPolicy
import com.aitradx.risk.RiskRequest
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

    private fun actionableSnapshot(direction: Direction = Direction.LONG_BIAS): com.aitradx.strategy.MarketIntelligenceSnapshot {
        val now = 100_000L
        return com.aitradx.strategy.MarketIntelligenceSnapshot(
            symbol = "BTCUSDT", interval = "1m", asOfMillis = now, receivedAtMillis = now,
            candleCount = 100, status = AnalysisDataStatus.READY, indicators = emptyList(),
            macdLine = null, macdSignal = null, macdHistogram = null,
            bollingerLower = null, bollingerMiddle = null, bollingerUpper = null,
            regime = com.aitradx.quant.MarketRegimeResult(
                com.aitradx.quant.MarketRegime.TRENDING_UP, 30.0, 1.0, 110.0, 100.0, emptyList()
            ),
            confluence = com.aitradx.strategy.ConfluenceResult(
                "BTCUSDT", direction, 0.9, com.aitradx.strategy.MarketRegime.TREND_UP,
                listOf(evaluation(direction)), emptyList()
            ),
            reasons = emptyList()
        )
    }

    @Test fun riskGateMustAuthorizeTheMatchingMarketIntent() {
        val snapshot = actionableSnapshot()
        val risk = RiskRequest(10_000.0, 50.0, 0.0, 0.0)
        val engine = TradeSignalDecisionEngine()
        val disabled = engine.decide(
            snapshot, RiskGate(RiskPolicy(enabled = false)),
            TradeRiskRequest("BTCUSDT", TradeAction.BUY, risk), 100_001L
        )
        assertEquals(TradeAction.HOLD, disabled.action)

        val allowed = engine.decide(
            snapshot, RiskGate(RiskPolicy(enabled = true)),
            TradeRiskRequest("BTCUSDT", TradeAction.BUY, risk), 100_001L
        )
        assertEquals(TradeAction.BUY, allowed.action)

        val wrongSymbol = engine.decide(
            snapshot, RiskGate(RiskPolicy(enabled = true)),
            TradeRiskRequest("ETHUSDT", TradeAction.BUY, risk), 100_001L
        )
        assertEquals(TradeAction.HOLD, wrongSymbol.action)

        val wrongSide = engine.decide(
            snapshot, RiskGate(RiskPolicy(enabled = true)),
            TradeRiskRequest("BTCUSDT", TradeAction.SELL, risk), 100_001L
        )
        assertEquals(TradeAction.HOLD, wrongSide.action)
    }

    @Test fun shortRiskAuthorizationMustMatchSellIntent() {
        val snapshot = actionableSnapshot(Direction.SHORT_BIAS)
        val result = TradeSignalDecisionEngine().decide(
            snapshot, RiskGate(RiskPolicy(enabled = true)),
            TradeRiskRequest("BTCUSDT", TradeAction.SELL, RiskRequest(10_000.0, 50.0, 0.0, 0.0)),
            100_001L
        )
        assertEquals(TradeAction.SELL, result.action)
    }
}
