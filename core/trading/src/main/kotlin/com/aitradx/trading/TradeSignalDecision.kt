package com.aitradx.trading

import com.aitradx.risk.RiskGate
import com.aitradx.risk.RiskRequest
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.Direction
import com.aitradx.strategy.MarketIntelligenceSnapshot
import com.aitradx.strategy.StrategyEvaluation

enum class TradeAction { BUY, SELL, HOLD }

data class TradeSignalDecision(
    val action: TradeAction,
    val symbol: String,
    val confidence: Double,
    val reasons: List<String>
)

/**
 * Binds a numerical risk calculation to the exact market intent it is meant
 * to authorize. The risk module remains instrument-agnostic; this boundary
 * prevents a valid risk result for another symbol or side being reused.
 */
data class TradeRiskRequest(
    val symbol: String,
    val action: TradeAction,
    val risk: RiskRequest
) {
    init {
        require(symbol.isNotBlank()) { "risk request symbol must not be blank" }
        require(action != TradeAction.HOLD) { "risk request must authorize BUY or SELL" }
    }
}

/**
 * Converts a strategy bias into an actionable paper-trading intent only when
 * the signal is valid, sufficiently confident and based on a fresh closed candle.
 * This component never places an order.
 */
class TradeSignalDecisionEngine(
    private val minimumConfidence: Double = 0.70,
    private val maximumSignalAgeMillis: Long = 120_000,
    private val allowShort: Boolean = true
) {
    init {
        require(minimumConfidence.isFinite() && minimumConfidence in 0.0..1.0)
        require(maximumSignalAgeMillis > 0)
    }

    /**
     * Consumes the complete market-intelligence result rather than an isolated
     * strategy vote. Invalid, stale, incomplete or non-consensus snapshots fail closed.
     */
    fun decide(snapshot: MarketIntelligenceSnapshot, nowMillis: Long): TradeSignalDecision {
        val confidence = snapshot.confluence.agreementScore
        fun hold(reason: String) = TradeSignalDecision(
            TradeAction.HOLD, snapshot.symbol, confidence.takeIf { it.isFinite() } ?: 0.0,
            (snapshot.reasons + snapshot.confluence.blockedReasons + reason).distinct()
        )
        if (snapshot.status != AnalysisDataStatus.READY) return hold("market intelligence is not ready: ${snapshot.status}")
        if (snapshot.symbol.isBlank()) return hold("missing market symbol")
        if (!confidence.isFinite() || confidence !in 0.0..1.0) return hold("invalid confluence score")
        if (!snapshot.isActionable) return hold("strategy confluence is not actionable")
        if (snapshot.asOfMillis <= 0L || snapshot.receivedAtMillis <= 0L) return hold("missing market snapshot timestamps")
        if (nowMillis < snapshot.asOfMillis || nowMillis < snapshot.receivedAtMillis) return hold("market snapshot timestamp is in the future")
        val direction = when (snapshot.confluence.direction) {
            Direction.LONG_BIAS -> Direction.LONG_BIAS
            Direction.SHORT_BIAS -> Direction.SHORT_BIAS
            Direction.NEUTRAL -> return hold("no directional consensus")
        }
        val evaluation = StrategyEvaluation(
            strategyId = "market-intelligence-confluence",
            symbol = snapshot.symbol,
            direction = direction,
            confidence = confidence,
            reasons = (snapshot.reasons + snapshot.confluence.votes.flatMap { it.reasons }).distinct()
        )
        return decide(evaluation, snapshot.asOfMillis, nowMillis)
    }

    /**
     * Full advisory-to-risk gate. The risk request must be bound to the exact
     * symbol and BUY/SELL action produced by market intelligence. This still
     * does not create, persist or submit an order.
     */
    fun decide(
        snapshot: MarketIntelligenceSnapshot,
        riskGate: RiskGate,
        riskRequest: TradeRiskRequest,
        nowMillis: Long
    ): TradeSignalDecision {
        val marketDecision = decide(snapshot, nowMillis)
        if (marketDecision.action == TradeAction.HOLD) return marketDecision
        if (riskRequest.symbol != marketDecision.symbol) {
            return marketDecision.copy(
                action = TradeAction.HOLD,
                reasons = (marketDecision.reasons + "risk request symbol does not match market intent").distinct()
            )
        }
        if (riskRequest.action != marketDecision.action) {
            return marketDecision.copy(
                action = TradeAction.HOLD,
                reasons = (marketDecision.reasons + "risk request side does not match market intent").distinct()
            )
        }
        val riskDecision = riskGate.evaluate(riskRequest.risk)
        return if (riskDecision.allowed) {
            marketDecision.copy(reasons = (marketDecision.reasons + "risk policy passed").distinct())
        } else {
            marketDecision.copy(
                action = TradeAction.HOLD,
                reasons = (marketDecision.reasons + riskDecision.reasons + "risk gate blocked paper intent").distinct()
            )
        }
    }

    fun decide(
        evaluation: StrategyEvaluation,
        latestCandleClosedAt: Long,
        nowMillis: Long
    ): TradeSignalDecision {
        fun hold(reason: String) = TradeSignalDecision(
            TradeAction.HOLD, evaluation.symbol, evaluation.confidence, evaluation.reasons + reason
        )
        if (evaluation.symbol.isBlank()) return hold("missing symbol")
        if (!evaluation.confidence.isFinite() || evaluation.confidence !in 0.0..1.0) {
            return hold("invalid confidence")
        }
        if (latestCandleClosedAt <= 0 || nowMillis < latestCandleClosedAt) return hold("invalid candle timestamp")
        if (nowMillis - latestCandleClosedAt > maximumSignalAgeMillis) return hold("stale market data")
        if (evaluation.confidence < minimumConfidence) return hold("confidence below entry threshold")
        return when (evaluation.direction) {
            Direction.LONG_BIAS -> TradeSignalDecision(TradeAction.BUY, evaluation.symbol, evaluation.confidence, evaluation.reasons)
            Direction.SHORT_BIAS -> if (allowShort) {
                TradeSignalDecision(TradeAction.SELL, evaluation.symbol, evaluation.confidence, evaluation.reasons)
            } else hold("short selling disabled")
            Direction.NEUTRAL -> hold("no directional edge")
        }
    }
}
