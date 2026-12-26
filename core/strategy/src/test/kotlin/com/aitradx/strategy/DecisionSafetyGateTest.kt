package com.aitradx.strategy

import com.aitradx.market.MarketQualityPolicy
import com.aitradx.market.MarketSymbol
import com.aitradx.market.OrderBookLevel
import com.aitradx.market.OrderBookSnapshot
import com.aitradx.risk.ExactRiskGate
import com.aitradx.risk.ExactRiskPolicy
import com.aitradx.risk.ExactRiskRequest
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DecisionSafetyGateTest {
    private val qualityPolicy = MarketQualityPolicy(
        maximumBookAgeMillis = 2_000,
        maximumSpreadBps = BigDecimal("20"),
        minimumBidDepthQuote = BigDecimal.ZERO,
        minimumAskDepthQuote = BigDecimal.ZERO
    )

    private fun book(eventTime: Long = 10_000L) = OrderBookSnapshot(
        symbol = MarketSymbol("BTCUSDT"),
        eventTime = eventTime,
        bids = listOf(OrderBookLevel(100.0, 10.0)),
        asks = listOf(OrderBookLevel(100.1, 10.0)),
        source = "unit-test"
    )

    private fun vote(
        id: String,
        direction: Direction = Direction.LONG_BIAS,
        symbol: String = "BTCUSDT",
        confidence: Double = 0.8
    ) = StrategyEvaluation(id, symbol, direction, confidence, listOf("unit-test"))

    private fun signal(direction: Direction = Direction.LONG_BIAS) = ConfluenceResult(
        symbol = "BTCUSDT",
        direction = direction,
        agreementScore = 0.8,
        regime = MarketRegime.TREND_UP,
        votes = listOf(vote("strategy-a", direction), vote("strategy-b", direction)),
        blockedReasons = emptyList()
    )

    private fun riskRequest(loss: String = "50") = ExactRiskRequest(
        equity = BigDecimal("10000"),
        proposedLoss = BigDecimal(loss),
        portfolioRiskPct = BigDecimal.ZERO,
        dailyLossPct = BigDecimal.ZERO
    )

    private fun gate(enabled: Boolean = true) = DecisionSafetyGate(
        ExactRiskGate(ExactRiskPolicy(enabled = enabled)),
        qualityPolicy
    )

    @Test fun approvesOnlyWhenMarketAndRiskGatesBothPass() {
        val result = gate().evaluate(signal(), book(), riskRequest(), 10_000L)
        assertTrue(result.approved)
        assertEquals(Direction.LONG_BIAS, result.direction)
        assertTrue(result.marketQuality?.tradable == true)
        assertTrue(result.risk?.allowed == true)
        assertTrue(result.reasons.isEmpty())
    }

    @Test fun staleOrderBookBlocksBeforeRiskEvaluation() {
        val result = gate().evaluate(signal(), book(eventTime = 1_000L), riskRequest(), 10_000L)
        assertFalse(result.approved)
        assertNull(result.direction)
        assertNotNull(result.marketQuality)
        assertFalse(result.marketQuality!!.tradable)
        assertNull(result.risk)
        assertTrue(result.reasons.any { it.contains("stale") })
    }

    @Test fun disabledRiskPolicyNeverApprovesAnOtherwiseValidSignal() {
        val result = gate(enabled = false).evaluate(signal(), book(), riskRequest(), 10_000L)
        assertFalse(result.approved)
        assertNull(result.direction)
        assertFalse(result.risk!!.allowed)
        assertEquals(listOf("trading disabled"), result.reasons)
    }

    @Test fun excessiveProposedLossIsRejectedAfterMarketQualityPasses() {
        val result = gate().evaluate(signal(), book(), riskRequest("101"), 10_000L)
        assertFalse(result.approved)
        assertNull(result.direction)
        assertTrue(result.marketQuality!!.tradable)
        assertFalse(result.risk!!.allowed)
        assertTrue(result.reasons.contains("per-trade limit exceeded"))
    }

    @Test fun neutralOrBlockedConsensusCannotReachRiskGate() {
        val neutral = signal(Direction.NEUTRAL).copy(blockedReasons = listOf("insufficient consensus"))
        val result = gate().evaluate(neutral, book(), riskRequest(), 10_000L)
        assertFalse(result.approved)
        assertNull(result.risk)
        assertEquals(listOf("insufficient consensus"), result.reasons)
    }

    @Test fun mismatchedSymbolsFailClosedBeforeMarketEvaluation() {
        val result = gate().evaluate(
            signal(),
            book().copy(symbol = MarketSymbol("ETHUSDT")),
            riskRequest(),
            10_000L
        )
        assertFalse(result.approved)
        assertNull(result.marketQuality)
        assertNull(result.risk)
        assertEquals(listOf("market symbol does not match strategy symbol"), result.reasons)
    }

    @Test fun emptyVotesCannotManufacturePositiveConsensus() {
        val result = gate().evaluate(signal().copy(votes = emptyList()), book(), riskRequest(), 10_000L)
        assertFalse(result.approved)
        assertNull(result.risk)
        assertEquals(listOf("strategy consensus evidence is insufficient or invalid"), result.reasons)
    }

    @Test fun duplicateStrategyIdsCannotManufactureAgreement() {
        val result = gate().evaluate(
            signal().copy(votes = listOf(vote("same"), vote("same"))),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

    @Test fun crossSymbolVotesAreRejected() {
        val result = gate().evaluate(
            signal().copy(votes = listOf(vote("a"), vote("b", symbol = "ETHUSDT"))),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

    @Test fun insufficientDirectionalVotesAreRejected() {
        val result = gate().evaluate(
            signal().copy(votes = listOf(vote("a"), vote("b", Direction.SHORT_BIAS))),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

    @Test fun nonFiniteVoteConfidenceIsRejected() {
        val result = gate().evaluate(
            signal().copy(votes = listOf(vote("a"), vote("b", confidence = Double.NaN))),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

    @Test fun forgedAgreementScoreThatDoesNotMatchVotesIsRejected() {
        val result = gate().evaluate(
            signal().copy(agreementScore = 0.99),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

    @Test fun customConfluenceRequirementsAreEnforced() {
        val result = gate().evaluate(
            signal().copy(requiredAgreement = 3),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

    @Test fun scoreBelowThresholdIsRejected() {
        val result = gate().evaluate(
            signal().copy(agreementScore = 0.649),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }
}

    @Test fun weightedConsensusIsRecomputedFromTheActualVotes() {
        val weightedVotes = listOf(
            vote("strategy-a", confidence = 0.9),
            vote("strategy-b", confidence = 0.0)
        )
        val result = gate().evaluate(
            signal().copy(
                agreementScore = 0.81,
                votes = weightedVotes,
                voteWeights = mapOf("strategy-a" to 9.0, "strategy-b" to 1.0)
            ),
            book(), riskRequest(), 10_000L
        )
        assertTrue(result.approved)
        assertEquals(Direction.LONG_BIAS, result.direction)
    }

    @Test fun forgedWeightedConsensusScoreIsRejected() {
        val weightedVotes = listOf(
            vote("strategy-a", confidence = 0.9),
            vote("strategy-b", confidence = 0.0)
        )
        val result = gate().evaluate(
            signal().copy(
                agreementScore = 0.9,
                votes = weightedVotes,
                voteWeights = mapOf("strategy-a" to 9.0, "strategy-b" to 1.0)
            ),
            book(), riskRequest(), 10_000L
        )
        assertFalse(result.approved)
        assertNull(result.risk)
    }

}
