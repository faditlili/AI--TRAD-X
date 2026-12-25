package com.aitradx.trading

import com.aitradx.strategy.Direction
import com.aitradx.strategy.StrategyEvaluation

enum class TradeAction { BUY, SELL, HOLD }
data class TradeSignalDecision(
    val action: TradeAction,
    val symbol: String,
    val confidence: Double,
    val reasons: List<String>
)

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
