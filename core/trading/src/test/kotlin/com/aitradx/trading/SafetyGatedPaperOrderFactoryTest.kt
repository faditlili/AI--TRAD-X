package com.aitradx.trading

import com.aitradx.market.MarketSymbol
import com.aitradx.market.OrderBookLevel
import com.aitradx.market.OrderBookSnapshot
import com.aitradx.risk.ExactRiskGate
import com.aitradx.risk.ExactRiskPolicy
import com.aitradx.risk.ExactRiskRequest
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.DecisionSafetyGate
import com.aitradx.strategy.Direction
import com.aitradx.strategy.MarketIntelligenceSnapshot
import com.aitradx.strategy.MarketRegime
import com.aitradx.strategy.StrategyEvaluation
import com.aitradx.quant.MarketRegimeResult
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SafetyGatedPaperOrderFactoryTest {
    private fun n(value: String) = BigDecimal(value)
    private fun vote(id: String, direction: Direction) =
        StrategyEvaluation(id, "BTCUSDT", direction, 0.9, emptyList())

    private fun snapshot(direction: Direction = Direction.LONG_BIAS): MarketIntelligenceSnapshot {
        val now = 100_000L
        return MarketIntelligenceSnapshot(
            symbol = "BTCUSDT", interval = "1m", asOfMillis = now, receivedAtMillis = now,
            candleCount = 100, status = AnalysisDataStatus.READY, indicators = emptyList(),
            macdLine = null, macdSignal = null, macdHistogram = null,
            bollingerLower = null, bollingerMiddle = null, bollingerUpper = null,
            regime = MarketRegimeResult(com.aitradx.quant.MarketRegime.TRENDING_UP, 30.0, 1.0, 110.0, 100.0, emptyList()),
            confluence = com.aitradx.strategy.ConfluenceResult(
                "BTCUSDT", direction, 0.9, MarketRegime.TREND_UP,
                listOf(vote("primary", direction), vote("confirm", direction)),
                emptyList(), requiredAgreement = 2, requiredDirectionalScore = 0.65
            ),
            reasons = emptyList()
        )
    }

    private fun book() = OrderBookSnapshot(
        MarketSymbol("BTCUSDT"), 100_001L,
        listOf(OrderBookLevel(100.0, 200.0)),
        listOf(OrderBookLevel(100.01, 200.0)),
        "unit-test"
    )
    private fun gate() = DecisionSafetyGate(ExactRiskGate(ExactRiskPolicy(enabled = true)))
    private fun risk() = ExactRiskRequest(n("10000"), n("50"), BigDecimal.ZERO, BigDecimal.ZERO)
    private fun sizing(entry: String = "100.01", stop: String = "95", riskPercent: String = "0.5") =
        ExactSizingRequest(n("10000"), n(riskPercent), n(entry), n(stop), n("0.01"), n("5000"))

    @Test fun createsOrderOnlyWhenRiskAndBookAreConsistent() {
        val result = SafetyGatedPaperOrderFactory().create(
            snapshot(), gate(), book(), risk(), sizing(), 100_001L, orderId = "paper-1"
        )
        assertNotNull(result)
        assertEquals(OrderSide.BUY, result.side)
        assertTrue(result.quantity > 0.0)
    }

    @Test fun rejectsSizingAtPriceDifferentFromExecutableAsk() {
        assertNull(SafetyGatedPaperOrderFactory().create(
            snapshot(), gate(), book(), risk(), sizing(entry = "100"), 100_001L, orderId = "paper-2"
        ))
    }

    @Test fun rejectsStopOnProfitSideForLong() {
        assertNull(SafetyGatedPaperOrderFactory().create(
            snapshot(), gate(), book(), risk(), sizing(stop = "101"), 100_001L, orderId = "paper-3"
        ))
    }

    @Test fun rejectsSizingRiskAboveAuthorizedLoss() {
        assertNull(SafetyGatedPaperOrderFactory().create(
            snapshot(), gate(), book(), risk(), sizing(riskPercent = "1.0"),
            100_001L, orderId = "paper-4"
        ))
    }

    @Test fun shortOrderRequiresStopAboveEntryAndUsesBid() {
        val result = SafetyGatedPaperOrderFactory().create(
            snapshot(Direction.SHORT_BIAS), gate(), book(), risk(),
            sizing(entry = "100", stop = "105"), 100_001L, orderId = "paper-5"
        )
        assertNotNull(result)
        assertEquals(OrderSide.SELL, result.side)
    }

    @Test fun limitPriceMustMatchRiskSizingEntryAndCannotCrossAgainstLimit() {
        assertNull(SafetyGatedPaperOrderFactory().create(
            snapshot(), gate(), book(), risk(), sizing(entry = "101.00"),
            100_001L, limitPrice = n("101.00"), orderId = "paper-6"
        ))
        val resting = SafetyGatedPaperOrderFactory().create(
            snapshot(), gate(), book(), risk(), sizing(entry = "99.00"),
            100_001L, limitPrice = n("99.00"), orderId = "paper-7"
        )
        assertNotNull(resting)
    }
}
