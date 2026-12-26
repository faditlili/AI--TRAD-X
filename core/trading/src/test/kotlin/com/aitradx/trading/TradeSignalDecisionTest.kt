package com.aitradx.trading

import com.aitradx.market.Candle
import com.aitradx.market.MarketSymbol
import com.aitradx.market.OrderBookLevel
import com.aitradx.market.OrderBookSnapshot
import com.aitradx.market.StaleDataPolicy
import com.aitradx.risk.ExactRiskGate
import com.aitradx.risk.ExactRiskPolicy
import com.aitradx.risk.ExactRiskRequest
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.DecisionSafetyGate
import com.aitradx.strategy.Direction
import com.aitradx.strategy.MarketIntelligenceEngine
import com.aitradx.strategy.MarketIntelligenceSnapshot
import com.aitradx.strategy.MarketRegime
import com.aitradx.strategy.StrategyEvaluation
import com.aitradx.quant.MarketRegimeResult
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TradeSignalDecisionTest {
    private fun evaluation(direction: Direction, confidence: Double = 0.9) =
        StrategyEvaluation("test", "BTCUSDT", direction, confidence, emptyList())

    @Test fun confidentFreshLongBecomesAdvisoryBuy() {
        val result = TradeSignalDecisionEngine().decide(evaluation(Direction.LONG_BIAS), 10_000, 10_001)
        assertEquals(TradeAction.BUY, result.action)
    }

    @Test fun confidentFreshShortBecomesAdvisorySell() {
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

    private fun actionableSnapshot(direction: Direction = Direction.LONG_BIAS): MarketIntelligenceSnapshot {
        val now = 100_000L
        return MarketIntelligenceSnapshot(
            symbol = "BTCUSDT", interval = "1m", asOfMillis = now, receivedAtMillis = now,
            candleCount = 100, status = AnalysisDataStatus.READY, indicators = emptyList(),
            macdLine = null, macdSignal = null, macdHistogram = null,
            bollingerLower = null, bollingerMiddle = null, bollingerUpper = null,
            regime = MarketRegimeResult(
                com.aitradx.quant.MarketRegime.TRENDING_UP, 30.0, 1.0, 110.0, 100.0, emptyList()
            ),
            confluence = com.aitradx.strategy.ConfluenceResult(
                "BTCUSDT", direction, 0.9, MarketRegime.TREND_UP,
                listOf(
                    evaluation(direction).copy(strategyId = "test-primary"),
                    evaluation(direction).copy(strategyId = "test-confirmation")
                ),
                emptyList(),
                requiredAgreement = 2,
                requiredDirectionalScore = 0.65
            ),
            reasons = emptyList()
        )
    }

    private fun orderBook(symbol: String = "BTCUSDT", eventTime: Long = 100_001L) =
        OrderBookSnapshot(
            MarketSymbol(symbol), eventTime,
            bids = listOf(OrderBookLevel(100.0, 200.0)),
            asks = listOf(OrderBookLevel(100.01, 200.0)),
            source = "unit-test"
        )

    private fun riskRequest(dailyLossPct: String = "0") = ExactRiskRequest(
        equity = BigDecimal("10000"),
        proposedLoss = BigDecimal("50"),
        portfolioRiskPct = BigDecimal.ZERO,
        dailyLossPct = BigDecimal(dailyLossPct)
    )

    private fun safetyGate(enabled: Boolean = true) = DecisionSafetyGate(
        ExactRiskGate(ExactRiskPolicy(enabled = enabled))
    )

    @Test fun actionablePaperIntentRequiresEveryFinalSafetyGate() {
        val result = TradeSignalDecisionEngine().decide(
            actionableSnapshot(), safetyGate(), orderBook(), riskRequest(), 100_001L
        )
        assertEquals(TradeAction.BUY, result.action)
        assertTrue(result.reasons.any { it.contains("exact risk gates passed") })
    }

    @Test fun disabledExactRiskPolicyBlocksPaperIntent() {
        val result = TradeSignalDecisionEngine().decide(
            actionableSnapshot(), safetyGate(enabled = false), orderBook(), riskRequest(), 100_001L
        )
        assertEquals(TradeAction.HOLD, result.action)
    }

    @Test fun staleOrderBookBlocksPaperIntent() {
        val result = TradeSignalDecisionEngine().decide(
            actionableSnapshot(), safetyGate(), orderBook(eventTime = 1L), riskRequest(), 100_001L
        )
        assertEquals(TradeAction.HOLD, result.action)
    }

    @Test fun mismatchedOrderBookSymbolBlocksPaperIntent() {
        val result = TradeSignalDecisionEngine().decide(
            actionableSnapshot(), safetyGate(), orderBook(symbol = "ETHUSDT"), riskRequest(), 100_001L
        )
        assertEquals(TradeAction.HOLD, result.action)
    }

    @Test fun proposedTradeCannotReachDailyLossLimit() {
        val result = TradeSignalDecisionEngine().decide(
            actionableSnapshot(), safetyGate(), orderBook(), riskRequest(dailyLossPct = "2.5"), 100_001L
        )
        assertEquals(TradeAction.HOLD, result.action)
    }

    @Test fun shortRiskAuthorizationMustMatchShortConsensus() {
        val result = TradeSignalDecisionEngine().decide(
            actionableSnapshot(Direction.SHORT_BIAS),
            safetyGate(),
            orderBook(),
            riskRequest(),
            100_001L
        )
        assertEquals(TradeAction.SELL, result.action)
    }
}
