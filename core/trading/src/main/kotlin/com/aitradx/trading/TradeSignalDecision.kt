package com.aitradx.trading

import com.aitradx.market.OrderBookSnapshot
import com.aitradx.risk.ExactRiskRequest
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.DecisionSafetyGate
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
 * Converts market intelligence into a paper-trading intent.
 *
 * The basic decide overload is advisory only. An actionable BUY/SELL decision
 * intended for paper execution must use the overload that requires the final
 * DecisionSafetyGate, a current order-book snapshot and exact-decimal risk input.
 * This engine never creates, persists or submits an order.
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
     * Mandatory final authorization path for actionable paper-trading intents.
     * The market book, confluence evidence and exact risk request are rechecked
     * together at the final boundary. Any missing, stale or mismatched input
     * returns HOLD.
     */
    fun decide(
        snapshot: MarketIntelligenceSnapshot,
        safetyGate: DecisionSafetyGate,
        orderBook: OrderBookSnapshot,
        riskRequest: ExactRiskRequest,
        nowMillis: Long
    ): TradeSignalDecision {
        val advisory = decide(snapshot, nowMillis)
        if (advisory.action == TradeAction.HOLD) return advisory

        val expectedDirection = when (advisory.action) {
            TradeAction.BUY -> Direction.LONG_BIAS
            TradeAction.SELL -> Direction.SHORT_BIAS
            TradeAction.HOLD -> return advisory
        }
        if (orderBook.symbol.value != snapshot.symbol) {
            return advisory.copy(
                action = TradeAction.HOLD,
                reasons = (advisory.reasons + "order book symbol does not match market intent").distinct()
            )
        }
        val authorization = safetyGate.evaluate(
            confluence = snapshot.confluence,
            orderBook = orderBook,
            riskRequest = riskRequest,
            nowMillis = nowMillis
        )
        if (!authorization.approved || authorization.direction != expectedDirection) {
            return advisory.copy(
                action = TradeAction.HOLD,
                reasons = (advisory.reasons + authorization.reasons +
                    if (authorization.approved) listOf("safety gate direction does not match market intent")
                    else listOf("final decision safety gate blocked paper intent")
                ).distinct()
            )
        }
        return advisory.copy(reasons = (advisory.reasons + "market quality, consensus and exact risk gates passed").distinct())
    }

    /** Advisory conversion only; this overload cannot authorize execution. */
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
